# 数据库变更日志（schema migration）

`db/init.sql` 始终是**最新完整版本**，新建数据库只需要运行它。
已经在用的旧库按版本号顺序执行 `V*.sql` 升级，不用删库重建。每次改表结构都要：

1. 修改 `db/init.sql`（保持最新）；
2. 在本目录新增 `V{下一个编号}__{英文说明}.sql`，只写本次变更的 `ALTER` 语句；
3. 在下表追加一行，并同步 `docs/设计/数据库设计说明书.md`；
4. 提交信息使用 `feat(db):` 或 `fix(db):` 前缀。

| 版本 | 日期 | 文件 | 变更内容 | 关联提交 / 原因 |
| --- | --- | --- | --- | --- |
| V1 | 2026-10-22 | `db/init.sql`（初版） | 建库 `cs_db`，7 张表：sys_user、kb_category、kb_article、chat_session、chat_message、ticket、ticket_record，演示数据 | 初始版本 |
| V2 | 2026-12-28 | `V2__add_secondary_indexes.sql` | 按 DAO 查询条件新增 11 个二级索引 | 提交 0950a1b，性能需求 |
| V3 | 2026-12-28 | `V3__ticket_enum_and_kb_fulltext.sql` | `ticket.status`、`ticket.priority` 改为 ENUM；`kb_article(question, answer)` 新增 FULLTEXT（ngram）索引 | 第 1 轮评语「数据库设计」1、2 条 |

## 怎么确认当前库是哪个版本

```sql
-- 有 ft_article_qa 说明已是 V3
SHOW INDEX FROM cs_db.kb_article WHERE Key_name = 'ft_article_qa';
-- 有 idx_ticket_status 说明至少是 V2
SHOW INDEX FROM cs_db.ticket WHERE Key_name = 'idx_ticket_status';
```

## 升级验证记录

| 日期 | 环境 | 过程 | 结果 |
| --- | --- | --- | --- |
| 2026-12-28 | MySQL 8.0.40 | 用 V1 版 `init.sql`（提交 ea4ee05）建库 → 依次执行 V2、V3 → 与最新 `init.sql` 建出的库逐表比对 `SHOW CREATE TABLE` | 7 张表结构完全一致 |
