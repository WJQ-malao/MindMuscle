-- ============================================================================
-- 站内消息 MVP：消息主体 + 用户收件箱/已读状态
-- ============================================================================
USE fitness_db;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS notice (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    title           VARCHAR(200) NOT NULL COMMENT '消息标题',
    content         TEXT         NOT NULL COMMENT '消息内容',
    type            VARCHAR(30)  NOT NULL DEFAULT 'SYSTEM' COMMENT 'SYSTEM/ANNOUNCEMENT/TRAINING/DIET/REPORT',
    link            VARCHAR(255) NULL COMMENT '站内跳转地址',
    send_scope      VARCHAR(20)  NOT NULL COMMENT 'ALL/SPECIFIC',
    recipient_count INT          NOT NULL DEFAULT 0 COMMENT '接收人数',
    read_count      INT          NOT NULL DEFAULT 0 COMMENT '已读人数',
    sender_id       BIGINT       NOT NULL COMMENT '发送管理员ID',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_notice_sender (sender_id),
    INDEX idx_notice_time (create_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS user_notice (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT   NOT NULL COMMENT '接收用户ID',
    notice_id   BIGINT   NOT NULL COMMENT '消息ID',
    is_read     TINYINT  NOT NULL DEFAULT 0 COMMENT '0未读/1已读',
    read_time   DATETIME NULL COMMENT '阅读时间',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_notice (user_id, notice_id),
    INDEX idx_user_read (user_id, is_read),
    INDEX idx_notice (notice_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
