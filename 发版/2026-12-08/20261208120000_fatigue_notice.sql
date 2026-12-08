-- ============================================================================
-- 训练疲劳自动提醒
-- 1. notice 增加事件唯一键，保证同一用户同一天只生成一条自动提醒
-- 2. 自动消息发送人允许为空（系统消息）
-- ============================================================================
USE fitness_db;
SET NAMES utf8mb4;

ALTER TABLE notice
    ADD COLUMN event_key VARCHAR(100) NULL COMMENT '自动消息唯一事件键',
    ADD UNIQUE KEY uk_notice_event (event_key);

ALTER TABLE notice
    MODIFY sender_id BIGINT NULL COMMENT '发送管理员ID，系统消息为空';
