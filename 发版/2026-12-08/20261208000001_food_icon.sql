-- ============================================================================
-- 食物独立图标：同类食物不再共用分类图标
-- 图标使用 emoji 存储，前端直接展示；缺失时仍可按分类兜底
-- ============================================================================
USE fitness_db;
SET NAMES utf8mb4;

ALTER TABLE food_item
    ADD COLUMN icon VARCHAR(16) NULL COMMENT '食物图标（emoji）' AFTER category;

UPDATE food_item SET icon = CASE name
    WHEN '米饭（蒸）' THEN '🍚'
    WHEN '馒头' THEN '🍞'
    WHEN '面条（煮）' THEN '🍜'
    WHEN '白粥' THEN '🥣'
    WHEN '燕麦片（干）' THEN '🌾'
    WHEN '全麦面包' THEN '🍞'
    WHEN '红薯（蒸）' THEN '🍠'
    WHEN '玉米（煮）' THEN '🌽'
    WHEN '土豆（蒸）' THEN '🥔'
    WHEN '鸡蛋' THEN '🥚'
    WHEN '鸡胸肉（生）' THEN '🍗'
    WHEN '鸡腿肉（去皮）' THEN '🍗'
    WHEN '牛肉（瘦）' THEN '🥩'
    WHEN '猪里脊' THEN '🥩'
    WHEN '三文鱼' THEN '🐟'
    WHEN '草鱼' THEN '🐟'
    WHEN '虾仁' THEN '🍤'
    WHEN '豆腐（北）' THEN '🫘'
    WHEN '豆浆（无糖）' THEN '🥛'
    WHEN '牛奶（全脂）' THEN '🥛'
    WHEN '酸奶（原味）' THEN '🥣'
    WHEN '西兰花' THEN '🥦'
    WHEN '菠菜' THEN '🥬'
    WHEN '番茄' THEN '🍅'
    WHEN '黄瓜' THEN '🥒'
    WHEN '胡萝卜' THEN '🥕'
    WHEN '白菜' THEN '🥬'
    WHEN '茄子' THEN '🍆'
    WHEN '蘑菇' THEN '🍄'
    WHEN '苹果' THEN '🍎'
    WHEN '香蕉' THEN '🍌'
    WHEN '橙子' THEN '🍊'
    WHEN '蓝莓' THEN '🫐'
    WHEN '葡萄' THEN '🍇'
    WHEN '牛油果' THEN '🥑'
    WHEN '花生' THEN '🥜'
    WHEN '核桃' THEN '🌰'
    WHEN '杏仁' THEN '🌰'
    WHEN '橄榄油' THEN '🫒'
    ELSE icon
END;
