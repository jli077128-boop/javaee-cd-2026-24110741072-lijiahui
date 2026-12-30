"""
全文索引对写入性能的影响（第 3 轮评语「数据库设计」，测试报告 5.1.1）：带 / 不带 ft_article_qa(ngram) 的批量插入耗时对比。

两张结构相同的表放在独立库 cs_perf（不影响 cs_db）：kb_with 复制 cs_db.kb_article（含 V3 迁移加的 FULLTEXT ngram 索引），
kb_without 同样复制后删掉 ft_article_qa。插入完全相同的数据（随机种子 20261230），两种写法：
  A. 大批量：20000 行，每条 INSERT 500 行，整体一个事务（相当于初始化导入）；
  B. 小批量：每次 5 行一个事务、共 400 次（2000 行），模拟管理员「批量新增问答」页面一次提交 5 行。
每种写法两张表交替各跑 3 轮，每轮前 TRUNCATE；计时用 Python time.perf_counter 包住 mysql 命令行整次执行。
用法：MYSQL_CMD="mysql -uroot -p..." python3 index_write_bench.py   （需先执行过 db/init.sql）
"""
import os, random, shlex, statistics, subprocess, time

MYSQL = shlex.split(os.environ.get("MYSQL_CMD", "mysql -uroot")) + ["--default-character-set=utf8mb4", "-N", "-B"]
random.seed(20261230)
words = ("订单 发货 物流 快递 地址 修改 发票 开具 密码 账号 登录 注册 支付 微信 支付宝 银行卡 会员 积分 优惠券 活动 商品 质量 "
         "尺码 颜色 客服 投诉 商家 评价 售后 换货 包装 破损 延迟 签收 取消 预约 门店 配送 时间 价格 保价 补差 手机号 绑定 实名 "
         "认证 闪退 更新 版本 消息 通知 推送").split()


def row():
    q = "".join(random.sample(words, 3)) + "怎么办？"
    a = "".join(random.choice(words) for _ in range(30)) + "。"
    return f"(1,'{q}','{a}','',0,1)"


BIG = [row() for _ in range(20000)]
SMALL = [row() for _ in range(2000)]


def run(sql):
    t = time.perf_counter()
    subprocess.run(MYSQL, input=sql, text=True, check=True, capture_output=True)
    return time.perf_counter() - t


def big_sql(table):
    parts = [f"USE cs_perf; TRUNCATE {table}; SET autocommit=0;"]
    for i in range(0, len(BIG), 500):
        parts.append(f"INSERT INTO {table}(category_id,question,answer,keywords,hit_count,status) VALUES " + ",".join(BIG[i:i + 500]) + ";")
    return "\n".join(parts) + "\nCOMMIT;"


def small_sql(table):
    parts = [f"USE cs_perf; TRUNCATE {table}; SET autocommit=1;"]
    for i in range(0, len(SMALL), 5):
        parts.append(f"START TRANSACTION; INSERT INTO {table}(category_id,question,answer,keywords,hit_count,status) VALUES " + ",".join(SMALL[i:i + 5]) + "; COMMIT;")
    return "\n".join(parts)


run("DROP DATABASE IF EXISTS cs_perf; CREATE DATABASE cs_perf DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_general_ci; USE cs_perf;"
    "CREATE TABLE kb_with LIKE cs_db.kb_article; CREATE TABLE kb_without LIKE cs_db.kb_article;"
    "ALTER TABLE kb_without DROP INDEX ft_article_qa;")
idx = subprocess.run(MYSQL, input="SELECT table_name, GROUP_CONCAT(DISTINCT index_name ORDER BY index_name) FROM information_schema.statistics "
                     "WHERE table_schema='cs_perf' GROUP BY table_name;", text=True, capture_output=True).stdout.strip()
print("索引：\n" + idx)

for name, gen in (("A 大批量 20000 行（500 行/条，1 个事务）", big_sql), ("B 小批量 2000 行（5 行/事务，400 次）", small_sql)):
    res = {"kb_without": [], "kb_with": []}
    for _ in range(3):
        for t in ("kb_without", "kb_with"):
            res[t].append(run(gen(t)))
    w, f = statistics.median(res["kb_without"]), statistics.median(res["kb_with"])
    print(f"\n{name}")
    for t in res:
        print(f"  {t:11s} " + " / ".join(f"{x:.2f}s" for x in res[t]) + f"  中位数 {statistics.median(res[t]):.2f}s")
    print(f"  带全文索引耗时为不带的 {f / w:.2f} 倍（+{(f - w) / w * 100:.0f} %）")

size = subprocess.run(MYSQL, input="USE cs_perf; ANALYZE TABLE kb_with, kb_without; "
                      "SELECT table_name, ROUND(data_length/1024/1024,2), ROUND(index_length/1024/1024,2) FROM information_schema.tables WHERE table_schema='cs_perf';",
                      text=True, capture_output=True).stdout.strip()
print("\n表名 / 数据 MB / 二级索引 MB（全文索引的辅助表不计入 index_length，见下行）\n" + size)
fts = subprocess.run(MYSQL, input="SELECT ROUND(SUM(file_size)/1024/1024,2) FROM information_schema.innodb_tablespaces WHERE name LIKE 'cs_perf/fts_%';",
                     text=True, capture_output=True).stdout.strip()
print("全文索引辅助表空间合计 MB：" + fts)
