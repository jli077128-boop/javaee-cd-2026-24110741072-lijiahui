package com.kmu.cs.util;

import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * CSRF 防护：校验请求来源（issue #18）。用于 CsrfInterceptor（表单 / Ajax 的 POST）和 WebSocket 握手。
 *
 * 判断规则（OWASP「用标准请求头校验来源」做法）：
 *   1. 有 Origin 头：Origin 的 host[:port] 必须等于本次请求的 Host 头，或在白名单 CS_ALLOWED_ORIGINS 里；
 *   2. 没有 Origin、有 Referer：同样比较 Referer 的 host[:port]；
 *   3. 两个都没有：放行。浏览器发跨站 POST 时一定带 Origin，两者都没有的只会是 curl、测试脚本这类非浏览器客户端，
 *      它们拿不到用户浏览器里的 Cookie，构不成 CSRF。
 * 第二道防线是 Session Cookie 的 SameSite=Lax（META-INF/context.xml），跨站 POST 根本不会带上登录 Cookie。
 *
 * 没有用 Struts 的 token 拦截器：它要求每个表单和每个 Ajax 请求都带一次性令牌，
 * 对 WebSocket、JSON 接口改动面太大；来源校验一处拦截就能覆盖全部写操作。
 */
public final class OriginCheck {

    private OriginCheck() {
    }

    /** 环境变量 CS_ALLOWED_ORIGINS，逗号分隔，例如 "cs.example.com,124.220.4.69:8080"（反向代理改写了 Host 时用） */
    public static final Set<String> ALLOWED = parse(System.getenv("CS_ALLOWED_ORIGINS"));

    static Set<String> parse(String v) {
        if (v == null || v.isBlank()) return Collections.emptySet();
        return Arrays.stream(v.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .map(s -> s.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
    }

    public static boolean allowed(String origin, String referer, String host) {
        return allowed(origin, referer, host, ALLOWED);
    }

    static boolean allowed(String origin, String referer, String host, Set<String> extra) {
        String src = origin != null && !origin.isBlank() ? origin : referer;
        if (src == null || src.isBlank()) return true;
        if ("null".equals(src)) return false; // 沙箱 iframe、file:// 页面发出的请求，Origin 为字面量 "null"
        String srcHost = hostPort(src);
        if (srcHost == null) return false;
        return srcHost.equalsIgnoreCase(host == null ? "" : host.trim()) || extra.contains(srcHost.toLowerCase(Locale.ROOT));
    }

    /** 取 URL 的 host[:port]（默认端口不写），解析失败返回 null */
    static String hostPort(String url) {
        try {
            URI u = new URI(url.trim());
            if (u.getHost() == null) return null;
            return u.getPort() == -1 ? u.getHost() : u.getHost() + ":" + u.getPort();
        } catch (Exception e) {
            return null;
        }
    }
}
