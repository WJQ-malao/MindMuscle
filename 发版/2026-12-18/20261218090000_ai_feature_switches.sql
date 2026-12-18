-- AI 功能总开关：1=开启，0=关闭；不覆盖管理员已有设置
USE fitness_db;
SET NAMES utf8mb4;

INSERT INTO sys_config (config_key, config_value) VALUES
    ('ai_coach_enabled', '1'),
    ('ai_exercise_analysis_enabled', '1'),
    ('ai_food_recognition_enabled', '1')
ON DUPLICATE KEY UPDATE config_key = VALUES(config_key);
