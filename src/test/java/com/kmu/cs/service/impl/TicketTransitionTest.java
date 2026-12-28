package com.kmu.cs.service.impl;

import com.kmu.cs.util.BizException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

/** 工单状态机（UC11 / F12）：合法流转放行，非法流转抛中文提示。对应测试用例 TC-TK-04 ~ TC-TK-09。 */
class TicketTransitionTest {

    @ParameterizedTest(name = "{0} → {1} 合法")
    @CsvSource({
            "PENDING,PROCESSING", "PENDING,CLOSED",
            "PROCESSING,PENDING", "PROCESSING,RESOLVED",
            "RESOLVED,CLOSED", "RESOLVED,PROCESSING"})
    void allowed(String from, String to) {
        assertDoesNotThrow(() -> TicketServiceImpl.checkTransition(from, to, "已处理"));
    }

    @ParameterizedTest(name = "{0} → {1} 非法")
    @CsvSource({"PENDING,RESOLVED", "RESOLVED,PENDING"})
    void illegal(String from, String to) {
        BizException e = assertThrows(BizException.class, () -> TicketServiceImpl.checkTransition(from, to, "x"));
        assertTrue(e.getMessage().startsWith("不允许从「"), e.getMessage());
    }

    @Test
    void closedIsTerminal() {
        for (String to : new String[]{"PENDING", "PROCESSING", "RESOLVED"}) {
            BizException e = assertThrows(BizException.class, () -> TicketServiceImpl.checkTransition("CLOSED", to, "x"));
            assertTrue(e.getMessage().contains("工单已关闭"));
        }
    }

    @Test
    void sameStatusRejected() {
        BizException e = assertThrows(BizException.class, () -> TicketServiceImpl.checkTransition("PROCESSING", "PROCESSING", null));
        assertEquals("工单当前已经是「处理中」", e.getMessage());
    }

    @Test
    void resolveNeedsRemark() {
        assertThrows(BizException.class, () -> TicketServiceImpl.checkTransition("PROCESSING", "RESOLVED", null));
        assertThrows(BizException.class, () -> TicketServiceImpl.checkTransition("PROCESSING", "RESOLVED", "   "));
    }
}
