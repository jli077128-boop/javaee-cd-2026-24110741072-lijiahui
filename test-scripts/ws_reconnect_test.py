"""
WebSocket 异常断开后的会话恢复（第 3 轮评语「架构设计说明书」，架构 1.2.2，TC-WS-06~08）：真实浏览器。

场景：user01 转人工、agent01 接入后，用 Playwright 的 route_web_socket 在中间「拔掉」用户的 WebSocket，
断线期间客服发一条消息（服务端此时没有用户的连接，推送不到），前端 2 秒后自动重连；重连后客服再发一条。
期望：断线期间的消息在重连后补齐，不丢、不重复，顺序正确；会话状态（人工、客服名）保持。
用法：python3 ws_reconnect_test.py [base]；需全新建库后运行。
"""
import os, re, sys, time
import requests
from playwright.sync_api import sync_playwright

BASE = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080/cs"
HOST = re.match(r"https?://[^/]+", BASE).group(0)
passed = failed = 0


def check(name, ok, info=""):
    global passed, failed
    passed, failed = passed + bool(ok), failed + (not ok)
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {info}"))


agent = requests.Session()
agent.headers["Origin"] = HOST
agent.post(BASE + "/login.action", data={"username": "agent01", "password": "123456"}, allow_redirects=False)


def agent_api(path, body):
    return agent.post(BASE + path, data=body).json()


routes = []
with sync_playwright() as pw:
    exe = os.environ.get("CHROMIUM", "/usr/bin/chromium")
    browser = pw.chromium.launch(args=["--no-sandbox"], executable_path=exe if os.path.exists(exe) else None)
    p = browser.new_context(locale="zh-CN").new_page()

    def on_ws(route):
        route.connect_to_server()
        routes.append(route)

    p.route_web_socket(re.compile(r".*/ws/chat$"), on_ws)
    p.goto(BASE + "/login.action")
    p.fill("#username", "user01"); p.fill("#password", "123456")
    p.click("#loginForm button[type=submit]"); p.wait_for_load_state("networkidle")
    p.goto(BASE + "/user/chat.action")
    p.fill("#input", "发票怎么开"); p.keyboard.press("Enter")
    p.wait_for_function("() => location.search.includes('sid=')", timeout=10000)
    sid = re.search(r"sid=(\d+)", p.url).group(1)
    p.wait_for_timeout(2500)
    p.click("#btnHuman"); p.wait_for_timeout(1500)
    check("准备：用户转人工、客服接入", agent_api("/api/agent/accept.action", {"sessionId": sid}).get("code") == 200)
    agent_api("/api/agent/send.action", {"sessionId": sid, "content": "消息一：您好，我来处理"})
    p.wait_for_function("() => document.querySelector('#chatBody').innerText.includes('消息一')", timeout=8000)
    check("断线前：客服消息经 WebSocket 实时到达", len(routes) >= 1)

    n = len(routes)
    routes[-1].close(code=1001, reason="test drop")
    agent_api("/api/agent/send.action", {"sessionId": sid, "content": "消息二：断线期间发的"})
    t0 = time.time()
    while len(routes) == n and time.time() - t0 < 15:
        p.wait_for_timeout(200)
    check("TC-WS-06 断开后自动重连（约 2 秒后第 1 次重试）", len(routes) > n, f"routes={len(routes)}")
    p.wait_for_timeout(1500)
    agent_api("/api/agent/send.action", {"sessionId": sid, "content": "消息三：重连之后发的"})
    p.wait_for_function("() => document.querySelector('#chatBody').innerText.includes('消息三')", timeout=8000)
    p.wait_for_timeout(1500)
    body = p.inner_text("#chatBody")
    check("TC-WS-07 断线期间的消息在重连后补齐", "消息二" in body, body[-300:])
    i1, i2, i3 = body.find("消息一"), body.find("消息二"), body.find("消息三")
    check("TC-WS-07 不重复、顺序正确", body.count("消息二") == 1 and body.count("消息三") == 1 and -1 < i1 < i2 < i3, (i1, i2, i3))
    check("TC-WS-08 会话状态保持（人工客服在线）", "人工客服" in p.inner_text("body"))
    browser.close()

print(f"\n通过 {passed} / {passed + failed}")
sys.exit(1 if failed else 0)
