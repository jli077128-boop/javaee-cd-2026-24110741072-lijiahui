SET NAMES utf8mb4;
-- V3（2026-12-28，第 1 轮评语整改）：
--   1. ticket.status / ticket.priority 由 VARCHAR 改为 ENUM，数据库层面拒绝非法状态值
--   2. kb_article(question, answer) 增加 FULLTEXT 全文索引（ngram 分词，支持中文）
-- 适用：已执行过 V2 的 cs_db。需要 MySQL 5.7.6+ / 8.x（MariaDB 不支持 ngram 分词器）
USE cs_db;

-- 改类型前先检查有没有不在枚举里的脏数据，结果应为空
SELECT id, status, priority FROM ticket
 WHERE status NOT IN ('PENDING','PROCESSING','RESOLVED','CLOSED')
    OR priority NOT IN ('LOW','MEDIUM','HIGH','URGENT');

ALTER TABLE ticket
  MODIFY priority ENUM('LOW','MEDIUM','HIGH','URGENT')            NOT NULL DEFAULT 'MEDIUM' COMMENT '优先级：低 / 中 / 高 / 紧急',
  MODIFY status   ENUM('PENDING','PROCESSING','RESOLVED','CLOSED') NOT NULL DEFAULT 'PENDING' COMMENT '待处理 / 处理中 / 已解决 / 已关闭（流转规则见 TicketServiceImpl.FLOW）';

ALTER TABLE kb_article ADD FULLTEXT KEY ft_article_qa (question, answer) WITH PARSER ngram;
