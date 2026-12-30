package com.kmu.cs.bench;

import com.kmu.cs.entity.SysUser;
import com.kmu.cs.service.ServiceFactory;
import com.kmu.cs.util.JsonUtil;
import com.kmu.cs.util.WebUtil;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 仅用于 Struts 2 与纯 Servlet 控制层开销对比（test-scripts/framework_bench.py），不打进 cs.war：
 * 放在 src/test 下，压测时才把编译结果复制进已部署应用的 WEB-INF/classes，由 @WebServlet 注解注册。
 * 与 /api/chat/sessions.action（ChatApiAction.sessions）做同一件事：取登录用户 → ChatService.mySessions → 同样的 {code,msg,data} JSON。
 * 区别只在控制层：这里没有拦截器栈（csrf / auth / defaultStack）、值栈和 json 结果类型。
 */
@WebServlet("/bench/sessions")
public class BenchSessionsServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        SysUser me = WebUtil.me(req);
        if (me == null || !"USER".equals(me.getRole())) {
            resp.setStatus(401);
            return;
        }
        JsonUtil.ok(resp, ServiceFactory.chat().mySessions(me.getId()));
    }
}
