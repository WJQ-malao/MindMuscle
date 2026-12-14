USE fitness_db;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS workout_day_title (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id     BIGINT       NOT NULL COMMENT '所属计划ID',
    day_of_week INT          NOT NULL COMMENT '1-7 对应周一到周日',
    title       VARCHAR(100) NOT NULL COMMENT '当天计划名称',
    UNIQUE KEY uk_day_title_plan_day (plan_id, day_of_week)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='计划每日名称';
