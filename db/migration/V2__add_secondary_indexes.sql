SET NAMES utf8mb4;
-- V2（2026-12-28，提交 0950a1b）：按 DAO 实际查询条件补充 11 个二级索引
-- 适用：已经用 V1 版 init.sql 建好的 cs_db（新建库直接运行 db/init.sql 即可，不需要执行本文件）
USE cs_db;

ALTER TABLE sys_user      ADD KEY idx_user_role (role, online);
ALTER TABLE kb_article    ADD KEY idx_article_category (category_id, status),
                          ADD KEY idx_article_hit (status, hit_count);
ALTER TABLE chat_session  ADD KEY idx_session_user (user_id, start_time),
                          ADD KEY idx_session_status (status, mode),
                          ADD KEY idx_session_start (start_time);
ALTER TABLE chat_message  ADD KEY idx_msg_session (session_id, id);
ALTER TABLE ticket        ADD KEY idx_ticket_user (user_id, create_time),
                          ADD KEY idx_ticket_assignee (assignee_id, status),
                          ADD KEY idx_ticket_status (status);
ALTER TABLE ticket_record ADD KEY idx_record_ticket (ticket_id, create_time);
