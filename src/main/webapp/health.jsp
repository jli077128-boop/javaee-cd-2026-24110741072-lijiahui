<%@ page contentType="application/json;charset=UTF-8" pageEncoding="UTF-8" session="false"
         import="com.kmu.cs.util.HealthCheck,com.google.gson.GsonBuilder,java.util.Map" %><%--
  部署后健康检查（无需登录）：curl http://<host>:8080/cs/health.jsp
  数据库正常返回 200 + "status":"UP"，数据库连不上返回 503 + "status":"DOWN"。
  只有在服务器本机访问（curl http://127.0.0.1:8080/cs/health.jsp）才输出版本、数据库地址等详情，
  其他机器访问只返回 {"status":"UP"}，避免向公网暴露环境信息（安全自查表 S14）。
--%><%
    Map<String, Object> h = HealthCheck.check(application);
    if (!HealthCheck.isUp(h)) response.setStatus(503);
    response.setHeader("Cache-Control", "no-store");
    Map<String, Object> shown = HealthCheck.isLocal(request) ? h : HealthCheck.brief(h);
    out.print(new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(shown));
%>
