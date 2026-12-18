CREATE TABLE IF NOT EXISTS exercise_analysis_result (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id          BIGINT       NOT NULL COMMENT '用户ID',
    exercise         VARCHAR(30)  NOT NULL COMMENT '动作分析配置中的动作编码',
    total_reps       INT          NOT NULL DEFAULT 0 COMMENT '总次数',
    valid_reps       INT          NOT NULL DEFAULT 0 COMMENT '有效次数',
    score            INT          NOT NULL DEFAULT 0 COMMENT '规范评分',
    duration_seconds DOUBLE       NULL COMMENT '视频时长（秒）',
    frames_analyzed  INT          NOT NULL DEFAULT 0 COMMENT '实际分析帧数',
    result_json      JSON         NOT NULL COMMENT '完整结构化分析结果',
    advice           TEXT         NULL COMMENT 'DeepSeek 生成的训练建议',
    create_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user_create_time (user_id, create_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
