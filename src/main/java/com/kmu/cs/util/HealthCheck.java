package com.kmu.cs.util;

import javax.servlet.ServletContext;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import javax.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * 部署后健康检查：/cs/health.jsp 调用。
 * 返回应用版本、运行环境（JDK / Tomcat）、数据库连通性与 MySQL 版本、业务表数量。
 * 不需要登录，也不输出任何账号密码，可以给 deploy/verify.sh 或监控用。
 *
 * 详细信息（版本、数据库地址、错误原文）只给本机直连的请求；其他来源只返回 status（安全自查表 S14）。
 * 经反向代理转发的请求虽然来自 127.0.0.1，但带有 X-Forwarded-For，同样按外部请求处理。
 */
public final class HealthCheck {
    private HealthCheck() {
    }

    private static final Properties APP = new Properties();

    static {
        try (InputStream in = HealthCheck.class.getClassLoader().getResourceAsStream("app-version.properties")) {
            if (in != null) APP.load(in);
        } catch (Exception ignored) {
        }
    }

    public static Map<String, Object> check(ServletContext ctx) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", "UP");
        m.put("app", APP.getProperty("app.name", "cs-jsp"));
        m.put("version", APP.getProperty("app.version", "unknown"));
        m.put("contextPath", ctx.getContextPath());
        m.put("server", ctx.getServerInfo());
        m.put("servletApi", ctx.getMajorVersion() + "." + ctx.getMinorVersion());
        m.put("java", System.getProperty("java.version"));
        Map<String, Object> db = new LinkedHashMap<>();
        long t0 = System.currentTimeMillis();
        try (Connection c = DBUtil.getConnection(); Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT VERSION(), DATABASE(), "
                    + "(SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE())")) {
                rs.next();
                db.put("status", "OK");
                db.put("mysqlVersion", rs.getString(1));
                db.put("database", rs.getString(2));
                db.put("tables", rs.getInt(3));
            }
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM sys_user")) {
                rs.next();
                db.put("users", rs.getInt(1));
            }
        } catch (Exception e) {
            m.put("status", "DOWN");
            db.put("status", "FAIL");
            db.put("error", e.getMessage());
        }
        db.put("latencyMs", System.currentTimeMillis() - t0);
        db.put("url", DBUtil.jdbcUrlShort());
        db.put("configSource", DBUtil.configSource());
        m.put("db", db);
        m.put("time", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        return m;
    }

    /** 本机直连（127.0.0.1 / ::1）且不是代理转发的请求，才能看到详细信息 */
    public static boolean isLocal(HttpServletRequest req) {
        if (req.getHeader("X-Forwarded-For") != null || req.getHeader("Forwarded") != null) return false;
        try {
            return InetAddress.getByName(req.getRemoteAddr()).isLoopbackAddress();
        } catch (Exception e) {
            return false;
        }
    }

    /** 给外部请求看的版本：只有 UP / DOWN */
    public static Map<String, Object> brief(Map<String, Object> full) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", full.get("status"));
        return m;
    }

    public static boolean isUp(Map<String, Object> m) {
        return "UP".equals(m.get("status"));
    }
}
