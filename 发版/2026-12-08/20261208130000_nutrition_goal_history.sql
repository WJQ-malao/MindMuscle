-- ============================================================================
-- 营养目标历史版本：目标从生效日期开始使用，修改不再覆盖历史目标
-- ============================================================================
USE fitness_db;
SET NAMES utf8mb4;

ALTER TABLE nutrition_goal
    ADD COLUMN effective_date DATE NULL COMMENT '目标生效日期' AFTER goal_type;

UPDATE nutrition_goal
SET effective_date = DATE(COALESCE(create_time, NOW()));

ALTER TABLE nutrition_goal
    MODIFY COLUMN effective_date DATE NOT NULL COMMENT '目标生效日期';

ALTER TABLE nutrition_goal
    DROP INDEX uk_goal_user,
    ADD UNIQUE KEY uk_goal_user_date (user_id, effective_date);
