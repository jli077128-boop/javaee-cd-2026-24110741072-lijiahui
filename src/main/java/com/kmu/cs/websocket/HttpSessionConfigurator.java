package com.kmu.cs.websocket;

import com.kmu.cs.util.OriginCheck;
import com.kmu.cs.util.WebUtil;
import javax.servlet.http.HttpSession;
import javax.websocket.HandshakeResponse;
import javax.websocket.server.HandshakeRequest;
import javax.websocket.server.ServerEndpointConfig;

/**
 * 握手时把 HttpSession 里的登录用户取出来，交给 WebSocket 端点使用（WebSocket 复用 Session 登录态）。
 * 同时在握手阶段校验来源，防止跨站 WebSocket 劫持（CSWSH）：WebSocket 不受同源策略限制，
 * 恶意网页可以带着用户的 Cookie 连上 /ws/chat，所以 Origin 不是本站就不放入登录用户（ChatEndpoint 会按未登录关闭连接）。
 */
public class HttpSessionConfigurator extends ServerEndpointConfig.Configurator {
    @Override
    public void modifyHandshake(ServerEndpointConfig sec, HandshakeRequest request, HandshakeResponse response) {
        String origin = first(request, "Origin");
        if (!OriginCheck.allowed(origin, null, first(request, "Host"))) return;
        Object hs = request.getHttpSession();
        if (hs instanceof HttpSession) {
            HttpSession session = (HttpSession) hs;
            Object u = session.getAttribute(WebUtil.LOGIN_USER);
            if (u != null) sec.getUserProperties().put("loginUser", u);
        }
    }

    private static String first(HandshakeRequest request, String name) {
        for (java.util.Map.Entry<String, java.util.List<String>> e : request.getHeaders().entrySet()) {
            if (e.getKey().equalsIgnoreCase(name) && e.getValue() != null && !e.getValue().isEmpty()) return e.getValue().get(0);
        }
        return null;
    }
}
