package com.kmu.cs.util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

/** 登录失败次数限制（issue #19）：用可控时钟验证锁定、到期解锁、成功清零。 */
class LoginGuardTest {

    private final AtomicLong now = new AtomicLong(1_000_000L);
    private LoginGuard guard;

    @BeforeEach
    void setUp() {
        guard = new LoginGuard(5, 15 * 60_000L, now::get);
    }

    @Test
    void locksAfterFiveFailures() {
        for (int i = 4; i >= 1; i--) assertEquals(i, guard.recordFailure("user01"));
        assertEquals(0, guard.lockedMinutesLeft("user01"));
        assertEquals(0, guard.recordFailure("user01"), "第 5 次失败触发锁定");
        assertEquals(15, guard.lockedMinutesLeft("user01"));
    }

    @Test
    void unlocksAfterLockTimeAndCountsAgain() {
        for (int i = 0; i < 5; i++) guard.recordFailure("user01");
        now.addAndGet(14 * 60_000L + 1);
        assertEquals(1, guard.lockedMinutesLeft("user01"), "剩余不足 1 分钟按 1 分钟提示");
        now.addAndGet(60_000L);
        assertEquals(0, guard.lockedMinutesLeft("user01"));
        assertEquals(4, guard.recordFailure("user01"), "解锁后重新计数");
    }

    @Test
    void successResetsCounter() {
        for (int i = 0; i < 4; i++) guard.recordFailure("user01");
        guard.recordSuccess("user01");
        assertEquals(4, guard.recordFailure("user01"));
    }

    @Test
    void usernameIsCaseAndSpaceInsensitiveAndAccountsAreIndependent() {
        for (int i = 0; i < 5; i++) guard.recordFailure(i % 2 == 0 ? "User01" : " user01 ");
        assertTrue(guard.lockedMinutesLeft("user01") > 0);
        assertEquals(0, guard.lockedMinutesLeft("user02"), "锁一个账号不影响其他账号");
        assertEquals(0, guard.lockedMinutesLeft(null));
    }

    @Test
    void failuresFarApartDoNotAccumulate() {
        for (int i = 0; i < 4; i++) guard.recordFailure("user01");
        now.addAndGet(15 * 60_000L + 1);
        assertEquals(4, guard.recordFailure("user01"), "距上次失败超过 15 分钟，重新计数");
    }

    @Test
    void floodingRandomNamesCannotResetActiveCounter() {
        for (int i = 0; i < 4; i++) guard.recordFailure("user01");
        for (int i = 0; i < 10_001; i++) guard.recordFailure("random" + i); // 触发清理
        guard.recordFailure("random-last");
        assertEquals(0, guard.recordFailure("user01"), "清理不能清掉进行中的计数，第 5 次仍触发锁定");
    }
}
