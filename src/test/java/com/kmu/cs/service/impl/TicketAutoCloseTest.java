package com.kmu.cs.service.impl;

import com.kmu.cs.entity.Ticket;
import com.kmu.cs.entity.TicketRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 「已解决」超时自动关闭（第 3 轮评语 ★1）：用假 DAO 与假事务验证规则，不连数据库。
 * 覆盖：超时才关、未超时 / 其他状态不动、写系统处理记录、记录写入失败整张回滚且不影响下一张、hours≤0 不执行。
 */
class TicketAutoCloseTest {

    private FakeDaos.Tickets tickets;
    private FakeDaos.Records records;
    private FakeDaos.FakeTx tx;
    private TicketServiceImpl svc;
    private long nextId = 1;

    @BeforeEach
    void setUp() {
        tickets = new FakeDaos.Tickets();
        records = new FakeDaos.Records();
        tx = new FakeDaos.FakeTx();
        svc = new TicketServiceImpl(tickets, records, new FakeDaos.Users(), new FakeDaos.Sessions(), tx);
    }

    private Ticket seed(String status, int hoursAgo) {
        Ticket t = new Ticket();
        t.setId(nextId++);
        t.setUserId(1L);
        t.setTitle("测试工单");
        t.setStatus(status);
        t.setUpdateTime(LocalDateTime.now().minusHours(hoursAgo));
        tickets.rows.put(t.getId(), t);
        return t;
    }

    @Test
    void closesOnlyResolvedOlderThanLimit() {
        Ticket old = seed("RESOLVED", 73);
        Ticket fresh = seed("RESOLVED", 71);
        Ticket processing = seed("PROCESSING", 100);
        Ticket pending = seed("PENDING", 100);

        assertEquals(1, svc.autoCloseResolved(72));
        assertEquals("CLOSED", old.getStatus());
        assertEquals("RESOLVED", fresh.getStatus());
        assertEquals("PROCESSING", processing.getStatus());
        assertEquals("PENDING", pending.getStatus());
    }

    @Test
    void writesSystemRecord() {
        Ticket old = seed("RESOLVED", 80);
        svc.autoCloseResolved(72);
        List<TicketRecord> rs = records.listByTicket(old.getId());
        assertEquals(1, rs.size());
        TicketRecord r = rs.get(0);
        assertEquals("CLOSE", r.getAction());
        assertNull(r.getOperatorId());
        assertEquals("系统", r.getOperatorName());
        assertEquals("已解决超过 72 小时用户未确认，系统自动关闭", r.getContent());
        assertEquals(List.of("begin", "commit"), tx.calls);
    }

    @Test
    void recordFailureRollsBackThatTicketOnlyAndContinues() {
        Ticket a = seed("RESOLVED", 80);
        Ticket b = seed("RESOLVED", 90);
        records.failNextInsert = true;

        assertEquals(1, svc.autoCloseResolved(72));
        // 第一张写记录失败：假事务只记录调用，这里验证 Service 调了 rollback，并继续处理第二张
        assertEquals(List.of("begin", "rollback", "begin", "commit"), tx.calls);
        assertEquals("CLOSED", b.getStatus());
        assertEquals(1, records.listByTicket(b.getId()).size());
        assertTrue(records.listByTicket(a.getId()).isEmpty());
    }

    @Test
    void zeroOrNegativeHoursDisables() {
        Ticket old = seed("RESOLVED", 1000);
        assertEquals(0, svc.autoCloseResolved(0));
        assertEquals(0, svc.autoCloseResolved(-1));
        assertEquals("RESOLVED", old.getStatus());
        assertTrue(tx.calls.isEmpty());
    }

    @Test
    void ticketChangedMeanwhileIsSkipped() {
        // 列表查出来之后、条件更新之前，用户已确认关闭：条件更新影响 0 行，不写记录
        Ticket old = seed("RESOLVED", 80);
        tickets.beforeConditionalClose = id -> tickets.rows.get(id).setStatus("CLOSED");
        assertEquals(0, svc.autoCloseResolved(72));
        assertTrue(records.listByTicket(old.getId()).isEmpty());
        assertEquals(List.of("begin", "commit"), tx.calls);
    }
}
