package com.kmu.cs.action;

import org.apache.struts2.dispatcher.SessionMap;

/**
 * 退出登录：让 session 失效后重定向（redirectAction）到登录页。
 * 只接受 POST（导航里是一个小表单）：如果 GET 也能退出，外站放一张 &lt;img src=".../logout.action"&gt; 就能让用户被动下线，
 * 改成 POST 后这类请求还要经过 CsrfInterceptor 的来源校验。GET 访问不退出，回到首页（index.jsp 按角色跳转）。
 */
public class LogoutAction extends BaseAction {
    @Override
    public String execute() {
        if (!"POST".equalsIgnoreCase(request.getMethod())) return "home";
        if (session instanceof SessionMap) ((SessionMap) session).invalidate();
        return SUCCESS;
    }
}
