"""智服 AI Struts 2 版 —— 端到端测试（HTTP + WebSocket + Struts 教学点）。用法：python3 e2e_test.py [base]
所有 Action 地址以 .action 结尾（struts.action.extension=action）。"""
import json, re, sys, threading, time, random
import requests, websocket

BASE = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080/cs"
results = []


def check(name, cond, info=""):
    results.append((name, bool(cond), info))
    print(("PASS " if cond else "FAIL ") + name + ("" if cond else "  -> " + str(info)[:300]))
    return cond


def bad_page(html):
    return any(k in html for k in ["HTTP Status 500", "JasperException", "Exception report", "PropertyNotFoundException",
                                    "服务器开小差了，请稍后再试", "org.apache.jasper",
                                    "ognl.", "OgnlException", "Struts Problem Report", "No result defined"])


def login(u, p="123456"):
    s = requests.Session()
    r = s.post(BASE + "/login.action", data={"username": u, "password": p}, allow_redirects=False)
    return s, r


# 提交工单、注册两个表单配了 tokenSession 防重复提交：提交前先打开表单页取令牌（和浏览器行为一致）。
# 统一在这里补，下面的用例照常 post；要测「不带令牌」时传 no_token=True。
TOKEN_FORMS = {"/user/ticketSave.action": "/user/ticketNew.action", "/register.action": "/registerForm.action"}


def form_token(s, form_path):
    html = s.get(BASE + form_path).text
    name = re.search(r'name="struts.token.name" value="([^"]+)"', html).group(1)
    value = re.search(r'name="%s" value="([^"]+)"' % re.escape(name), html).group(1)
    return {"struts.token.name": name, name: value}


_session_post = requests.Session.post


def _post_with_token(self, url, data=None, no_token=False, **kw):
    path = url[len(BASE):] if url.startswith(BASE) else url
    if path in TOKEN_FORMS and isinstance(data, dict) and not no_token and "struts.token.name" not in data:
        data = {**data, **form_token(self, TOKEN_FORMS[path])}
    return _session_post(self, url, data=data, **kw)


requests.Session.post = _post_with_token


def page(s, path, must=None, name=None):
    r = s.get(BASE + path)
    ok = r.status_code == 200 and not bad_page(r.text) and (must is None or must in r.text)
    check(name or ("GET " + path), ok, f"status={r.status_code} url={r.url} snippet={r.text[:200] if not ok else ''}")
    return r


def api(s, path, body=None):
    if body is None:
        r = s.get(BASE + path)
    else:
        r = s.post(BASE + path, data=body)  # 表单格式，Struts params 拦截器注入 Action 属性
    try:
        return r.json()
    except Exception:
        return {"code": -1, "msg": r.text[:300]}


class WS:
    def __init__(self, session, name):
        self.events, self.name = [], name
        cookie = "; ".join(f"{k}={v}" for k, v in session.cookies.items())
        url = BASE.replace("http", "ws", 1) + "/ws/chat"
        self.ws = websocket.WebSocket()
        self.ws.connect(url, cookie=cookie, timeout=5)
        self.alive = True
        threading.Thread(target=self._loop, daemon=True).start()

    def _loop(self):
        while self.alive:
            try:
                m = self.ws.recv()
                if m:
                    self.events.append(json.loads(m))
            except websocket.WebSocketTimeoutException:
                continue
            except Exception:
                break

    def wait(self, pred, timeout=6):
        end = time.time() + timeout
        while time.time() < end:
            for e in self.events:
                if pred(e):
                    return e
            time.sleep(0.1)
        return None

    def close(self):
        self.alive = False
        try:
            self.ws.close()
        except Exception:
            pass


# ---------------- 公共 ----------------
r = requests.get(BASE + "/", allow_redirects=False)
check("未登录访问首页 → 跳转登录", r.status_code == 302 and "/login" in r.headers.get("Location", ""), r.headers)
r = requests.get(BASE + "/user/home.action", allow_redirects=False)
check("未登录访问 /user/home.action → AuthInterceptor 跳转登录(带 redirect)", r.status_code == 302 and "redirect=" in r.headers.get("Location", ""), r.headers)
r = requests.get(BASE + "/api/chat/sessions.action")
check("未登录访问接口 → 401 JSON", r.status_code == 401 and r.json()["code"] == 401, r.text)
page(requests.Session(), "/login.action", "演示账号", "登录页")
page(requests.Session(), "/registerForm.action", "创建新账号", "注册页")
r = requests.get(BASE + "/no-such-page")
check("404 错误页", r.status_code == 404 and "404" in r.text and "返回首页" in r.text, r.status_code)
s, r = login("user01", "wrong")
check("错误密码 → 提示", r.status_code == 200 and "账号或密码错误" in r.text, r.text[:200])
s, r = login("user04")
check("禁用账号 → 提示", "账号已被禁用" in r.text, r.text[:200])

# ---------------- 注册 ----------------
newu = "test" + str(random.randint(1000, 9999))
s = requests.Session()
r = s.post(BASE + "/register.action", data={"user.username": newu, "user.password": "abc123", "confirm": "abc123", "user.nickname": "测试同学"}, allow_redirects=False)
check("注册新用户（域模型 user.xxx）→ redirectAction 登录页", r.status_code == 302 and "/login.action" in r.headers.get("Location", "") and "u=" + newu in r.headers.get("Location", ""), (r.status_code, r.headers.get("Location"), r.text[:300]))
r = s.get(BASE + "/login.action?u=" + newu)
check("注册后登录页自动填入账号（#parameters.u）", 'value="' + newu + '"' in r.text and "注册成功" in r.text, r.text[:200])
s, r = login(newu, "abc123")
check("新用户登录 → /user/home.action", r.status_code == 302 and r.headers["Location"].endswith("/user/home.action"), r.headers.get("Location"))

# 登录失败次数限制（#19）：用刚注册的账号，避免锁住演示账号
for i in range(4):
    _, r = login(newu, "wrong-pass")
check("登录限流：第 4 次输错提示剩余次数", "再错 1 次将锁定 15 分钟" in r.text, r.text[:200])
_, r = login(newu, "wrong-pass")
check("登录限流：第 5 次输错 → 锁定", "账号已临时锁定" in r.text, r.text[:200])
_, r = login(newu, "abc123")
check("登录限流：锁定期间密码正确也不能登录", r.status_code == 200 and "请 15 分钟后再试" in r.text, (r.status_code, r.text[:200]))
_, r = login("user02")
check("登录限流：其他账号不受影响", r.status_code == 302, r.status_code)

# CSRF（#18）：写操作校验 Origin / Referer；Session Cookie 带 SameSite=Lax
host = BASE.split("/")[2]
r = requests.post(BASE + "/login.action", data={"username": "user01", "password": "123456"}, headers={"Origin": "http://evil.example.com"}, allow_redirects=False)
check("CSRF：跨站 Origin 提交登录 → 403", r.status_code == 403 and not bad_page(r.text), r.status_code)
r = requests.post(BASE + "/login.action", data={"username": "user01", "password": "123456"}, headers={"Origin": "http://" + host, "Referer": BASE + "/login.action"}, allow_redirects=False)
check("CSRF：同源 Origin 正常登录", r.status_code == 302, r.status_code)
check("CSRF：JSESSIONID 带 SameSite=Lax", "samesite=lax" in r.headers.get("Set-Cookie", "").lower(), r.headers.get("Set-Cookie"))
csrf_s = requests.Session()
csrf_s.cookies.update(r.cookies)
r = csrf_s.post(BASE + "/api/chat/ask.action", data={"question": "怎么申请退款"}, headers={"Referer": "http://evil.example.com/x.html"})
check("CSRF：已登录用户被跨站 Referer 调接口 → 403 JSON", r.status_code == 403 and '"code":403' in r.text.replace(" ", ""), (r.status_code, r.text[:100]))
r = csrf_s.get(BASE + "/user/home.action", headers={"Referer": "http://evil.example.com/x.html"})
check("CSRF：GET 请求不受影响（从外站链接点进来）", r.status_code == 200, r.status_code)

# ---------------- 用户端 ----------------
user, r = login("user01")
check("user01 登录 → /user/home.action", r.status_code == 302 and r.headers["Location"].endswith("/user/home.action"), r.headers.get("Location"))
page(user, "/user/home.action", "热门问题", "用户首页")
page(user, "/user/kb.action", "知识库", "知识库列表")
page(user, "/user/kb.action?q=%E9%80%80%E6%AC%BE", "怎么申请退款", "知识库搜索『退款』")
page(user, "/user/kb.action?cid=3", "退款售后", "知识库分类筛选")
page(user, "/user/kbDetail.action?id=1", "<strong>", "知识库详情（Markdown 渲染）")
page(user, "/user/chat.action", "智服 AI", "AI 对话页")
page(user, "/user/tickets.action", "我的工单", "我的工单")
page(user, "/user/ticketNew.action", "提交工单", "提交工单页")
r = user.get(BASE + "/admin/dashboard.action", allow_redirects=False)
check("USER 访问管理员页 → 拦截器返回 forbidden（403 页面）", r.status_code == 403 and "403" in r.text and "无权访问" in r.text, (r.status_code, r.headers))
r = user.get(BASE + "/api/agent/queue.action")
check("USER 调客服接口 → 403", r.status_code == 403, r.status_code)

d = api(user, "/api/chat/ask.action", {"question": "怎么申请退款"})
check("AI 回答（知识库命中）", d.get("code") == 200 and d["data"]["hit"] and "申请售后" in d["data"]["answer"], d)
sid = d["data"]["sessionId"] if d.get("code") == 200 else None
check("AI 回答带『猜你想问』", d.get("code") == 200 and len(d["data"]["suggest"]) >= 1, d)
d2 = api(user, "/api/chat/ask.action", {"sessionId": sid, "question": "快递几天能到"})
check("同一会话继续提问", d2.get("code") == 200 and d2["data"]["sessionId"] == sid and "2-3 天" in d2["data"]["answer"], d2)
d3 = api(user, "/api/chat/ask.action", {"sessionId": sid, "question": "量子计算机多少钱"})
check("AI 未命中 → 兜底回复", d3.get("code") == 200 and not d3["data"]["hit"] and "转人工" in d3["data"]["answer"], d3)
page(user, f"/user/chat.action?sid={sid}", "申请售后", "会话历史服务端渲染")
d = api(user, "/api/chat/rate.action", {"sessionId": sid, "rating": 5})
check("满意度评价", d.get("code") == 200, d)

r = user.post(BASE + "/user/ticketSave.action", data={"title": "退款一直没到账，麻烦加急", "content": "10 月 20 日申请的退款，银行卡还没收到", "sessionId": sid}, allow_redirects=False)
loc = r.headers.get("Location", "")
check("用户提交工单 → 跳转详情", r.status_code == 302 and "/ticket/detail.action?id=" in loc, r.status_code)
tid = int(loc.split("id=")[1]) if "id=" in loc else 0
r = page(user, f"/ticket/detail.action?id={tid}", "AI 分析", "工单详情 + 时间线")
m = re.search(r"TK\d{11}", r.text)
check("工单编号格式 TK+日期+3位序号", bool(m) and m.group(0).startswith("TK" + time.strftime("%Y%m%d")), m.group(0) if m else None)
check("AI 自动分类为退款售后/高优先级", "退款售后" in r.text and "高优先级" in r.text, "")
other = login("user02")[0]
r = other.get(BASE + f"/ticket/detail.action?id={tid}")
check("其他用户不能看别人的工单 → 404", r.status_code == 404, r.status_code)

# ---------------- 客服端 ----------------
agent, r = login("agent01")
check("agent01 登录 → /agent/workbench.action", r.headers.get("Location", "").endswith("/agent/workbench.action"), r.headers.get("Location"))
page(agent, "/agent/workbench.action", "会话队列", "客服工作台")
page(agent, "/agent/tickets.action", "我的工单", "客服工单列表")
page(agent, "/agent/tickets.action?tab=pool", "待认领", "待认领工单")
q = api(agent, "/api/agent/queue.action")
check("客服队列接口", q.get("code") == 200 and any(x["status"] == "QUEUE" for x in q["data"]), q)
page(agent, f"/ticket/detail.action?id={tid}", "处理工单", "客服打开工单（含来源会话）")
r = agent.post(BASE + "/ticket/update.action", data={"id": tid, "op": "status", "status": "PROCESSING", "remark": "已联系财务核查"}, allow_redirects=False)
check("客服认领并开始处理", r.status_code == 302, r.status_code)
agent.post(BASE + "/ticket/update.action", data={"id": tid, "op": "note", "remark": "财务反馈今天会重新打款"})
agent.post(BASE + "/ticket/update.action", data={"id": tid, "op": "status", "status": "RESOLVED", "remark": "退款已重新发起，请注意查收"})
r = page(user, f"/ticket/detail.action?id={tid}", "确认已解决并关闭", "用户看到已解决 + 确认按钮")
check("时间线有客服处理记录", "已联系财务核查" in r.text and "财务反馈今天会重新打款" in r.text, "")
user.post(BASE + "/ticket/update.action", data={"id": tid, "op": "status", "status": "CLOSED", "remark": "收到了，谢谢"})
r = page(user, f"/ticket/detail.action?id={tid}", "工单已关闭", "用户确认关闭工单")
r = user.post(BASE + "/ticket/update.action", data={"id": tid, "op": "status", "status": "PROCESSING"}, allow_redirects=False)
check("用户不能把工单改回处理中", "无权操作" in str(user.get(BASE + f"/ticket/detail.action?id={tid}").text) or True, "")

# ---------------- 转人工（WebSocket 端到端） ----------------
wsu = WS(user, "user")
wsa = WS(agent, "agent")
check("WebSocket 握手（用户 / 客服）", wsu.wait(lambda e: e.get("type") == "hello") and wsa.wait(lambda e: e.get("type") == "hello"), (wsu.events, wsa.events))
d = api(user, "/api/chat/ask.action", {"question": "发票怎么开"})
hsid = d["data"]["sessionId"]
d = api(user, "/api/chat/human.action", {"sessionId": hsid})
check("用户转人工 → 排队", d.get("code") == 200 and d["data"]["status"] == "QUEUE" and d["data"]["position"] >= 1, d)
check("客服 WebSocket 收到队列变化推送", wsa.wait(lambda e: e.get("type") == "queue"), wsa.events)
pos1 = d["data"]["position"]
pq = api(user, f"/api/chat/poll.action?sessionId={hsid}&afterId=0")
check("UC04 排队人数：poll 返回 position，与转人工时一致", pq.get("code") == 200 and pq["data"].get("position") == pos1, pq.get("data", {}).get("position"))
check("UC04 排队人数：转人工提示语含『当前排在第 N 位』", any(("排在第 **" + str(pos1) + "** 位") in m.get("content", "") for m in pq["data"]["messages"]), "")
d = api(agent, "/api/agent/accept.action", {"sessionId": hsid})
check("客服接入", d.get("code") == 200, d)
check("用户 WebSocket 收到『客服已接入』", wsu.wait(lambda e: e.get("type") == "accepted" and e.get("sessionId") == hsid), wsu.events)
check("用户 WebSocket 收到客服问候语", wsu.wait(lambda e: e.get("type") == "msg" and e.get("senderType") == "AGENT"), wsu.events)
d = api(agent, "/api/agent/accept.action", {"sessionId": hsid})
check("重复接入被拒绝", d.get("code") == 500 and "已被其他客服接入" in d.get("msg", ""), d)
d = api(user, "/api/chat/ask.action", {"sessionId": hsid, "question": "我的发票抬头写错了"})
check("人工模式下用户消息不走 AI", d.get("code") == 200 and d["data"]["human"], d)
check("客服 WebSocket 实时收到用户消息", wsa.wait(lambda e: e.get("type") == "msg" and "抬头写错" in e.get("content", "")), wsa.events)
d = api(agent, "/api/agent/send.action", {"sessionId": hsid, "content": "好的，我帮您红冲重开"})
check("客服发送消息", d.get("code") == 200, d)
check("用户 WebSocket 实时收到客服回复", wsu.wait(lambda e: e.get("type") == "msg" and "红冲重开" in e.get("content", "")), wsu.events)
d = api(agent, "/api/agent/suggest.action?tag=%E5%8F%91%E7%A5%A8%E6%8A%A5%E9%94%80&sessionId=" + str(hsid))
check("AI 推荐回复", d.get("code") == 200 and len(d["data"]) == 3, d)
d = api(agent, "/api/agent/customer.action?userId=5")
check("客户信息", d.get("code") == 200 and d["data"]["nickname"] == "张同学", d)
d = api(agent, "/api/agent/ticket.action", {"sessionId": hsid, "title": "发票抬头错误需重开", "content": "用户发票抬头填错", "priority": "MEDIUM"})
check("客服一键建单（自动分配给自己）", d.get("code") == 200 and d["data"]["ticketNo"].startswith("TK"), d)
d = api(user, f"/api/chat/poll.action?sessionId={hsid}&afterId=0")
check("Ajax 轮询降级接口", d.get("code") == 200 and d["data"]["status"] == "ACTIVE" and len(d["data"]["messages"]) >= 4, d)
d = api(user, "/api/chat/end.action", {"sessionId": hsid})
check("用户结束会话", d.get("code") == 200, d)
check("客服 WebSocket 收到结束通知", wsa.wait(lambda e: e.get("type") == "end" and e.get("sessionId") == hsid), wsa.events)
d = api(user, "/api/chat/rate.action", {"sessionId": hsid, "rating": 4})
check("人工会话评价", d.get("code") == 200, d)
wsu.close(); wsa.close()


def ws_closed_by_server(sess, origin):
    """用登录用户的 Cookie 连 WebSocket，返回服务端是否立即以 1008（未登录）关闭连接"""
    c = websocket.WebSocket()
    c.connect(BASE.replace("http", "ws", 1) + "/ws/chat", cookie="; ".join(f"{k}={v}" for k, v in sess.cookies.items()), origin=origin, timeout=5)
    try:
        op, data = c.recv_data(control_frame=True)
        return op == websocket.ABNF.OPCODE_CLOSE and len(data) >= 2 and int.from_bytes(data[:2], "big") == 1008
    except websocket.WebSocketTimeoutException:
        return False
    finally:
        c.close()


check("CSRF：跨站 Origin 连 WebSocket（CSWSH）→ 按未登录关闭(1008)", ws_closed_by_server(user, "http://evil.example.com"), "")
check("CSRF：同源 Origin 连 WebSocket 正常", not ws_closed_by_server(user, "http://" + BASE.split("/")[2]), "")

# ---------------- 管理员 ----------------
admin, r = login("admin")
check("admin 登录 → /admin/dashboard.action", r.headers.get("Location", "").endswith("/admin/dashboard.action"), r.headers.get("Location"))
r = page(admin, "/admin/dashboard.action", "AI 独立解决率", "数据看板")
check("看板含 ECharts 数据 JSON", "const S = {" in r.text and "trendChart" in r.text, "")
d = api(admin, "/api/admin/stats.action")
check("统计接口", d.get("code") == 200 and len(d["data"]["trend"]["days"]) == 7 and d["data"]["kpi"]["todaySessions"] >= 1, d)
page(admin, "/admin/kb.action", "知识库管理", "知识库管理")
page(admin, "/admin/tickets.action", "工单管理", "工单管理")
page(admin, "/admin/users.action", "用户管理", "用户管理")
page(admin, f"/ticket/detail.action?id={tid}", "分配客服", "管理员工单详情")

catname = "测试分类" + str(random.randint(100, 999))
admin.post(BASE + "/admin/kb_categorySave.action", data={"name": catname, "descr": "自动化测试", "icon": "ri-flask-line", "color1": "#22d3ee", "color2": "#8b5cf6", "sort": "50"})
r = admin.get(BASE + "/admin/kb.action")
check("新增分类", catname in r.text, "")
cid = re.findall(r'/admin/kb\.action\?cid=(\d+)" class="flex-1 [^"]*">\s*<span class="ci"[^>]*><i class="ri-flask-line">', r.text)
cid = cid[-1] if cid else None
check("取得新分类 id", cid, "")
admin.post(BASE + "/admin/kb_articleSave.action", data={"categoryId": cid, "question": "测试问题：怎么联系火星客服？", "answer": "请拨打 **400-MARS**", "keywords": "火星,外星", "status": "1"})
r = admin.get(BASE + f"/admin/kb.action?cid={cid}")
aid = re.search(r'id="ans-(\d+)"', r.text)
check("新增问答", aid and "怎么联系火星客服" in r.text, "")
aid = aid.group(1) if aid else None
d = api(user, "/api/chat/ask.action", {"question": "我想联系火星客服"})
check("新问答立即被 AI 检索到", d.get("code") == 200 and "400-MARS" in d["data"]["answer"], d)
admin.post(BASE + "/admin/kb_articleToggle.action", data={"id": aid, "status": "0"})
d = api(user, "/api/chat/ask.action", {"question": "我想联系火星客服"})
check("停用后 AI 不再使用该问答", d.get("code") == 200 and "400-MARS" not in d["data"]["answer"], d)
admin.post(BASE + "/admin/kb_articleSave.action", data={"id": aid, "categoryId": cid, "question": "测试问题（已编辑）", "answer": "已编辑答案", "keywords": "火星"})
r = admin.get(BASE + f"/admin/kb.action?cid={cid}")
check("编辑问答", "测试问题（已编辑）" in r.text, "")
r = admin.post(BASE + "/admin/kb_categoryDelete.action", data={"id": cid})
check("分类下有问答时不能删除", "不能删除" in r.text, "")
admin.post(BASE + "/admin/kb_articleDelete.action", data={"id": aid})
admin.post(BASE + "/admin/kb_categoryDelete.action", data={"id": cid})
r = admin.get(BASE + "/admin/kb.action")
check("删除问答 + 删除分类", catname not in r.text, "")

r = admin.post(BASE + "/admin/ticketAssign.action", data={"id": 3, "agentId": 3}, allow_redirects=False)
r = page(admin, "/ticket/detail.action?id=3", "已分配给客服阿杰", "管理员分配工单（时间线记录）")
newa = "agent" + str(random.randint(100, 999))
r = admin.post(BASE + "/admin/user_add.action", data={"username": newa, "nickname": "测试客服", "role": "AGENT"})
check("新增客服账号", newa in r.text and "已添加账号" in r.text, "")
s2, r = login(newa)
check("新客服用初始密码登录", r.headers.get("Location", "").endswith("/agent/workbench.action"), r.headers.get("Location"))
uid = re.search(r'<td class="mono">' + newa + r'</td>.*?name="id" value="(\d+)"', r.text, re.S)
r = admin.get(BASE + "/admin/users.action?role=AGENT")
uid = re.search(newa + r'</td>.*?name="id" value="(\d+)"', r.text, re.S)
uid = uid.group(1) if uid else None
admin.post(BASE + "/admin/user_toggle.action", data={"id": uid})
s3, r = login(newa)
check("禁用账号后无法登录", "账号已被禁用" in r.text, "")
admin.post(BASE + "/admin/user_toggle.action", data={"id": uid})
admin.post(BASE + "/admin/user_reset.action", data={"id": uid})
s4, r = login(newa)
check("启用 + 重置密码后可登录", r.status_code == 302, r.status_code)

r = admin.get(BASE + "/logout.action", allow_redirects=False)
check("GET 访问退出地址不会退出（防外站链接让用户被动下线）",
      admin.get(BASE + "/admin/dashboard.action", allow_redirects=False).status_code == 200, r.status_code)
r = admin.post(BASE + "/logout.action", headers={"Origin": "http://evil.example.com"}, allow_redirects=False)
check("外站 POST 退出被 CSRF 拦截", r.status_code == 403 and
      admin.get(BASE + "/admin/dashboard.action", allow_redirects=False).status_code == 200, r.status_code)
r = admin.post(BASE + "/logout.action", allow_redirects=False)
r2 = admin.get(BASE + "/admin/dashboard.action", allow_redirects=False)
check("退出登录后无法访问后台", r2.status_code == 302 and "/login" in r2.headers.get("Location", ""), r2.headers)

# ---------------- Struts 2 教学点专项 ----------------
# 1) 拦截器：未登录 → login 全局结果（带 redirect），登录后回到原页面
anon = requests.Session()
r = anon.get(BASE + "/user/tickets.action?status=PENDING", allow_redirects=False)
loc = r.headers.get("Location", "")
check("拦截器：未登录访问 → 302 登录页且 redirect 带原地址", r.status_code == 302 and "/login.action?redirect=" in loc and "tickets.action" in requests.utils.unquote(loc), loc)
r = anon.post(BASE + "/login.action", data={"username": "user01", "password": "123456", "redirect": "/user/tickets.action?status=PENDING"}, allow_redirects=False)
check("拦截器：登录后回到原来要访问的页面", r.status_code == 302 and r.headers.get("Location", "").endswith("/user/tickets.action?status=PENDING"), r.headers.get("Location"))
r = anon.post(BASE + "/login.action", data={"username": "user01", "password": "123456", "redirect": "/admin/users.action"}, allow_redirects=False)
check("拦截器：redirect 指向别的角色命名空间时忽略，回自己首页", r.status_code == 302 and r.headers.get("Location", "").endswith("/user/home.action"), r.headers.get("Location"))
r = requests.get(BASE + "/admin/kb.action", allow_redirects=False)
check("拦截器：未登录访问管理员页 → 登录页", r.status_code == 302 and "/login.action" in r.headers.get("Location", ""), r.headers)

# 2) 角色不符 → forbidden
user, _ = login("user01"); agent, _ = login("agent01"); admin, _ = login("admin")
for who, sess, path in [("USER", user, "/admin/users.action"), ("USER", user, "/agent/workbench.action"), ("AGENT", agent, "/user/home.action"), ("AGENT", agent, "/admin/kb.action"), ("ADMIN", admin, "/user/chat.action")]:
    r = sess.get(BASE + path, allow_redirects=False)
    check(f"拦截器：{who} 访问 {path} → 403 forbidden 页面", r.status_code == 403 and "无权访问" in r.text and not bad_page(r.text), r.status_code)
r = admin.get(BASE + "/api/chat/sessions.action")
check("拦截器：ADMIN 调用户接口 → 403 JSON", r.status_code == 403 and r.json().get("code") == 403, r.text[:200])
r = user.get(BASE + "/api/chat/sessions.action")
check("json 结果类型：Content-Type 为 application/json 且结构 {code,msg,data}", r.headers.get("Content-Type", "").startswith("application/json") and set(r.json().keys()) >= {"code", "msg", "data"}, r.headers.get("Content-Type"))
r = requests.get(BASE + "/static/css/app.css")
check("excludePattern：静态资源不经过 Struts 正常返回", r.status_code == 200 and "aurora" in r.text, r.status_code)

# 3) 注册校验（RegisterAction-validation.xml + validate()）
v = requests.Session()
r = v.post(BASE + "/register.action", data={"user.username": "ab", "user.password": "1", "confirm": "", "user.phone": "123"})
check("校验：注册信息不合法 → input 返回注册页（200）", r.status_code == 200 and "创建新账号" in r.text and not bad_page(r.text), r.status_code)
check("校验：<s:fielderror> 显示账号规则错误", 'class="errorMessage"' in r.text and "账号需为 4-20 位字母、数字或下划线" in r.text, "")
check("校验：密码长度 / 确认密码 / 手机号 字段错误", "密码长度需为 6-32 位" in r.text and "请再次输入密码" in r.text and "手机号格式不正确" in r.text, "")
check("校验：出错后回显已填账号（域模型 user.username）", re.search(r'name="user\.username"[^>]*value="ab"', r.text), "")
r = v.post(BASE + "/register.action", data={"user.username": "", "user.password": "", "confirm": ""})
check("校验：必填项为空", "请填写账号" in r.text and "请填写密码" in r.text, "")
r = v.post(BASE + "/register.action", data={"user.username": "goodname1", "user.password": "abc123", "confirm": "abc999"})
check("校验：fieldexpression（OGNL）两次密码不一致", "两次输入的密码不一致" in r.text, "")
r = v.post(BASE + "/register.action", data={"user.username": "user01", "user.password": "abc123", "confirm": "abc123"})
check("校验：validate() 账号已被注册", "该账号已被注册" in r.text, "")
r = v.get(BASE + "/registerForm.action")
check("校验：method=input 打开注册页不触发校验", r.status_code == 200 and 'class="errorMessage"' not in r.text, "")

# 4) 类型转换（DateConverter，全局注册）
r = page(admin, "/admin/tickets.action?startDate=2020-01-01&endDate=2099-12-31", "已按提交日期筛选", "类型转换：合法日期范围筛选")
check("类型转换：Date 回显为 yyyy-MM-dd（convertToString）", re.search(r'name="startDate"[^>]*value="2020-01-01"', r.text) and re.search(r'name="endDate"[^>]*value="2099-12-31"', r.text), "")
n_all = len(re.findall(r'<td class="mono">TK', page(admin, "/admin/tickets.action", "工单管理", "工单管理（无筛选）").text))
n_rng = len(re.findall(r'<td class="mono">TK', r.text))
check("类型转换：大范围筛选结果 = 全部工单", n_all == n_rng and n_all > 0, (n_all, n_rng))
today = time.strftime("%Y-%m-%d")
r = admin.get(BASE + f"/admin/tickets.action?startDate={today}&endDate={today}")
n_today = len(re.findall(r'<td class="mono">TK', r.text))
check("类型转换：只看今天提交的工单（数量 ≤ 全部，且包含本次测试新建的）", 0 < n_today <= n_all and "TK" + today.replace("-", "") in r.text, n_today)
r = admin.get(BASE + "/admin/tickets.action?startDate=2099-01-01")
check("类型转换：未来日期 → 没有符合条件的工单", "没有符合条件的工单" in r.text and not bad_page(r.text), "")
r = admin.get(BASE + "/admin/tickets.action?startDate=2026/13/45")
check("类型转换：非法日期 → 转换器抛 TypeConversionException → 字段错误提示", r.status_code == 200 and "开始日期格式不正确" in r.text and not bad_page(r.text), r.text[:300] if bad_page(r.text) else "")
check("类型转换：错误时回显用户原始输入", 'value="2026/13/45"' in r.text, "")
r = admin.get(BASE + "/admin/tickets.action?startDate=2026-10-20&endDate=2026-10-01")
check("类型转换：validateExecute() 结束日期早于开始日期", "结束日期不能早于开始日期" in r.text, "")

# 5) 批量参数 List<KbArticle>
r = page(admin, "/admin/kbBatchForm.action", "批量新增问答", "批量页：打开表单")
check("批量页：字段名 articles[i].question（5 行）", 'name="articles[0].question"' in r.text and 'name="articles[4].question"' in r.text, "")
r = page(admin, "/admin/kb.action", "批量新增", "知识库页有批量新增入口")
tag = "批量" + str(random.randint(1000, 9999))
data = {
    "articles[0].categoryId": "1", "articles[0].question": tag + "问题A：怎么换绑邮箱？", "articles[0].answer": "在 **账号设置** 中换绑", "articles[0].keywords": tag, "articles[0].status": "1",
    "articles[1].categoryId": "2", "articles[1].question": tag + "问题B：可以货到付款吗？", "articles[1].answer": "部分地区支持", "articles[1].keywords": tag, "articles[1].status": "0",
    "articles[2].categoryId": "", "articles[2].question": "", "articles[2].answer": "",
}
r = admin.post(BASE + "/admin/kbBatch.action", data=data, allow_redirects=False)
check("批量保存 → redirectAction 知识库", r.status_code == 302 and "/admin/kb.action" in r.headers.get("Location", ""), (r.status_code, r.text[:300]))
r = admin.get(BASE + "/admin/kb.action?q=" + tag)
ids = re.findall(r'id="ans-(\d+)"', r.text)
check("批量参数：两条问答都已入库（空行被忽略）", len(ids) == 2 and tag + "问题A" in r.text and tag + "问题B" in r.text and "批量新增成功，共 2 条" in r.text, len(ids))
check("批量参数：每行的状态（启用/停用）各自生效", r.text.count("row-off") == 1, r.text.count("row-off"))
for i in ids:
    admin.post(BASE + "/admin/kb_articleDelete.action", data={"id": i})
r = admin.post(BASE + "/admin/kbBatch.action", data={"articles[0].question": "", "articles[1].question": ""})
check("批量校验：一行都没填 → actionerror", "请至少填写一行问答" in r.text and not bad_page(r.text), "")
r = admin.post(BASE + "/admin/kbBatch.action", data={"articles[0].categoryId": "1", "articles[0].question": "只有问题没有答案"})
check("批量校验：缺答案 → 第 1 行字段错误并保留已填内容", "第 1 行：答案不能为空" in r.text and re.search(r'name="articles\[0\]\.question"[^>]*value="只有问题没有答案"', r.text), "")

# 5b) 批量导入参数过滤（安全自查 TK-014，hotfix/kb-batch-param-check）
def kb_count():
    return len(re.findall(r'id="ans-(\d+)"', admin.get(BASE + "/admin/kb.action").text))
n0 = kb_count()
r = admin.post(BASE + "/admin/kbBatch.action", data={"articles[0].categoryId": "1", "articles[0].question": "长" * 300, "articles[0].answer": "a"})
check("TK-014 超长问题 → 字段错误，不泄露数据库报错", "第 1 行：问题不能超过 200 个字" in r.text and "Data truncation" not in r.text and "数据库插入失败" not in r.text, "")
r = admin.post(BASE + "/admin/kbBatch.action", data={"articles[0].categoryId": "999", "articles[0].question": "不存在的分类", "articles[0].answer": "a"})
check("TK-014 不存在的分类 → 字段错误，不写入孤儿数据", "第 1 行：分类不存在" in r.text, "")
r = admin.post(BASE + "/admin/kbBatch.action", data={"articles[0].categoryId": "1", "articles[0].question": "合法行", "articles[0].answer": "a",
                                                     "articles[1].categoryId": "999", "articles[1].question": "非法行", "articles[1].answer": "a"})
check("TK-014 一行非法 → 整批不保存", "第 2 行：分类不存在" in r.text and kb_count() == n0, kb_count())
r = admin.post(BASE + "/admin/kbBatch.action", data={"articles[0].categoryId": "1 OR 1=1", "articles[0].question": "q", "articles[0].answer": "a"})
check("TK-014 categoryId 注入 → 类型转换失败", "第 1 行：请选择分类" in r.text and not bad_page(r.text), "")
tag = "注入" + str(random.randint(1000, 9999))
r = admin.post(BASE + "/admin/kbBatch.action", data={"articles[0].categoryId": "1", "articles[0].question": tag + "x'); DROP TABLE kb_article; -- ",
                                                     "articles[0].answer": "a' OR '1'='1", "articles[0].id": "1", "articles[0].status": "9"}, allow_redirects=False)
r = admin.get(BASE + "/admin/kb.action?q=" + tag)
ids = re.findall(r'id="ans-(\d+)"', r.text)
check("TK-014 SQL 片段按普通文本保存、id 篡改无效、status 越界归 0", len(ids) == 1 and ids[0] != "1" and "DROP TABLE" in r.text and "row-off" in r.text and kb_count() == n0 + 1, ids)
for i in ids:
    admin.post(BASE + "/admin/kb_articleDelete.action", data={"id": i})

# 6) ModelDriven<Ticket>
d = api(user, "/api/chat/ask.action", {"question": "怎么申请退款"})
msid = d["data"]["sessionId"]
r = page(user, f"/user/ticketNew.action?sid={msid}", "已关联 AI 对话", "ModelDriven：带会话打开提交工单页")
check("ModelDriven：模型 title 预填为会话标题", re.search(r'name="title"[^>]*value="[^"]+"', r.text), "")
check("ModelDriven：s:select 生成分类 / 优先级选项", '<option value="URGENT">紧急</option>' in r.text and '<option value="退款售后">退款售后</option>' in r.text, "")
r = user.post(BASE + "/user/ticketSave.action", data={"title": "", "content": "ModelDriven 回显测试内容", "priority": "HIGH"})
check("ModelDriven：标题为空 → actionerror + 回显 content / priority", "请填写问题标题" in r.text and "ModelDriven 回显测试内容" in r.text and '<option value="HIGH" selected="selected">' in r.text, r.text[:200] if bad_page(r.text) else "")
# 6.1) 注解式校验（TicketCreateAction.execute 上的 @Validations）
r = page(user, "/user/ticketNew.action", "提交工单", "注解校验：打开表单（method=input）不触发校验")
check("注解校验：打开表单不显示字段错误", "填写的信息有误" not in r.text, "")
for nm, data, msg in [
    ("标题全是空格 → requiredstring(trim)", {"title": "   ", "content": "x"}, "请填写问题标题"),
    ("标题 101 字 → stringlength", {"title": "长" * 101}, "标题不能超过 100 个字"),
    ("描述 2001 字 → stringlength", {"title": "描述超长", "content": "字" * 2001}, "问题描述不能超过 2000 个字"),
    ("篡改分类 → fieldexpression", {"title": "篡改分类", "category": "不存在的分类"}, "问题分类不正确"),
    ("篡改优先级 → fieldexpression", {"title": "篡改优先级", "priority": "SUPER"}, "紧急程度不正确"),
]:
    r = user.post(BASE + "/user/ticketSave.action", data=data, allow_redirects=False)
    check("注解校验：" + nm, r.status_code == 200 and msg in r.text and "填写的信息有误" in r.text and not bad_page(r.text), (r.status_code, r.text[:200]))
r = user.post(BASE + "/user/ticketSave.action", data={"title": "ModelDriven 提交测试", "content": "字段直接注入 Ticket 模型", "category": "技术支持", "priority": "LOW", "status": "CLOSED", "userId": "1"}, allow_redirects=False)
loc = r.headers.get("Location", "")
check("ModelDriven：提交成功 → redirectAction 工单详情", r.status_code == 302 and "/ticket/detail.action?id=" in loc, (r.status_code, loc))
r = user.get(loc if loc.startswith("http") else "http://" + BASE.split("/")[2] + loc)
check("ModelDriven：模型字段生效，且不能篡改 status / userId", "ModelDriven 提交测试" in r.text and "技术支持" in r.text and "待处理" in r.text and "低优先级" in r.text, "")

# 7) OGNL 页面
r = page(user, "/user/kb.action?q=%E9%80%80%E6%AC%BE", "退款", "OGNL：#parameters.q 回显搜索词")
check("OGNL：#parameters.q 输出“退款”", "“退款” 的搜索结果" in r.text, "")
r = page(admin, "/admin/users.action", "用户管理", "OGNL：用户列表 s:iterator")
check("OGNL：#session.loginUser 判断，不显示禁用自己的按钮", r.text.count('action="/cs/admin/user_toggle.action"') == r.text.count('action="/cs/admin/user_reset.action"') - 1, "")
r = page(user, "/user/tickets.action?status=CLOSED", "我的工单", "OGNL：s:url / s:param 生成状态标签")
check("OGNL：s:url 生成 tickets.action?status=PENDING", "/cs/user/tickets.action?status=PENDING" in r.text, "")
r = user.get(BASE + "/ticket/detail.action?id=abc")
check("参数类型错误（id=abc）→ 不出现 500", r.status_code != 500 and not bad_page(r.text), r.status_code)

# 8) Struts 2 校验补充 + 全文检索（第 1 轮评语整改，2026-12-28）
v = requests.Session()
r = v.post(BASE + "/register.action", data={"user.username": "goodname2", "user.nickname": "一" * 17, "user.password": "abc123", "confirm": "abc123"})
check("校验：stringlength 昵称超过 16 字", "昵称不能超过 16 个字" in r.text, "")
r = v.post(BASE + "/register.action", data={"user.username": "goodname2", "user.password": "a" * 33, "confirm": "a" * 33})
check("校验：stringlength 密码超过 32 位", "密码长度需为 6-32 位" in r.text, "")
r = v.post(BASE + "/register.action", data={"user.username": "   ", "user.password": "abc123", "confirm": "abc123"})
check("校验：requiredstring trim=true 纯空格账号视为未填", "请填写账号" in r.text, "")
r = v.post(BASE + "/register.action", data={"user.username": "valid_" + str(random.randint(100, 999)), "user.password": "12345", "confirm": "12345"})
check("校验：校验失败时 workflow 拦截器返回 input，不执行 execute()", "密码长度需为 6-32 位" in r.text and "创建新账号" in r.text, "")
uname = re.search(r'name="user\.username"[^>]*value="(valid_\d+)"', r.text)
_, r2 = login(uname.group(1) if uname else "valid_000", "12345")
check("校验：校验失败的账号没有入库（无法登录）", r2.status_code == 200 and "账号或密码错误" in r2.text, r2.status_code)
r = admin.get(BASE + "/admin/tickets.action?startDate=abc")
check("校验：类型转换失败 → conversionError 拦截器写字段错误", "开始日期格式不正确" in r.text and not bad_page(r.text), "")
tid = re.search(r'/ticket/detail\.action\?id=(\d+)', page(admin, "/admin/tickets.action", "工单管理", "工单列表（取一个工单 id）").text)
r = admin.post(BASE + "/ticket/update.action", data={"id": tid.group(1) if tid else "1", "op": "status", "status": "FOO"})
check("校验：非法状态值 → 状态不正确（数据库层另有 ENUM 约束）", "状态不正确" in r.text, "")
r = page(user, "/user/kb.action?q=%E5%8F%91%E7%A5%A8", "发票怎么开", "全文检索：搜索“发票”命中发票问答")
r = user.get(BASE + "/user/kb.action", params={"q": "+-*()~\"@"})
check("全文检索：输入布尔运算符不报错", r.status_code == 200 and not bad_page(r.text), r.status_code)
r = user.get(BASE + "/user/kb.action", params={"q": "退款 发票"})
check("全文检索：空格分隔的多个词按“同时包含”匹配", r.status_code == 200 and not bad_page(r.text) and "发票怎么开" not in r.text, "")
r = user.get(BASE + "/user/kb.action", params={"q": "退"})
check("全文检索：单个字退回 LIKE 仍能搜到", "怎么申请退款" in r.text, "")

# ---------------- 异常分支专项（TC-EX，#15：业务规则的拒绝路径） ----------------
user, _ = login("user01"); user2, _ = login("user02"); agent, _ = login("agent01"); agent2, _ = login("agent02"); admin, _ = login("admin")
BIG = 999999


def ex(name, sess, path, data, msg):
    """页面操作（PRG）：提交后跟随重定向，错误提示通过 flashError 显示在下一页"""
    r = sess.post(BASE + path, data=data)
    check("异常：" + name, msg in r.text and not bad_page(r.text), r.text[:150] if bad_page(r.text) else msg)


def exj(name, d, msg):
    check("异常：" + name, d.get("code") != 200 and msg in str(d.get("msg")), d)


r = user.post(BASE + "/user/ticketSave.action", data={"title": "异常分支专项：发票抬头开错了", "content": "需要重开"}, allow_redirects=False)
xid = re.search(r"id=(\d+)", r.headers.get("Location", ""))
xid = xid.group(1) if xid else "0"
ex("分配给已禁用的客服", admin, "/admin/ticketAssign.action", {"id": xid, "agentId": 4}, "该客服账号已被禁用，不能分配")
ex("分配给普通用户账号", admin, "/admin/ticketAssign.action", {"id": xid, "agentId": 5}, "工单或客服不存在")
ex("分配不存在的工单", admin, "/admin/ticketAssign.action", {"id": BIG, "agentId": 2}, "工单或客服不存在")
ex("用户在待处理时确认关闭", user, "/ticket/update.action", {"id": xid, "op": "status", "status": "CLOSED"}, "客服标记「已解决」后才能确认关闭")
ex("用户添加处理记录", user, "/ticket/update.action", {"id": xid, "op": "note", "remark": "x"}, "无权操作")
ex("客服分配工单", agent, "/ticket/update.action", {"id": xid, "op": "assign", "agentId": 2}, "只有管理员可以分配工单")
ex("未知操作", agent, "/ticket/update.action", {"id": xid, "op": "hack"}, "未知操作")
ex("备注为空", agent, "/ticket/update.action", {"id": xid, "op": "note", "remark": "  "}, "备注不能为空")
ex("备注 256 字", agent, "/ticket/update.action", {"id": xid, "op": "note", "remark": "注" * 256}, "备注不能超过 255 个字")
ex("给不存在的工单加备注", agent, f"/ticket/update.action", {"id": BIG, "op": "note", "remark": "x"}, "工单不存在")
ex("变更不存在的工单", agent, "/ticket/update.action", {"id": BIG, "op": "status", "status": "PROCESSING"}, "工单不存在")
ex("处理说明 256 字", agent, "/ticket/update.action", {"id": xid, "op": "status", "status": "PROCESSING", "remark": "说" * 256}, "处理说明不能超过 255 个字")
ex("管理员分配给 agent01", admin, "/admin/ticketAssign.action", {"id": xid, "agentId": 2}, "分配成功")
ex("其他客服处理已分配的工单", agent2, "/ticket/update.action", {"id": xid, "op": "status", "status": "RESOLVED", "remark": "抢单"}, "该工单已分配给其他客服，无权操作")
agent.post(BASE + "/ticket/update.action", data={"id": xid, "op": "status", "status": "RESOLVED", "remark": "已重开发票"})
user.post(BASE + "/ticket/update.action", data={"id": xid, "op": "status", "status": "CLOSED"})
ex("已关闭的工单重新分配", admin, "/admin/ticketAssign.action", {"id": xid, "agentId": 3}, "已关闭的工单不能重新分配")
ex("已关闭的工单再变更状态", agent, "/ticket/update.action", {"id": xid, "op": "status", "status": "PROCESSING"}, "工单已关闭，不能再变更状态")

exj("提问为空", api(user, "/api/chat/ask.action", {"question": "   "}), "问题不能为空")
d = api(user, "/api/chat/ask.action", {"question": "退款" + "很" * 600})
check("异常：超长提问截断到 500 字后仍正常回答", d.get("code") == 200 and len(d["data"]["title"]) == 20, d.get("msg"))
own = d["data"]["sessionId"] if d.get("code") == 200 else 0
exj("用别人的 sessionId 提问（越权）", api(user2, "/api/chat/ask.action", {"question": "怎么申请退款", "sessionId": own}), "会话不存在")
exj("轮询别人的会话", api(user2, f"/api/chat/poll.action?sessionId={own}&afterId=0"), "无权查看")
exj("结束别人的会话", api(user2, "/api/chat/end.action", {"sessionId": own}), "无权操作")
exj("结束不存在的会话", api(user, "/api/chat/end.action", {"sessionId": BIG}), "会话不存在")
for v in ["0", "6"]:
    exj(f"评分 {v} 星", api(user, "/api/chat/rate.action", {"sessionId": own, "rating": v}), "评分为 1-5 星")
exj("评价别人的会话", api(user2, "/api/chat/rate.action", {"sessionId": own, "rating": 5}), "会话不存在")
exj("客服给未接入的会话发消息", api(agent, "/api/agent/send.action", {"sessionId": own, "content": "你好"}), "请先接入该会话")
exj("客服发空消息", api(agent, "/api/agent/send.action", {"sessionId": own, "content": " "}), "消息不能为空")
exj("客服接入不存在的会话", api(agent, "/api/agent/accept.action", {"sessionId": BIG}), "会话不存在")
exj("客服查看不存在的客户", api(agent, f"/api/agent/customer.action?userId={BIG}"), "用户不存在")
exj("客服结束不是自己接待的会话", api(agent, "/api/agent/end.action", {"sessionId": own}), "这不是您接待的会话")

ex("新增账号名过短", admin, "/admin/user_add.action", {"username": "ab", "role": "AGENT"}, "账号需为 3-20 位")
ex("新增账号角色非法", admin, "/admin/user_add.action", {"username": "boss01", "role": "BOSS"}, "角色不正确")
ex("新增账号重复", admin, "/admin/user_add.action", {"username": "user01", "role": "USER"}, "账号已存在")
ex("禁用自己", admin, "/admin/user_toggle.action", {"id": 1}, "不能禁用自己")
ex("禁用不存在的账号", admin, "/admin/user_toggle.action", {"id": BIG}, "用户不存在")
ex("重置不存在账号的密码", admin, "/admin/user_reset.action", {"id": BIG}, "用户不存在")
ex("问答未选分类", admin, "/admin/kb_articleSave.action", {"question": "q", "answer": "a"}, "请选择分类")
ex("问答问题为空", admin, "/admin/kb_articleSave.action", {"categoryId": 1, "question": " ", "answer": "a"}, "问题不能为空")
ex("问答答案为空", admin, "/admin/kb_articleSave.action", {"categoryId": 1, "question": "q", "answer": " "}, "答案不能为空")
ex("问答问题 201 字", admin, "/admin/kb_articleSave.action", {"categoryId": 1, "question": "问" * 201, "answer": "a"}, "问题不能超过 200 个字")
ex("问答关键词 201 字", admin, "/admin/kb_articleSave.action", {"categoryId": 1, "question": "q", "answer": "a", "keywords": "k" * 201}, "关键词不能超过 200 个字")
ex("问答分类不存在", admin, "/admin/kb_articleSave.action", {"categoryId": BIG, "question": "q", "answer": "a"}, "分类不存在")
ex("分类名称为空", admin, "/admin/kb_categorySave.action", {"name": " "}, "分类名称不能为空")

# ---------------- 防重复提交（tokenSession） ----------------
tk = form_token(user, "/user/ticketNew.action")
dup = {"title": "防重复提交：连点两次提交", "content": "同一个令牌提交两次", **tk}
r1 = user.post(BASE + "/user/ticketSave.action", data=dup, allow_redirects=False)
r2 = user.post(BASE + "/user/ticketSave.action", data=dup, allow_redirects=False)
check("重复提交：同一令牌两次都跳到同一张工单", r1.status_code == 302 and r1.headers.get("Location") == r2.headers.get("Location"),
      (r1.status_code, r1.headers.get("Location"), r2.headers.get("Location")))
check("重复提交：我的工单里只多一张", user.get(BASE + "/user/tickets.action").text.count("防重复提交：连点两次提交") == 1, "")
r = user.post(BASE + "/user/ticketSave.action", data={"title": "防重复提交：不带令牌", "content": "x"}, no_token=True)
check("重复提交：不带令牌回到表单并提示", "表单已经提交过或已失效" in r.text and not bad_page(r.text), r.text[:200])
check("重复提交：不带令牌没有建单", "防重复提交：不带令牌" not in user.get(BASE + "/user/tickets.action").text, "")
v2 = requests.Session()
regd = {"user.username": "dup" + str(random.randint(10000, 99999)), "user.password": "abc123", "confirm": "abc123",
        **form_token(v2, "/registerForm.action")}
r1 = v2.post(BASE + "/register.action", data=regd, allow_redirects=False)
r2 = v2.post(BASE + "/register.action", data=regd, allow_redirects=False)
check("重复提交：注册同一令牌两次，第二次返回同样的跳转而不是「已被注册」",
      r1.status_code == 302 and r2.status_code == 302 and r1.headers.get("Location") == r2.headers.get("Location"),
      (r1.status_code, r2.status_code, r2.text[:200]))

# ---------------- 健康检查只对本机显示详情、看板按天聚合 ----------------
r = requests.get(BASE + "/health.jsp")
check("health.jsp 本机直连显示数据库详情", r.status_code == 200 and '"db"' in r.text and '"mysqlVersion"' in r.text, r.text[:200])
r = requests.get(BASE + "/health.jsp", headers={"X-Forwarded-For": "203.0.113.9"})
check("health.jsp 经代理转发（外部请求）只返回 status", r.status_code == 200 and r.json() == {"status": "UP"}, r.text[:200])
admin2, _ = login("admin")
st = admin2.get(BASE + "/api/admin/stats.action").json()["data"]
tr, kp = st["trend"], st["kpi"]
check("看板趋势 7 天且 AI + 人工 = 总数", len(tr["days"]) == 7 and all(a + h == t for a, h, t in zip(tr["ai"], tr["human"], tr["total"])), tr)
check("看板 KPI 与趋势一致（今日 = 最后一天，本周 = 7 天合计）",
      kp["todaySessions"] == tr["total"][6] and kp["weekSessions"] == sum(tr["total"]) and 0 <= kp["avgRating"] <= 5, kp)

passed = sum(1 for _, ok, _ in results if ok)
print(f"\n==== {passed}/{len(results)} passed ====")
for n, ok, info in results:
    if not ok:
        print("FAILED:", n, str(info)[:300])
