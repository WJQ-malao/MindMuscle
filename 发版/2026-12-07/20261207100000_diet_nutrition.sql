-- ============================================================================
-- 饮食营养模块：用户身体档案扩展、食物库、饮食记录、每日营养目标
-- 营养值统一按每 100g 可食部记录，饮食记录保存快照，避免食物库变更影响历史数据
-- ============================================================================
USE fitness_db;
SET NAMES utf8mb4;

ALTER TABLE sys_user
    ADD COLUMN gender VARCHAR(10) NULL COMMENT 'MALE/FEMALE' AFTER height_cm,
    ADD COLUMN birth_date DATE NULL COMMENT '出生日期，用于估算基础代谢' AFTER gender,
    ADD COLUMN activity_level VARCHAR(20) NULL COMMENT 'SEDENTARY/LIGHT/MODERATE/HIGH/VERY_HIGH' AFTER birth_date;

CREATE TABLE IF NOT EXISTS food_item (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    name               VARCHAR(150) NOT NULL COMMENT '食物名称',
    category           VARCHAR(50)  NOT NULL COMMENT '食物分类',
    calories_per_100g  DOUBLE       NOT NULL COMMENT '每100g热量(kcal)',
    protein_per_100g   DOUBLE       NOT NULL DEFAULT 0 COMMENT '每100g蛋白质(g)',
    carbs_per_100g     DOUBLE       NOT NULL DEFAULT 0 COMMENT '每100g碳水(g)',
    fat_per_100g       DOUBLE       NOT NULL DEFAULT 0 COMMENT '每100g脂肪(g)',
    data_source        VARCHAR(255) NULL COMMENT '数据来源',
    enabled            TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用/0停用',
    create_time        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_food_name (name),
    KEY idx_food_category (category)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS diet_record (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id      BIGINT       NOT NULL COMMENT '用户ID',
    record_date  DATE         NOT NULL COMMENT '记录日期',
    meal_type    VARCHAR(20)  NOT NULL COMMENT 'BREAKFAST/LUNCH/DINNER/SNACK',
    food_id      BIGINT       NOT NULL COMMENT '食物ID',
    food_name    VARCHAR(150) NOT NULL COMMENT '食物名称快照',
    amount_grams DOUBLE       NOT NULL COMMENT '食用重量(g)',
    calories     DOUBLE       NOT NULL COMMENT '本次摄入热量(kcal)',
    protein_g    DOUBLE       NOT NULL DEFAULT 0 COMMENT '本次摄入蛋白质(g)',
    carbs_g      DOUBLE       NOT NULL DEFAULT 0 COMMENT '本次摄入碳水(g)',
    fat_g        DOUBLE       NOT NULL DEFAULT 0 COMMENT '本次摄入脂肪(g)',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_diet_user_date (user_id, record_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS nutrition_goal (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT      NOT NULL COMMENT '用户ID',
    goal_type       VARCHAR(20) NOT NULL COMMENT 'LOSE_FAT/MAINTAIN/MUSCLE_GAIN',
    calorie_target  DOUBLE      NOT NULL COMMENT '每日热量目标(kcal)',
    protein_target  DOUBLE      NOT NULL COMMENT '每日蛋白质目标(g)',
    carbs_target    DOUBLE      NOT NULL COMMENT '每日碳水目标(g)',
    fat_target      DOUBLE      NOT NULL COMMENT '每日脂肪目标(g)',
    create_time     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_goal_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 基础食物数据：常见食物每100g营养值，供搜索与自动计算使用。
-- 数值为公开食物成分资料整理的估算值，不同品牌和烹调方式会有差异。
INSERT INTO food_item
    (name, category, calories_per_100g, protein_per_100g, carbs_per_100g, fat_per_100g, data_source)
VALUES
    ('米饭（蒸）', '主食', 116, 2.6, 25.9, 0.3, '中国食物成分表'),
    ('馒头', '主食', 223, 7.0, 47.0, 1.1, '中国食物成分表'),
    ('面条（煮）', '主食', 110, 4.8, 24.3, 0.4, '中国食物成分表'),
    ('白粥', '主食', 46, 1.1, 9.9, 0.3, '中国食物成分表'),
    ('燕麦片（干）', '主食', 338, 10.1, 77.4, 0.2, '中国食物成分表'),
    ('全麦面包', '主食', 246, 9.0, 46.0, 3.4, '公开营养数据整理'),
    ('红薯（蒸）', '主食', 106, 1.4, 25.2, 0.2, '中国食物成分表'),
    ('玉米（煮）', '主食', 112, 4.0, 22.8, 1.2, '中国食物成分表'),
    ('土豆（蒸）', '主食', 81, 2.6, 17.8, 0.2, '中国食物成分表'),
    ('鸡蛋', '蛋白质', 144, 13.3, 2.8, 8.8, '中国食物成分表'),
    ('鸡胸肉（生）', '蛋白质', 133, 19.4, 2.5, 5.0, '中国食物成分表'),
    ('鸡腿肉（去皮）', '蛋白质', 146, 20.0, 0.0, 7.2, '公开营养数据整理'),
    ('牛肉（瘦）', '蛋白质', 106, 20.2, 1.2, 2.3, '中国食物成分表'),
    ('猪里脊', '蛋白质', 155, 20.2, 0.7, 7.9, '中国食物成分表'),
    ('三文鱼', '蛋白质', 139, 17.2, 0.0, 7.8, '中国食物成分表'),
    ('草鱼', '蛋白质', 113, 16.6, 0.0, 5.2, '中国食物成分表'),
    ('虾仁', '蛋白质', 93, 18.6, 2.8, 0.8, '中国食物成分表'),
    ('豆腐（北）', '蛋白质', 98, 12.2, 1.5, 4.8, '中国食物成分表'),
    ('豆浆（无糖）', '蛋白质', 31, 3.0, 1.2, 1.6, '中国食物成分表'),
    ('牛奶（全脂）', '蛋白质', 54, 3.0, 3.4, 3.2, '中国食物成分表'),
    ('酸奶（原味）', '蛋白质', 72, 2.5, 9.3, 2.7, '中国食物成分表'),
    ('西兰花', '蔬菜', 36, 4.1, 4.3, 0.6, '中国食物成分表'),
    ('菠菜', '蔬菜', 28, 2.6, 4.5, 0.3, '中国食物成分表'),
    ('番茄', '蔬菜', 20, 0.9, 4.0, 0.2, '中国食物成分表'),
    ('黄瓜', '蔬菜', 16, 0.8, 2.9, 0.2, '中国食物成分表'),
    ('胡萝卜', '蔬菜', 39, 1.0, 8.8, 0.2, '中国食物成分表'),
    ('白菜', '蔬菜', 17, 1.5, 3.2, 0.1, '中国食物成分表'),
    ('茄子', '蔬菜', 23, 1.1, 4.9, 0.2, '中国食物成分表'),
    ('蘑菇', '蔬菜', 24, 2.7, 4.1, 0.1, '中国食物成分表'),
    ('苹果', '水果', 53, 0.4, 13.7, 0.2, '中国食物成分表'),
    ('香蕉', '水果', 93, 1.4, 22.0, 0.2, '中国食物成分表'),
    ('橙子', '水果', 48, 0.8, 11.1, 0.2, '中国食物成分表'),
    ('蓝莓', '水果', 57, 0.7, 14.5, 0.3, '公开营养数据整理'),
    ('葡萄', '水果', 43, 0.5, 10.3, 0.2, '中国食物成分表'),
    ('牛油果', '水果', 171, 2.0, 7.4, 15.3, '公开营养数据整理'),
    ('花生', '坚果', 574, 24.8, 21.7, 44.3, '中国食物成分表'),
    ('核桃', '坚果', 646, 14.9, 19.1, 58.8, '中国食物成分表'),
    ('杏仁', '坚果', 579, 21.2, 21.6, 49.9, '公开营养数据整理'),
    ('橄榄油', '油脂', 899, 0.0, 0.0, 99.9, '中国食物成分表');
