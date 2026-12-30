package com.kmu.cs.service.impl;

import com.kmu.cs.dao.ArticleDao;
import com.kmu.cs.dao.ChatSessionDao;
import com.kmu.cs.dao.TicketDao;
import com.kmu.cs.dao.UserDao;
import com.kmu.cs.dao.impl.ArticleDaoImpl;
import com.kmu.cs.dao.impl.ChatSessionDaoImpl;
import com.kmu.cs.dao.impl.TicketDaoImpl;
import com.kmu.cs.dao.impl.UserDaoImpl;
import com.kmu.cs.entity.ChatSession;
import com.kmu.cs.entity.KbArticle;
import com.kmu.cs.service.StatsService;
import com.kmu.cs.util.Dict;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

/** 管理员数据看板：全部从数据库实时统计（口径与现代版一致） */
public class StatsServiceImpl implements StatsService {

    private final ChatSessionDao sessionDao = new ChatSessionDaoImpl();
    private final TicketDao ticketDao = new TicketDaoImpl();
    private final ArticleDao articleDao = new ArticleDaoImpl();
    private final UserDao userDao = new UserDaoImpl();

    @Override
    public Map<String, Object> dashboard() {
        LocalDate today = LocalDate.now();
        List<ChatSession> sessions = sessionDao.listSince(today.minusDays(6).atStartOfDay());
        Map<String, Object> trend = trend(sessions, today);
        List<Map<String, Object>> ticketStatus = new ArrayList<>();
        long ticketTotal = ticketStatus(ticketStatus);

        Map<String, Object> kpi = kpi(sessions, trend);
        kpi.put("ticketTotal", ticketTotal);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("kpi", kpi);
        out.put("trend", trend);
        out.put("ticketStatus", ticketStatus);
        out.put("hotTop", hotTop());
        out.put("categoryShare", categoryShare(ticketTotal));
        return out;
    }

    /**
     * 近 7 天趋势：days / total / ai / human 四个等长数组，直接给 ECharts 折线图用。
     * 一次查出 7 天的会话再在内存里按天分组，而不是循环 7 次查库（看板每次打开只发 1 条 SQL）。
     */
    private Map<String, Object> trend(List<ChatSession> sessions, LocalDate today) {
        List<String> days = new ArrayList<>();
        List<Integer> total = new ArrayList<>(), ai = new ArrayList<>(), human = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            days.add(d.format(DateTimeFormatter.ofPattern("MM-dd")));
            int t = 0, a = 0;
            for (ChatSession s : sessions) {
                if (s.getStartTime().toLocalDate().equals(d)) {
                    t++;
                    if (s.getAiSolved() != null && s.getAiSolved() == 1) a++;
                }
            }
            total.add(t);
            ai.add(a);
            human.add(t - a);
        }
        return Map.of("days", days, "total", total, "ai", ai, "human", human);
    }

    /** 顶部 KPI 卡片；AI 独立解决率 = 近 7 天 AI 解决的会话 / 近 7 天全部会话 */
    @SuppressWarnings("unchecked")
    private Map<String, Object> kpi(List<ChatSession> sessions, Map<String, Object> trend) {
        List<Integer> total = (List<Integer>) trend.get("total");
        List<Integer> ai = (List<Integer>) trend.get("ai");
        int sum = total.stream().mapToInt(Integer::intValue).sum();
        int aiSum = ai.stream().mapToInt(Integer::intValue).sum();
        OptionalDouble avg = sessions.stream().filter(s -> s.getRating() != null).mapToInt(ChatSession::getRating).average();
        Map<String, Object> kpi = new LinkedHashMap<>();
        kpi.put("todaySessions", total.get(6));
        kpi.put("weekSessions", sum);
        kpi.put("aiResolveRate", sum == 0 ? 0 : round(aiSum * 100.0 / sum, 1));
        kpi.put("pendingTickets", ticketDao.countByStatus("PENDING"));
        kpi.put("avgRating", avg.isPresent() ? round(avg.getAsDouble(), 2) : 0);
        kpi.put("onlineAgents", userDao.countOnlineAgents());
        kpi.put("queueCount", sessionDao.countQueue());
        kpi.put("userCount", userDao.countByRole("USER"));
        return kpi;
    }

    /** 工单状态分布（按字典顺序，数量为 0 的状态也输出，饼图图例保持固定），返回工单总数 */
    private long ticketStatus(List<Map<String, Object>> out) {
        Map<String, Long> byStatus = ticketDao.groupByStatus();
        long ticketTotal = 0;
        for (Map.Entry<String, String> e : Dict.TICKET_STATUS.entrySet()) {
            long v = byStatus.getOrDefault(e.getKey(), 0L);
            ticketTotal += v;
            out.add(Map.of("name", e.getValue(), "value", v));
        }
        return ticketTotal;
    }

    /** 分类占比（百分比）；总数为 0 时按 1 算，避免除以 0 */
    private List<Map<String, Object>> categoryShare(long ticketTotal) {
        List<Map<String, Object>> categoryShare = new ArrayList<>();
        final long tt = Math.max(1, ticketTotal);
        ticketDao.groupByCategory().forEach((k, v) -> categoryShare.add(Map.of("name", k, "value", Math.round(v * 100.0 / tt))));
        return categoryShare;
    }

    /** 热门问题 Top5（按知识库命中次数），去掉问题末尾的问号让图表标签更短 */
    private List<Map<String, Object>> hotTop() {
        List<Map<String, Object>> hotTop = new ArrayList<>();
        for (KbArticle a : articleDao.hot(5)) {
            hotTop.add(Map.of("name", a.getQuestion().replaceAll("[？?]$", ""), "value", a.getHitCount()));
        }
        return hotTop;
    }

    private static double round(double v, int scale) {
        return BigDecimal.valueOf(v).setScale(scale, RoundingMode.HALF_UP).doubleValue();
    }
}
