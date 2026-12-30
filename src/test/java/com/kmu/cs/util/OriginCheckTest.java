package com.kmu.cs.util;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** CSRF 来源校验（issue #18）：Origin / Referer 与 Host 比较，白名单，缺省放行。 */
class OriginCheckTest {

    private static final Set<String> NONE = Collections.emptySet();

    @Test
    void sameOriginAllowed() {
        assertTrue(OriginCheck.allowed("http://localhost:8080", null, "localhost:8080", NONE));
        assertTrue(OriginCheck.allowed(null, "http://localhost:8080/cs/user/chat.action", "localhost:8080", NONE));
        assertTrue(OriginCheck.allowed("https://CS.example.com", null, "cs.example.com", NONE), "默认端口不写，大小写不敏感");
    }

    @Test
    void crossSiteRejected() {
        assertFalse(OriginCheck.allowed("http://evil.com", null, "localhost:8080", NONE));
        assertFalse(OriginCheck.allowed("http://localhost:9090", null, "localhost:8080", NONE), "端口不同也算跨站");
        assertFalse(OriginCheck.allowed(null, "http://evil.com/a.html", "localhost:8080", NONE));
        assertFalse(OriginCheck.allowed("null", null, "localhost:8080", NONE), "沙箱 iframe 的 Origin: null");
        assertFalse(OriginCheck.allowed("not a url", null, "localhost:8080", NONE));
    }

    @Test
    void originTakesPrecedenceOverReferer() {
        assertFalse(OriginCheck.allowed("http://evil.com", "http://localhost:8080/cs/", "localhost:8080", NONE));
    }

    @Test
    void noHeadersAllowedForNonBrowserClients() {
        assertTrue(OriginCheck.allowed(null, null, "localhost:8080", NONE));
        assertTrue(OriginCheck.allowed("", " ", "localhost:8080", NONE));
    }

    @Test
    void whitelistFromEnv() {
        Set<String> extra = OriginCheck.parse(" CS.example.com , 124.220.4.69:8080 ,");
        assertEquals(2, extra.size());
        assertTrue(OriginCheck.allowed("http://124.220.4.69:8080", null, "127.0.0.1:8080", extra), "反向代理改写 Host 时靠白名单");
        assertTrue(OriginCheck.allowed("https://cs.example.com", null, "127.0.0.1:8080", extra));
        assertTrue(OriginCheck.parse(null).isEmpty());
    }
}
