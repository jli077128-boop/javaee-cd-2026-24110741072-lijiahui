package com.kmu.cs.job;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 定时任务的一轮执行：Service 抛异常时只记日志返回 0，不让调度线程退出（否则后续不再执行） */
class TicketAutoCloseJobTest {

    @Test
    void runOnceReturnsClosedCount() {
        assertEquals(3, TicketAutoCloseJob.runOnce(72, h -> h == 72 ? 3 : -1));
    }

    @Test
    void runOnceSwallowsServiceFailure() {
        assertEquals(0, TicketAutoCloseJob.runOnce(72, h -> { throw new RuntimeException("数据库连接中断"); }));
    }

    @Test
    void envIntFallsBackToDefault() {
        assertEquals(72, TicketAutoCloseJob.envInt("CS_TEST_NOT_SET_" + System.nanoTime(), 72));
    }
}
