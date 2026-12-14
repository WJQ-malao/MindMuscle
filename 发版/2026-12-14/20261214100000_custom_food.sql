USE fitness_db;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS custom_food (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id            BIGINT       NOT NULL COMMENT '所属用户ID',
    name               VARCHAR(150) NOT NULL COMMENT '食物名称',
    icon               VARCHAR(32)  NULL COMMENT '图标',
    calories_per_100g  DOUBLE       NOT NULL DEFAULT 0 COMMENT '每100g热量(kcal)',
    protein_per_100g   DOUBLE       NOT NULL DEFAULT 0 COMMENT '每100g蛋白质(g)',
    carbs_per_100g     DOUBLE       NOT NULL DEFAULT 0 COMMENT '每100g碳水(g)',
    fat_per_100g       DOUBLE       NOT NULL DEFAULT 0 COMMENT '每100g脂肪(g)',
    create_time        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_custom_food_user_name (user_id, name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='用户个人食物库';

ALTER TABLE diet_record MODIFY COLUMN food_id BIGINT NULL COMMENT '公共食物ID；一次性自定义食物可为空';
