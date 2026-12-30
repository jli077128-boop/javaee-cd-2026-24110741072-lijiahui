package com.kmu.cs.service.impl;

import com.kmu.cs.entity.ChatMessage;
import com.kmu.cs.entity.ChatSession;
import com.kmu.cs.entity.SysUser;
import com.kmu.cs.util.BizException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static com.kmu.cs.service.impl.FakeDaos.user;
import static org.junit.jupiter.api.Assertions.*;

/**
 * ChatServiceImpl 单元测试：构造器注入假 DAO，不连数据库。
 * 覆盖：会话归属与越权、人工模式提问、转人工排队、评价、结束、轮询。
 * AI 模式提问要经 ServiceFactory 取知识库服务（真实数据库），由 e2e 覆盖，这里不测。
 */
class ChatServiceImplTest {

    private FakeDaos.Sessions sessions;
    private FakeDaos.Messages messages;
    private ChatServiceImpl svc;

    private final SysUser user01 = user(1, "USER", "用户一", 1);
    private final SysUser user02 = user(2, "USER", "用户二", 1);
    private final SysUser agent01 = user(11, "AGENT", "客服一", 1);
    private final SysUser agent02 = user(12, "AGENT", "客服二", 1);

    @BeforeEach
    void setUp() {
        sessions = new FakeDaos.Sessions();
        messages = new FakeDaos.Messages();
        FakeDaos.Users users = new FakeDaos.Users().add(user01).add(user02).add(agent01).add(agent02);
        svc = new ChatServiceImpl(sessions, messages, users);
    }

    private String msg(Runnable r) {
        return assertThrows(BizException.class, r::run).getMessage();
    }

    private ChatSession humanActive(long userId, Long agentId) {
        ChatSession s = sessions.add(userId, "HUMAN", "ACTIVE");
        s.setAgentId(agentId);
        return s;
    }

    @Test
    void messagesRespectOwnership() {
        ChatSession s = sessions.add(1, "AI", "ACTIVE");
        svc.saveMsg(s.getId(), "USER", 1L, "你好");
        assertEquals(1, svc.messages(s.getId(), user01).size());
        assertEquals(1, svc.messages(s.getId(), agent01).size(), "客服可以查看");
        assertEquals("无权查看", msg(() -> svc.messages(s.getId(), user02)));
        assertEquals("会话不存在", msg(() -> svc.messages(404L, user01)));
        assertSame(s, svc.session(s.getId()));
        assertEquals(1, svc.mySessions(1L).size());
    }

    @Test
    void askRejectsBlankAndOthersSession() {
        ChatSession s = sessions.add(1, "AI", "ACTIVE");
        assertEquals("问题不能为空", msg(() -> svc.ask(1L, s.getId(), "   ")));
        assertEquals("会话不存在", msg(() -> svc.ask(2L, s.getId(), "退款")), "不暴露别人的会话是否存在");
        assertTrue(messages.rows.isEmpty());
    }

    @Test
    void askInHumanModeForwardsWithoutAiAndTruncatesTo500() {
        ChatSession s = humanActive(1, agent01.getId());
        Map<String, Object> out = svc.ask(1L, s.getId(), "  " + "问".repeat(600));
        assertEquals(true, out.get("human"));
        assertEquals(s.getId(), out.get("sessionId"));
        assertEquals(1, messages.rows.size(), "人工模式只保存用户消息，没有 AI 回复");
        assertEquals(500, messages.rows.get(0).getContent().length());
        assertEquals("USER", messages.rows.get(0).getSenderType());
    }

    @Test
    void requestHumanFromNothingCreatesQueuedSessionWithPosition() {
        sessions.add(9, "HUMAN", "QUEUE"); // 前面已有 1 人排队
        Map<String, Object> out = svc.requestHuman(1L, null);
        ChatSession s = sessions.findById((Long) out.get("sessionId"));
        assertEquals("HUMAN", s.getMode());
        assertEquals("QUEUE", s.getStatus());
        assertEquals(0, s.getAiSolved());
        assertEquals(2L, out.get("position"));
        assertEquals(60L, out.get("estimateSec"));
        assertTrue(messages.rows.get(0).getContent().contains("第 **2** 位"));
    }

    @Test
    void requestHumanSwitchesExistingAiSession() {
        ChatSession s = sessions.add(1, "AI", "ACTIVE");
        Map<String, Object> out = svc.requestHuman(1L, s.getId());
        assertEquals(s.getId(), out.get("sessionId"));
        assertEquals("HUMAN", s.getMode());
        assertEquals("QUEUE", s.getStatus());
        assertEquals(0, s.getAiSolved(), "转人工的会话不算 AI 独立解决");
        assertEquals(1, sessions.updates);
    }

    @Test
    void requestHumanOnEndedSessionStartsNewOne() {
        ChatSession old = sessions.add(1, "AI", "ENDED");
        Map<String, Object> out = svc.requestHuman(1L, old.getId());
        assertNotEquals(old.getId(), out.get("sessionId"));
        assertEquals("ENDED", old.getStatus());
    }

    @Test
    void requestHumanWhenAlreadyServedReturnsAgentName() {
        ChatSession s = humanActive(1, agent02.getId());
        Map<String, Object> out = svc.requestHuman(1L, s.getId());
        assertEquals("客服二", out.get("agentName"));
        assertEquals(0, sessions.updates, "已是人工会话不重复改状态");
    }

    @Test
    void requestHumanOnOthersSessionRejected() {
        ChatSession s = sessions.add(1, "AI", "ACTIVE");
        assertEquals("会话不存在", msg(() -> svc.requestHuman(2L, s.getId())));
    }

    @Test
    void rateValidatesRangeAndOwnership() {
        ChatSession s = sessions.add(1, "AI", "ENDED");
        assertEquals("评分为 1-5 星", msg(() -> svc.rate(1L, s.getId(), 0)));
        assertEquals("评分为 1-5 星", msg(() -> svc.rate(1L, s.getId(), 6)));
        assertEquals("评分为 1-5 星", msg(() -> svc.rate(1L, s.getId(), null)));
        assertEquals("会话不存在", msg(() -> svc.rate(2L, s.getId(), 5)));
        svc.rate(1L, s.getId(), 5);
        assertEquals(5, s.getRating());
    }

    @Test
    void endChecksRoleAndIsIdempotent() {
        ChatSession s = humanActive(1, agent01.getId());
        assertEquals("会话不存在", msg(() -> svc.end(user01, 404L)));
        assertEquals("无权操作", msg(() -> svc.end(user02, s.getId())));
        assertEquals("这不是您接待的会话", msg(() -> svc.end(agent02, s.getId())));
        svc.end(agent01, s.getId());
        assertEquals("ENDED", s.getStatus());
        assertNotNull(s.getEndTime());
        svc.end(user01, s.getId());
        assertEquals(1, sessions.updates, "已结束的会话再次结束不写库");
    }

    @Test
    void pollReturnsQueuePositionAndNewMessagesOnly() {
        sessions.add(9, "HUMAN", "QUEUE");
        ChatSession s = sessions.add(1, "HUMAN", "QUEUE");
        ChatMessage first = svc.saveMsg(s.getId(), "USER", 1L, "在吗");
        svc.saveMsg(s.getId(), "AI", null, "排队中");
        Map<String, Object> out = svc.poll(user01, s.getId(), first.getId());
        assertEquals("QUEUE", out.get("status"));
        assertEquals(2L, out.get("position"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> msgs = (List<Map<String, Object>>) out.get("messages");
        assertEquals(1, msgs.size());
        assertEquals("排队中", msgs.get(0).get("content"));
    }

    @Test
    void pollShowsAgentNameAndChecksOwnership() {
        ChatSession s = humanActive(1, agent01.getId());
        assertEquals("客服一", svc.poll(user01, s.getId(), null).get("agentName"));
        assertEquals("无权查看", msg(() -> svc.poll(user02, s.getId(), null)));
        assertEquals("会话不存在", msg(() -> svc.poll(user01, 404L, null)));
    }

    @Test
    void waitSecondsFromStartTime() {
        ChatSession s = new ChatSession();
        assertEquals(0, ChatServiceImpl.waitSeconds(s));
        s.setStartTime(LocalDateTime.now().minusSeconds(90));
        long w = ChatServiceImpl.waitSeconds(s);
        assertTrue(w >= 89 && w <= 92, String.valueOf(w));
    }
}
