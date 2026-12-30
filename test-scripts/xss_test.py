"""
知识库批量导入 XSS 实测（第 3 轮评语 ★2，安全自查表 TK-015）：真实浏览器（Playwright Chromium）。

做法：管理员在「批量新增问答」页面录入 5 条带脚本的问答，然后在 6 个会显示这些内容的地方逐一打开页面：
用户知识库搜索列表、问答详情、AI 对话（规则模式按知识库回答）、管理员知识库列表、管理员编辑弹窗、首页热门问答。
判定：页面没有弹窗（alert），window.__xss 未被赋值，页面里不存在注入出来的 <img src=x> / <svg> / <iframe> 元素，
并且原文以文本形式显示出来（说明是被转义显示，而不是被删掉）。
用法：python3 xss_test.py [base] ；需全新建库后运行。
"""
import os, sys
from playwright.sync_api import sync_playwright

BASE = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080/cs"
TAG = "XSS实测甲"
ROWS = [
    (f"{TAG}一<script>window.__xss=1;alert(1)</script>", "答案一<script>window.__xss=11</script>", "k1"),
    (f"{TAG}二<img src=x onerror=\"window.__xss=2\">", "答案二<img src=x onerror=window.__xss=12>", "<b onmouseover=window.__xss=22>k2</b>"),
    (f"{TAG}三\"><svg onload=window.__xss=3>", "答案三 **<img src=x onerror=window.__xss=13>** 与 `<svg onload=window.__xss=23>`", "k3"),
    (f"{TAG}四'><iframe src=javascript:window.parent.__xss=4>", "答案四 [点我](javascript:window.__xss=14)", "k4"),
    (f"{TAG}五</textarea><script>window.__xss=5</script>", "答案五</textarea><img src=x onerror=window.__xss=15>", "\"><svg onload=window.__xss=25>"),
]
passed = failed = 0
dialogs = []


def check(name, ok, info=""):
    global passed, failed
    passed, failed = passed + bool(ok), failed + (not ok)
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {info}"))


def login(browser, user):
    ctx = browser.new_context(locale="zh-CN")
    p = ctx.new_page()
    p.on("dialog", lambda d: (dialogs.append(f"{user}:{d.message}"), d.dismiss()))
    p.goto(BASE + "/login.action")
    p.fill("#username", user); p.fill("#password", "123456")
    p.click("#loginForm button[type=submit]"); p.wait_for_load_state("networkidle")
    return ctx, p


def safe(p, where, expect_text=None):
    p.wait_for_timeout(800)
    flag = p.evaluate("() => window.__xss === undefined ? null : String(window.__xss)")
    injected = p.evaluate("() => document.querySelectorAll('img[src=\"x\"], svg[onload], iframe[src^=\"javascript\"], b[onmouseover], a[href^=\"javascript\"]:not([href=\"javascript:void(0)\"])').length")
    shown = expect_text is None or expect_text in p.inner_text("body")
    check(f"TK-015 {where}：脚本未执行、未注入元素" + ("、原文按文本显示" if expect_text else ""),
          flag is None and injected == 0 and not dialogs and shown, f"__xss={flag} injected={injected} dialogs={dialogs} shown={shown}")


with sync_playwright() as pw:
    exe = os.environ.get("CHROMIUM", "/usr/bin/chromium")
    browser = pw.chromium.launch(args=["--no-sandbox"], executable_path=exe if os.path.exists(exe) else None)
    actx, ap = login(browser, "admin")
    ap.goto(BASE + "/admin/kbBatchForm.action")
    for i, (q, a, k) in enumerate(ROWS):
        ap.select_option(f"select[name='articles[{i}].categoryId']", index=1)
        ap.fill(f"input[name='articles[{i}].question']", q)
        ap.fill(f"textarea[name='articles[{i}].answer']", a)
        if ap.locator(f"input[name='articles[{i}].keywords']").count():
            ap.fill(f"input[name='articles[{i}].keywords']", k)
    ap.click("#batchForm button[type=submit]"); ap.wait_for_load_state("networkidle")
    check("批量导入 5 条含脚本的问答保存成功（按普通文本入库）", "/admin/kb.action" in ap.url, ap.url)

    ap.goto(BASE + "/admin/kb.action?q=" + TAG); safe(ap, "管理员知识库列表", f"{TAG}一<script>")
    btns = ap.locator("button[onclick='editArticle(this)']")
    for i in range(btns.count()):
        btns.nth(i).click(); ap.wait_for_timeout(200)
        ap.locator("#artDlg [data-close]").first.click()
    safe(ap, f"管理员编辑弹窗（逐条打开 {btns.count()} 条）")

    uctx, up = login(browser, "user01")
    up.goto(BASE + "/user/kb.action?q=" + TAG); safe(up, "用户知识库搜索列表", f"{TAG}二<img")
    links = [up.locator("a.kb-item").nth(i).get_attribute("href") for i in range(up.locator("a.kb-item").count())]
    check("搜索能找到全部 5 条", len(links) == 5, len(links))
    for h in links:
        up.goto(BASE.rsplit("/cs", 1)[0] + h if h.startswith("/cs") else h)
        safe(up, "问答详情 " + h.split("id=")[-1])
    up.goto(BASE + "/user/chat.action")
    up.fill("#input", ROWS[2][0]); up.keyboard.press("Enter")
    up.wait_for_function("() => document.querySelector('#chatBody').innerText.includes('答案三')", timeout=15000)
    up.wait_for_timeout(2500); safe(up, "AI 对话按知识库回答（含 Markdown 加粗与代码）", "<img src=x onerror=window.__xss=13>")
    up.goto(BASE + "/user/home.action"); safe(up, "用户首页")
    browser.close()

print(f"\n通过 {passed} / {passed + failed}")
sys.exit(1 if failed else 0)
