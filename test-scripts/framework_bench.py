"""
Struts 2 与纯 Servlet 控制层开销对比（第 3 轮评语「未回应清单」2，测试报告 5.4）。

背景：Servlet 版只在本地备份、没有进仓库（AI_LOG #6），无法整套部署旧版本对比，所以只比「控制层」：
  Struts：GET /api/chat/sessions.action（拦截器栈 csrf + auth + defaultStack → ChatApiAction.sessions → json 结果）
  Servlet：GET /bench/sessions（src/test/.../BenchSessionsServlet，同样调 ChatService.mySessions，同样的 {code,msg,data}）
两者同一个 Tomcat、同一个连接池、同一个登录用户、同一份数据，Service / DAO / SQL 完全相同。
注意：Struts 过滤器映射 /*，/bench/sessions 也会先经过它（非 .action 直接放行），这部分开销两边都有。
做法：每个并发档位先各预热 200 次，再交替跑 3 轮，每轮每个接口 N 次请求；统计平均、P95、吞吐（req/s），取 3 轮中位数。
用法：python3 framework_bench.py http://localhost:8080/cs
"""
import statistics, sys, threading, time
import requests

BASE = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080/cs"
EP = {"Struts 2": "/api/chat/sessions.action", "Servlet": "/bench/sessions"}


def session():
    s = requests.Session()
    s.post(BASE + "/login.action", data={"username": "user01", "password": "123456"}, allow_redirects=False)
    return s


def bench(path, conc, total):
    per = total // conc
    lat, errs = [], [0]
    lock = threading.Lock()

    def worker():
        s = session()
        mine = []
        for _ in range(per):
            t = time.perf_counter()
            r = s.get(BASE + path)
            mine.append(time.perf_counter() - t)
            if r.status_code != 200 or '"code":200' not in r.text.replace(" ", ""):
                with lock:
                    errs[0] += 1
        with lock:
            lat.extend(mine)

    ths = [threading.Thread(target=worker) for _ in range(conc)]
    t0 = time.perf_counter()
    [t.start() for t in ths]
    [t.join() for t in ths]
    wall = time.perf_counter() - t0
    lat.sort()
    return {"avg": statistics.mean(lat) * 1000, "p95": lat[int(len(lat) * 0.95) - 1] * 1000, "rps": len(lat) / wall, "err": errs[0]}


s = session()
for name, p in EP.items():
    r = s.get(BASE + p)
    print(f"{name:8s} {p}: HTTP {r.status_code}, {len(r.content)} 字节, {r.text[:80]}")

for conc, total in ((1, 1000), (20, 4000)):
    for p in EP.values():
        bench(p, conc, 200)
    res = {n: [] for n in EP}
    for _ in range(3):
        for n, p in EP.items():
            res[n].append(bench(p, conc, total))
    print(f"\n并发 {conc}，每轮每接口 {total} 次，3 轮中位数：")
    med = {}
    for n in EP:
        med[n] = {k: statistics.median(x[k] for x in res[n]) for k in ("avg", "p95", "rps")}
        errs = sum(x["err"] for x in res[n])
        print(f"  {n:8s} 平均 {med[n]['avg']:.2f} ms  P95 {med[n]['p95']:.2f} ms  吞吐 {med[n]['rps']:.0f} req/s  错误 {errs}"
              + "   （各轮吞吐 " + " / ".join(f"{x['rps']:.0f}" for x in res[n]) + "）")
    a, b = med["Struts 2"], med["Servlet"]
    print(f"  Struts 2 比 Servlet：平均延迟 +{a['avg'] - b['avg']:.2f} ms（{(a['avg'] / b['avg'] - 1) * 100:+.0f} %），吞吐 {(a['rps'] / b['rps'] - 1) * 100:+.0f} %")
