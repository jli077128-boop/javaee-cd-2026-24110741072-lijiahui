package com.kmu.cs.service.impl;

import com.kmu.cs.entity.ChatSession;
import com.kmu.cs.entity.SysUser;
import com.kmu.cs.entity.Ticket;
import com.kmu.cs.util.BizException;
import com.kmu.cs.util.Rules;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import static com.kmu.cs.service.impl.FakeDaos.user;
import static org.junit.jupiter.api.Assertions.*;

/**
 * TicketServiceImpl 单元测试：通过构造器注入手写假 DAO 与假事务，不连数据库。
 * 覆盖：新建（编号、自动分类、事务提交）、数据库异常回滚、状态流转与权限、分配、备注。
 */
class TicketServiceImplTest {

    private FakeDaos.Tickets tickets;
    private FakeDaos.Records records;
    private FakeDaos.Users users;
    private FakeDaos.Sessions sessions;
    private FakeDaos.FakeTx tx;
    private TicketServiceImpl svc;

    private final SysUser user01 = user(1, "USER", "用户一", 1);
    private final SysUser user02 = user(2, "USER", "用户二", 1);
    private final SysUser agent01 = user(11, "AGENT", "客服一", 1);
    private final SysUser agent02 = user(12, "AGENT", "客服二", 1);
    private final SysUser agentOff = user(13, "AGENT", "客服三", 0);
    private final SysUser admin = user(99, "ADMIN", "管理员", 1);

    @BeforeEach
    void setUp() {
        tickets = new FakeDaos.Tickets();
        records = new FakeDaos.Records();
        users = new FakeDaos.Users().add(user01).add(user02).add(agent01).add(agent02).add(agentOff).add(admin);
        sessions = new FakeDaos.Sessions();
        tx = new FakeDaos.FakeTx();
        svc = new TicketServiceImpl(tickets, records, users, sessions, tx);
    }

    private Ticket form(String title, String content) {
        Ticket t = new Ticket();
        t.setTitle(title);
        t.setContent(content);
        return t;
    }

    /** 直接放一张指定状态的工单进假表 */
    private Ticket seed(String status, Long assigneeId) {
        Ticket t = form("测试工单", "内容");
        t.setUserId(user01.getId());
        t.setStatus(status);
        t.setAssigneeId(assigneeId);
        tickets.insert(t);
        return t;
    }

    private String msg(Runnable r) {
        return assertThrows(BizException.class, r::run).getMessage();
    }

    // ---------------- 新建与事务 ----------------

    @Test
    void createCommitsAndNumbersTicketsByDay() {
        String day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        Ticket a = svc.create(form("申请退款一直没到账", "订单 123"), user01);
        Ticket b = svc.create(form("第二张", null), user01);
        assertEquals("TK" + day + "001", a.getTicketNo());
        assertEquals("TK" + day + "002", b.getTicketNo());
        assertEquals("PENDING", a.getStatus());
        assertEquals(Rules.classify("申请退款一直没到账订单 123")[0], a.getCategory());
        assertEquals(List.of("begin", "commit", "begin", "commit"), tx.calls);
        assertEquals(List.of("CREATE", "AI"), List.of(records.rows.get(0).getAction(), records.rows.get(1).getAction()));
    }

    @Test
    void createIgnoresCategoryOutsideDictionaryAndBadPriority() {
        Ticket in = form("登录不上", null);
        in.setCategory("随便写的分类");
        in.setPriority("SUPER");
        Ticket t = svc.create(in, user01);
        assertEquals(Rules.classify("登录不上")[0], t.getCategory());
        assertEquals(Rules.classify("登录不上")[1], t.getPriority());
    }

    @Test
    void createFromSessionMarksSessionNotSolvedByAi() {
        ChatSession s = sessions.add(1, "AI", "ACTIVE");
        Ticket in = form("AI 没解决", null);
        in.setSessionId(s.getId());
        svc.create(in, user01);
        assertEquals(0, sessions.findById(s.getId()).getAiSolved());
    }

    @Test
    void createValidationErrorRollsBackAndInsertsNothing() {
        assertEquals("请填写问题标题", msg(() -> svc.create(form("   ", null), user01)));
        assertEquals("标题不能超过 100 个字", msg(() -> svc.create(form("长".repeat(101), null), user01)));
        assertEquals("问题描述不能超过 2000 个字", msg(() -> svc.create(form("标题", "长".repeat(2001)), user01)));
        assertTrue(tickets.rows.isEmpty());
        assertEquals(List.of("begin", "rollback", "begin", "rollback", "begin", "rollback"), tx.calls);
    }

    @Test
    void databaseErrorOnTicketInsertRollsBack() {
        tickets.failNextInsert = true;
        RuntimeException e = assertThrows(RuntimeException.class, () -> svc.create(form("标题", null), user01));
        assertFalse(e instanceof BizException);
        assertEquals(List.of("begin", "rollback"), tx.calls);
        assertTrue(records.rows.isEmpty());
    }

    /** 工单已插入、写处理记录时数据库出错：整个事务回滚，不提交（真实数据库中工单行随之撤销） */
    @Test
    void databaseErrorOnRecordInsertRollsBackWholeTransaction() {
        records.failNextInsert = true;
        assertThrows(RuntimeException.class, () -> svc.create(form("标题", null), user01));
        assertEquals(List.of("begin", "rollback"), tx.calls);
        assertFalse(tx.calls.contains("commit"));
    }

    @Test
    void agentCreatesTicketForSessionOwner() {
        ChatSession s = sessions.add(2, "HUMAN", "ACTIVE");
        Ticket t = svc.createByAgent(s.getId(), " ", "客户反馈", "HIGH", agent01);
        assertEquals(user02.getId(), t.getUserId());
        assertEquals(s.getTitle(), t.getTitle());
        assertEquals("PROCESSING", t.getStatus());
        assertEquals(agent01.getId(), t.getAssigneeId());
        assertEquals("HIGH", t.getPriority());
        assertEquals(3, records.rows.size());
        assertEquals(List.of("begin", "commit"), tx.calls);
    }

    @Test
    void agentCreateOnMissingSessionNeverOpensTransaction() {
        assertEquals("会话不存在", msg(() -> svc.createByAgent(404L, "t", null, null, agent01)));
        assertTrue(tx.calls.isEmpty());
    }

    @Test
    void agentCreateDatabaseErrorRollsBack() {
        ChatSession s = sessions.add(2, "HUMAN", "ACTIVE");
        tickets.failNextInsert = true;
        assertThrows(RuntimeException.class, () -> svc.createByAgent(s.getId(), "t", null, null, agent01));
        assertEquals(List.of("begin", "rollback"), tx.calls);
    }

    // ---------------- 查询权限 ----------------

    @Test
    void userCannotSeeOthersTicketButAdminCan() {
        Ticket t = seed("PENDING", null);
        assertEquals("无权查看该工单", msg(() -> svc.detail(t.getId(), user02)));
        assertSame(t, svc.detail(t.getId(), admin));
        assertSame(t, svc.detail(t.getId(), user01));
        assertEquals("工单不存在", msg(() -> svc.detail(404L, admin)));
    }

    @Test
    void recentOfUserKeepsFirstN() {
        for (int i = 0; i < 5; i++) seed("PENDING", null);
        assertEquals(3, svc.recentOfUser(user01.getId(), 3).size());
        assertEquals(5, svc.recentOfUser(user01.getId(), 10).size());
        assertEquals(5, svc.my(user01.getId()).size());
    }

    // ---------------- 状态流转与权限 ----------------

    @Test
    void fullLifecycleAgentProcessResolveThenUserCloses() {
        Ticket t = seed("PENDING", null);
        svc.updateStatus(t.getId(), "PROCESSING", null, agent01);
        assertEquals(agent01.getId(), t.getAssigneeId(), "客服开始处理无人负责的工单时自动分配给自己");
        assertEquals("标记为「已解决」时必须填写处理说明", msg(() -> svc.updateStatus(t.getId(), "RESOLVED", " ", agent01)));
        svc.updateStatus(t.getId(), "RESOLVED", "已退款", agent01);
        svc.updateStatus(t.getId(), "CLOSED", null, user01);
        assertEquals("CLOSED", t.getStatus());
        assertEquals(List.of("PROCESS", "RESOLVE", "CLOSE"),
                records.listByTicket(t.getId()).stream().map(r -> r.getAction()).collect(java.util.stream.Collectors.toList()));
        assertEquals("开始处理", records.rows.get(0).getContent());
        assertEquals("已退款", records.rows.get(1).getContent());
    }

    @Test
    void closedTicketIsTerminal() {
        Ticket t = seed("CLOSED", agent01.getId());
        assertTrue(msg(() -> svc.updateStatus(t.getId(), "PROCESSING", null, agent01)).startsWith("工单已关闭"));
    }

    @Test
    void userCanOnlyCloseOwnResolvedTicket() {
        Ticket t = seed("PENDING", null);
        assertEquals("客服标记「已解决」后才能确认关闭", msg(() -> svc.updateStatus(t.getId(), "CLOSED", null, user01)));
        assertEquals("无权操作", msg(() -> svc.updateStatus(t.getId(), "CLOSED", null, user02)));
        assertEquals("无权操作", msg(() -> svc.updateStatus(t.getId(), "PROCESSING", null, user01)));
    }

    @Test
    void agentCannotTouchTicketAssignedToAnotherAgent() {
        Ticket t = seed("PROCESSING", agent01.getId());
        assertEquals("该工单已分配给其他客服，无权操作", msg(() -> svc.updateStatus(t.getId(), "RESOLVED", "x", agent02)));
        assertEquals("该工单已分配给其他客服，无权操作", msg(() -> svc.addNote(t.getId(), "备注", agent02)));
        svc.updateStatus(t.getId(), "RESOLVED", "管理员代处理", admin);
        assertEquals("RESOLVED", t.getStatus());
    }

    @Test
    void updateStatusRejectsBadInput() {
        Ticket t = seed("PENDING", null);
        assertEquals("工单不存在", msg(() -> svc.updateStatus(404L, "PROCESSING", null, admin)));
        assertEquals("处理说明不能超过 255 个字", msg(() -> svc.updateStatus(t.getId(), "PROCESSING", "长".repeat(256), admin)));
        assertEquals("状态不正确", msg(() -> svc.updateStatus(t.getId(), "DONE", null, admin)));
        assertTrue(msg(() -> svc.updateStatus(t.getId(), "RESOLVED", "x", admin)).startsWith("不允许从「待处理」"));
        assertEquals(0, tickets.updates, "被拒绝的变更不写库");
        assertTrue(records.rows.isEmpty());
    }

    // ---------------- 分配与备注 ----------------

    @Test
    void assignMovesPendingToProcessing() {
        Ticket t = seed("PENDING", null);
        svc.assign(t.getId(), agent02.getId(), admin);
        assertEquals("PROCESSING", t.getStatus());
        assertEquals(agent02.getId(), t.getAssigneeId());
        assertEquals("已分配给客服二", records.rows.get(0).getContent());
    }

    @Test
    void assignRejectsDisabledOrNonAgentOrClosed() {
        Ticket t = seed("PENDING", null);
        assertEquals("该客服账号已被禁用，不能分配", msg(() -> svc.assign(t.getId(), agentOff.getId(), admin)));
        assertEquals("工单或客服不存在", msg(() -> svc.assign(t.getId(), user02.getId(), admin)));
        assertEquals("工单或客服不存在", msg(() -> svc.assign(t.getId(), null, admin)));
        assertEquals("工单或客服不存在", msg(() -> svc.assign(404L, agent01.getId(), admin)));
        Ticket closed = seed("CLOSED", agent01.getId());
        assertEquals("已关闭的工单不能重新分配", msg(() -> svc.assign(closed.getId(), agent02.getId(), admin)));
        assertEquals(0, tickets.updates);
    }

    @Test
    void addNoteValidatesAndRecords() {
        Ticket t = seed("PROCESSING", agent01.getId());
        assertEquals("备注不能为空", msg(() -> svc.addNote(t.getId(), "  ", agent01)));
        assertEquals("备注不能超过 255 个字", msg(() -> svc.addNote(t.getId(), "长".repeat(256), agent01)));
        assertEquals("工单不存在", msg(() -> svc.addNote(404L, "x", agent01)));
        svc.addNote(t.getId(), "已联系客户", agent01);
        assertEquals(1, svc.records(t.getId()).size());
    }

    @Test
    void ruleClassifyWithoutLlmTruncatesSummary() {
        Map<String, Object> r = svc.classify("长".repeat(40));
        assertEquals("用户反馈：" + "长".repeat(28) + "…", r.get("summary"));
        assertEquals("", svc.classify(null).get("summary"));
    }
}
