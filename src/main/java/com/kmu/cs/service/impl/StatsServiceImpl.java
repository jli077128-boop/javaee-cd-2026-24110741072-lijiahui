package com.kmu.cs.service.impl;

import com.kmu.cs.dao.ArticleDao;
import com.kmu.cs.dao.ChatSessionDao;
import com.kmu.cs.dao.TicketDao;
import com.kmu.cs.dao.UserDao;
import com.kmu.cs.dao.impl.ArticleDaoImpl;
import com.kmu.cs.dao.impl.ChatSessionDaoImpl;
import com.kmu.cs.dao.impl.TicketDaoImpl;
import com.kmu.cs.dao.impl.UserDaoImpl;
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

/** 管理员数据看板：全部从数据库实时统计（口径与现代版一致） */
public class StatsServiceImpl implements StatsService {

    private final ChatSessionDao sessionDao;
    private final TicketDao ticketDao;
    private final ArticleDao articleDao;
    private final UserDao userDao;

    /** 生产环境：ServiceFactory 用无参构造器，DAO 为 JDBC 实现 */
    public StatsServiceImpl() {
        this(new ChatSessionDaoImpl(), new TicketDaoImpl(), new ArticleDaoImpl(), new UserDaoImpl());
    }

    /** 构造器注入 DAO 接口：单元测试可传入手写的假实现，不需要数据库 */
    public StatsServiceImpl(ChatSessionDao sessionDao, TicketDao ticketDao, ArticleDao articleDao, UserDao userDao) {
        this.sessionDao = sessionDao;
        this.ticketDao = ticketDao;
        this.articleDao = articleDao;
        this.userDao = userDao;
    }

    @Override
    public Map<String, Object> dashboard() {
        LocalDate today = LocalDate.now();
        Map<LocalDate, long[]> daily = sessionDao.dailyCounts(today.minusDays(6).atStartOfDay());
        Map<String, Object> trend = trend(daily, today);
        List<Map<String, Object>> ticketStatus = new ArrayList<>();
        long ticketTotal = ticketStatus(ticketStatus);

        Map<String, Object> kpi = kpi(daily, trend);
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
     * 数据库按天聚合（{@link ChatSessionDao#dailyCounts}），没有会话的日期补 0。
     */
    private Map<String, Object> trend(Map<LocalDate, long[]> daily, LocalDate today) {
        List<String> days = new ArrayList<>();
        List<Integer> total = new ArrayList<>(), ai = new ArrayList<>(), human = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            days.add(d.format(DateTimeFormatter.ofPattern("MM-dd")));
            long[] c = daily.getOrDefault(d, new long[4]);
            int t = (int) c[0], a = (int) c[1];
            total.add(t);
            ai.add(a);
            human.add(t - a);
        }
        return Map.of("days", days, "total", total, "ai", ai, "human", human);
    }

    /** 顶部 KPI 卡片；AI 独立解决率 = 近 7 天 AI 解决的会话 / 近 7 天全部会话 */
    @SuppressWarnings("unchecked")
    private Map<String, Object> kpi(Map<LocalDate, long[]> daily, Map<String, Object> trend) {
        List<Integer> total = (List<Integer>) trend.get("total");
        List<Integer> ai = (List<Integer>) trend.get("ai");
        int sum = total.stream().mapToInt(Integer::intValue).sum();
        int aiSum = ai.stream().mapToInt(Integer::intValue).sum();
        long ratingCount = daily.values().stream().mapToLong(c -> c[2]).sum();
        long ratingSum = daily.values().stream().mapToLong(c -> c[3]).sum();
        Map<String, Object> kpi = new LinkedHashMap<>();
        kpi.put("todaySessions", total.get(6));
        kpi.put("weekSessions", sum);
        kpi.put("aiResolveRate", sum == 0 ? 0 : round(aiSum * 100.0 / sum, 1));
        kpi.put("pendingTickets", ticketDao.countByStatus("PENDING"));
        kpi.put("avgRating", ratingCount == 0 ? 0 : round(ratingSum * 1.0 / ratingCount, 2));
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
