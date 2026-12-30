"""question 字段 LIKE 与 FULLTEXT(ngram) 查询对比 —— 生成测试数据（第 2 轮评语，测试报告 5.1）。
用法：python3 fulltext_bench.py > perf.sql && mysql -uroot -p < perf.sql
生成独立库 cs_perf（不影响 cs_db），表结构复制 cs_db.kb_article（含 ft_article_qa ngram 全文索引），
10 万行，随机种子固定（20261230），约 1% 的问题、1% 的答案含「退款」，「转账」一词不出现。
计时：mysqlslap --create-schema=cs_perf --iterations=30 --concurrency=1 --query="<SQL>"（见测试报告 5.1 的 SQL）。"""
import random
random.seed(20261230)
words = ("订单 发货 物流 快递 地址 修改 发票 开具 密码 账号 登录 注册 支付 微信 支付宝 银行卡 会员 积分 优惠券 活动 商品 质量 "
         "尺码 颜色 客服 投诉 商家 评价 售后 换货 包装 破损 延迟 签收 取消 预约 门店 配送 时间 价格 保价 补差 手机号 绑定 实名 "
         "认证 闪退 更新 版本 消息 通知 推送").split()
N = 100000
print("DROP DATABASE IF EXISTS cs_perf; CREATE DATABASE cs_perf DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_general_ci; USE cs_perf;")
print("CREATE TABLE kb_article LIKE cs_db.kb_article;\nSET autocommit=0;")
batch = []
for i in range(N):
    q = random.sample(words, 3)
    if random.random() < 0.01:
        q.insert(random.randint(0, 3), "退款")
    a = "".join(random.choice(words) for _ in range(30)) + "。"
    if random.random() < 0.01:
        a = "退款" + a
    batch.append(f"(1,'{''.join(q)}怎么办？','{a}','',0,1)")
    if len(batch) == 2000:
        print("INSERT INTO kb_article(category_id,question,answer,keywords,hit_count,status) VALUES " + ",".join(batch) + ";")
        batch = []
print("COMMIT;\nANALYZE TABLE kb_article;")
