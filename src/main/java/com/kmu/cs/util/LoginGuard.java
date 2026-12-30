package com.kmu.cs.util;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * 登录失败次数限制（防暴力破解密码，issue #19）。
 * 规则：同一账号连续输错 {@code maxFails} 次后锁定 {@code lockMillis}，锁定期间即使密码正确也不能登录；
 * 登录成功清零；锁定到期后重新计数；两次失败间隔超过 {@code lockMillis} 也重新计数（一个月前输错 4 次不会让今天错 1 次就被锁）。
 *
 * 为什么按「账号」而不是按 IP 计数：演示和部署都在 Nginx / 校园网 NAT 后面，很多人共用一个出口 IP，
 * 按 IP 锁会误伤；按账号锁的代价是别人可以故意输错把某个账号锁住 15 分钟，所以锁定时间不设太长。
 * 不存在的账号同样计数和锁定，这样从提示上看不出账号是否存在。
 *
 * 为什么放内存不放数据库：单机 Tomcat 部署，重启后清零可以接受；多实例部署时要改为存到数据库或 Redis（已写入架构文档）。
 * 时钟通过 {@link LongSupplier} 传入，单元测试里可以「快进时间」，不用真的等 15 分钟。
 */
public class LoginGuard {

    /**
     * 记录条数超过这个值时清理一次过期记录，防止被随机账号名刷爆内存。
     * 只清理「锁定已到期」和「最后一次失败已超过锁定时长」的记录：如果连进行中的计数也清掉，
     * 攻击者先用大量随机账号名把表刷满，就能把目标账号的失败次数清零，锁定形同虚设。
     */
    private static final int MAX_ENTRIES = 10_000;

    private final int maxFails;
    private final long lockMillis;
    private final LongSupplier clock;
    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    private static final class Entry {
        int fails;
        long lockedUntil;
        long lastFail;
    }

    public LoginGuard(int maxFails, long lockMillis, LongSupplier clock) {
        this.maxFails = maxFails;
        this.lockMillis = lockMillis;
        this.clock = clock;
    }

    private static String key(String username) {
        return username == null ? "" : username.trim().toLowerCase();
    }

    /** 账号处于锁定期时返回剩余分钟数（向上取整，至少 1），否则返回 0 */
    public int lockedMinutesLeft(String username) {
        Entry e = entries.get(key(username));
        if (e == null) return 0;
        synchronized (e) {
            long left = e.lockedUntil - clock.getAsLong();
            if (left <= 0) {
                if (e.lockedUntil > 0) { // 锁定到期：重新计数
                    e.lockedUntil = 0;
                    e.fails = 0;
                }
                return 0;
            }
            return (int) Math.max(1, (left + 59_999) / 60_000);
        }
    }

    /** 记一次失败，返回还剩几次机会；返回 0 表示这次失败触发了锁定 */
    public int recordFailure(String username) {
        if (entries.size() > MAX_ENTRIES) purge();
        Entry e = entries.computeIfAbsent(key(username), k -> new Entry());
        synchronized (e) {
            long now = clock.getAsLong();
            if (e.lockedUntil == 0 && now - e.lastFail > lockMillis) e.fails = 0;
            e.lastFail = now;
            e.fails++;
            if (e.fails >= maxFails) {
                e.lockedUntil = now + lockMillis;
                return 0;
            }
            return maxFails - e.fails;
        }
    }

    public void recordSuccess(String username) {
        entries.remove(key(username));
    }

    public int getLockMinutes() {
        return (int) (lockMillis / 60_000);
    }

    private void purge() {
        long now = clock.getAsLong();
        entries.values().removeIf(e -> e.lockedUntil > 0 ? e.lockedUntil <= now : now - e.lastFail > lockMillis);
    }
}
