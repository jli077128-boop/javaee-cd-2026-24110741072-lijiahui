"""
工单超时自动关闭集成测试（第 3 轮评语 ★1，TC-TK-AUTO-01~03）：真实 MySQL + Tomcat。

前提：
  1. 刚执行过 db/init.sql（全新建库）；
  2. Tomcat 启动前设置 CS_TICKET_AUTO_CLOSE_INTERVAL_SECONDS=3（把检查间隔缩短到 3 秒，超时小时数仍为默认 72）；
  3. 环境变量 MYSQL_CMD 给出能连上 cs_db 的命令行，默认 "mysql -ucs -pcs123 cs_db"。
用法：python3 autoclose_test.py http://localhost:8080/cs
做法：把演示工单 #2（已解决）的更新时间改到 80 小时前，#9（已解决）保持刚建库的时间，等定时任务跑一轮后核对。
"""
import os, shlex, subprocess, sys, time
import requests

BASE = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080/cs"
MYSQL = shlex.split(os.environ.get("MYSQL_CMD", "mysql -ucs -pcs123 cs_db")) + ["--default-character-set=utf8mb4", "-N", "-B", "-e"]
passed = failed = 0


def sql(q):
    return subprocess.run(MYSQL + [q], capture_output=True, text=True, check=True).stdout.strip()


def check(name, ok, info=""):
    global passed, failed
    passed, failed = passed + bool(ok), failed + (not ok)
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {info}"))


sql("UPDATE ticket SET update_time = NOW() - INTERVAL 80 HOUR WHERE id = 2")
check("准备：#2、#9 都是已解决", sql("SELECT GROUP_CONCAT(status ORDER BY id) FROM ticket WHERE id IN (2, 9)") == "RESOLVED,RESOLVED")

status = ""
for _ in range(20):
    status = sql("SELECT status FROM ticket WHERE id = 2")
    if status == "CLOSED":
        break
    time.sleep(1)
check("TC-TK-AUTO-01 已解决超过 72 小时 → 定时任务自动关闭", status == "CLOSED", status)
check("TC-TK-AUTO-02 已解决未超时（#9）保持已解决", sql("SELECT status FROM ticket WHERE id = 9") == "RESOLVED")
rec = sql("SELECT CONCAT_WS('|', IFNULL(operator_id, 'NULL'), operator_name, action, content) FROM ticket_record WHERE ticket_id = 2 ORDER BY id DESC LIMIT 1")
check("TC-TK-AUTO-01 写入系统处理记录", rec == "NULL|系统|CLOSE|已解决超过 72 小时用户未确认，系统自动关闭", rec)
check("只关一次：#2 只有 1 条关闭记录", sql("SELECT COUNT(*) FROM ticket_record WHERE ticket_id = 2 AND action = 'CLOSE'") == "1")

s = requests.Session()
s.post(BASE + "/login.action", data={"username": "user01", "password": "123456"}, allow_redirects=False)
html = s.get(BASE + "/ticket/detail.action?id=2").text
check("TC-TK-AUTO-03 用户在工单详情看到「已关闭」与系统记录", "已关闭" in html and "系统自动关闭" in html, html[:200])
print(f"\n通过 {passed} / {passed + failed}")
sys.exit(1 if failed else 0)
