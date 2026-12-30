package com.kmu.cs.job;

import com.kmu.cs.service.ServiceFactory;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.IntUnaryOperator;
import java.util.logging.Logger;

/**
 * 工单超时自动关闭：「已解决」超过 N 小时用户仍未确认，定时任务把它关掉（业务规则见接口清单「工单状态机」）。
 * <ul>
 *   <li>CS_TICKET_AUTO_CLOSE_HOURS：超时小时数，默认 72；填 0 关闭此功能</li>
 *   <li>CS_TICKET_AUTO_CLOSE_INTERVAL_SECONDS：检查间隔，默认 600 秒（10 分钟）</li>
 * </ul>
 * 由 AppContextListener 在连接池初始化之后启动、应用关闭时停止；单线程守护线程，任务异常只记日志，不影响下一轮。
 */
public final class TicketAutoCloseJob {

    private static final Logger LOG = Logger.getLogger(TicketAutoCloseJob.class.getName());
    private static ScheduledExecutorService pool;

    private TicketAutoCloseJob() {
    }

    static int envInt(String name, int def) {
        String v = System.getenv(name);
        if (v == null || v.isBlank()) return def;
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            LOG.warning(name + " 不是整数（" + v + "），使用默认值 " + def);
            return def;
        }
    }

    public static int hours() { return envInt("CS_TICKET_AUTO_CLOSE_HOURS", 72); }

    /** 执行一轮；抽出来便于测试，closer 为 TicketService::autoCloseResolved */
    static int runOnce(int hours, IntUnaryOperator closer) {
        try {
            int n = closer.applyAsInt(hours);
            if (n > 0) LOG.info("[工单超时自动关闭] 本轮关闭 " + n + " 张（已解决超过 " + hours + " 小时）");
            return n;
        } catch (RuntimeException e) {
            LOG.warning("[工单超时自动关闭] 本轮失败，下一轮重试：" + e);
            return 0;
        }
    }

    public static synchronized void start() {
        int hours = hours();
        if (hours <= 0 || pool != null) return;
        int interval = Math.max(1, envInt("CS_TICKET_AUTO_CLOSE_INTERVAL_SECONDS", 600));
        pool = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "ticket-auto-close");
            t.setDaemon(true);
            return t;
        });
        pool.scheduleWithFixedDelay(() -> runOnce(hours, h -> ServiceFactory.ticket().autoCloseResolved(h)), interval, interval, TimeUnit.SECONDS);
        LOG.info("[工单超时自动关闭] 已启动：已解决超过 " + hours + " 小时自动关闭，每 " + interval + " 秒检查一次");
    }

    public static synchronized void stop() {
        if (pool != null) {
            pool.shutdownNow();
            pool = null;
        }
    }
}
