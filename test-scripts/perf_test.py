"""智服 AI —— 简易并发性能测试（只用 requests + 线程，不需要 JMeter）。
用法：python3 perf_test.py [base] [并发用户数] [每人请求轮数]
每个虚拟用户：轮流登录 ACCOUNTS 中的演示账号 → 循环「知识库搜索 + AI 提问 + 我的工单」。
输出每类请求的平均 / P95 / 最大响应时间、错误率与吞吐量，用于验证需求规格说明书第 6 章的性能指标。"""
import sys, time, threading, statistics, random
import requests

BASE = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080/cs"
USERS = int(sys.argv[2]) if len(sys.argv) > 2 else 50
ROUNDS = int(sys.argv[3]) if len(sys.argv) > 3 else 10
ACCOUNTS = ["user01", "user02", "user03", "user05", "user06"]  # user04 是初始化数据里的禁用账号
QUESTIONS = ["怎么退款", "发票怎么开", "忘记密码", "快递几天到", "积分怎么用"]
lock = threading.Lock()
cost = {}   # 请求名 -> [毫秒]
errors = {}


def rec(name, t0, ok):
    ms = (time.perf_counter() - t0) * 1000
    with lock:
        cost.setdefault(name, []).append(ms)
        if not ok:
            errors[name] = errors.get(name, 0) + 1


def worker(i):
    s = requests.Session()
    t0 = time.perf_counter()
    r = s.post(BASE + "/login.action", data={"username": ACCOUNTS[i % len(ACCOUNTS)], "password": "123456"}, allow_redirects=False)
    rec("登录", t0, r.status_code == 302)
    sid = ""
    for _ in range(ROUNDS):
        q = random.choice(QUESTIONS)
        t0 = time.perf_counter()
        r = s.get(BASE + "/user/kb.action", params={"q": q})
        rec("知识库搜索", t0, r.status_code == 200)
        t0 = time.perf_counter()
        r = s.post(BASE + "/api/chat/ask.action", data={"sessionId": sid, "question": q})
        ok = r.status_code == 200 and r.json().get("code") == 200
        if ok:
            sid = str(r.json()["data"].get("sessionId", ""))
        rec("AI 提问", t0, ok)
        t0 = time.perf_counter()
        r = s.get(BASE + "/user/tickets.action")
        rec("我的工单", t0, r.status_code == 200)


start = time.perf_counter()
ts = [threading.Thread(target=worker, args=(i,)) for i in range(USERS)]
for t in ts: t.start()
for t in ts: t.join()
wall = time.perf_counter() - start
total = sum(len(v) for v in cost.values())
print(f"并发用户 {USERS}，每人 {ROUNDS} 轮，共 {total} 个请求，用时 {wall:.1f}s，吞吐 {total / wall:.0f} 请求/秒")
print(f"{'请求':<8}{'次数':>6}{'平均ms':>9}{'P95ms':>9}{'最大ms':>9}{'错误':>6}")
for k, v in cost.items():
    v.sort()
    p95 = v[max(0, int(len(v) * 0.95) - 1)]
    print(f"{k:<8}{len(v):>6}{statistics.mean(v):>9.0f}{p95:>9.0f}{v[-1]:>9.0f}{errors.get(k, 0):>6}")
print("总错误率 %.2f%%" % (100.0 * sum(errors.values()) / total))
