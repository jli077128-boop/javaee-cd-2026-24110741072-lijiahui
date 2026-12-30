package com.kmu.cs.interceptor;

import com.kmu.cs.util.JsonUtil;
import com.kmu.cs.util.OriginCheck;
import com.opensymphony.xwork2.Action;
import com.opensymphony.xwork2.ActionInvocation;
import com.opensymphony.xwork2.interceptor.AbstractInterceptor;
import org.apache.struts2.ServletActionContext;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * CSRF 拦截器：所有写操作（非 GET / HEAD）先校验来源，来源不是本站就拒绝（规则见 OriginCheck）。
 * 放在 struts.xml 每个拦截器栈的最前面，比 auth 还早：跨站伪造的请求连登录检查都不用走。
 *   - 页面请求：返回全局结果 forbidden（403 页面）
 *   - 接口请求（/api/*）：输出 403 JSON，和其他接口错误同一格式 {code, msg, data}
 */
public class CsrfInterceptor extends AbstractInterceptor {

    @Override
    public String intercept(ActionInvocation invocation) throws Exception {
        HttpServletRequest req = ServletActionContext.getRequest();
        String m = req.getMethod();
        if ("GET".equalsIgnoreCase(m) || "HEAD".equalsIgnoreCase(m)
                || OriginCheck.allowed(req.getHeader("Origin"), req.getHeader("Referer"), req.getHeader("Host"))) {
            return invocation.invoke();
        }
        HttpServletResponse resp = ServletActionContext.getResponse();
        if (invocation.getProxy().getNamespace().startsWith("/api/")) {
            JsonUtil.write(resp, 403, "请求来源不合法（跨站请求已拦截）", null);
            return Action.NONE;
        }
        resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
        return "forbidden";
    }
}
