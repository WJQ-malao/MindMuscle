-- 动作视频分析配置：算法代码位于 ai-service，数据库仅保存算法编码、参数和错误规则
USE fitness_db;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS exercise_analysis_config (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    exercise_id      BIGINT       NULL COMMENT '关联动作库ID，动作库外动作可为空',
    exercise_code    VARCHAR(50)  NOT NULL COMMENT '稳定的动作编码',
    exercise_name    VARCHAR(100) NOT NULL COMMENT '动作名称快照',
    algorithm        VARCHAR(50)  NOT NULL COMMENT 'Python 已注册的算法模板编码',
    params_json      JSON         NOT NULL COMMENT '算法参数',
    rules_json       JSON         NOT NULL COMMENT '错误规则数组',
    status           VARCHAR(20)  NOT NULL DEFAULT 'DISABLED' COMMENT 'ENABLED/DISABLED',
    source           VARCHAR(20)  NOT NULL DEFAULT 'MANUAL' COMMENT 'SYSTEM/DEEPSEEK/MANUAL',
    rule_version     INT          NOT NULL DEFAULT 1 COMMENT '配置版本',
    recommended_view VARCHAR(255) NULL COMMENT '推荐拍摄角度',
    create_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_exercise_code (exercise_code),
    UNIQUE KEY uk_exercise_id (exercise_id),
    INDEX idx_analysis_config_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 仅补充不存在的默认配置，不覆盖管理员后续修改
INSERT INTO exercise_analysis_config
    (exercise_id, exercise_code, exercise_name, algorithm, params_json, rules_json,
     status, source, rule_version, recommended_view)
SELECT seed.*
FROM (
    SELECT
        (SELECT id FROM exercise_lib WHERE name = '深蹲') AS exercise_id,
        'SQUAT' AS exercise_code,
        '深蹲' AS exercise_name,
        'JOINT_ANGLE_CYCLE' AS algorithm,
        '{"joint":"KNEE","direction":"DECREASE_INCREASE","enterThreshold":140,"exitThreshold":155,"minFrames":2}' AS params_json,
        '[{"metric":"minAngle","operator":">","threshold":120,"message":"下蹲深度不足","deduct":100}]' AS rules_json,
        'ENABLED' AS status,
        'SYSTEM' AS source,
        1 AS rule_version,
        '侧面全身，髋部、膝盖和脚踝保持可见' AS recommended_view
    UNION ALL
    SELECT
        (SELECT id FROM exercise_lib WHERE name = '俯卧撑'),
        'PUSH_UP',
        '俯卧撑',
        'JOINT_ANGLE_CYCLE',
        '{"joint":"ELBOW","direction":"DECREASE_INCREASE","enterThreshold":135,"exitThreshold":155,"minFrames":2}',
        '[{"metric":"minAngle","operator":">","threshold":105,"message":"俯卧撑下降幅度不足","deduct":100},{"metric":"bodyAngle","operator":"<","threshold":150,"message":"身体未成直线","deduct":100}]',
        'ENABLED',
        'SYSTEM',
        1,
        '侧面全身，肩、肘、腕、髋和脚踝保持可见'
    UNION ALL
    SELECT
        (SELECT id FROM exercise_lib WHERE name = '杠铃卧推'),
        'EXERCISE_1',
        '杠铃卧推',
        'JOINT_ANGLE_CYCLE',
        '{"joint":"ELBOW","direction":"DECREASE_INCREASE","enterThreshold":130,"exitThreshold":155,"minFrames":3}',
        '[{"metric":"minAngle","operator":">","threshold":110,"message":"下放深度不足，请在稳定控制下充分下放","deduct":20},{"metric":"maxAngle","operator":"<","threshold":160,"message":"推起末段肘关节伸展不足","deduct":15},{"metric":"angleRange","operator":"<","threshold":55,"message":"动作行程偏小，请检查下放与推起幅度","deduct":10},{"metric":"leftRightAngleDiff","operator":">","threshold":12,"message":"左右肘关节角度差异较大，请保持两侧同步","deduct":10}]',
        'ENABLED',
        'DEEPSEEK',
        1,
        '侧面或侧前方全身，肩、肘、腕和躯干保持可见'
    UNION ALL
    SELECT
        NULL,
        'JUMPING_JACK',
        '开合跳',
        'OPEN_CLOSE_CYCLE',
        '{"openThreshold":1.05,"closeThreshold":0.8,"wristAboveShoulderMargin":0.04,"minFrames":1}',
        '[{"metric":"maxValue","operator":"<","threshold":1.15,"message":"双脚展开幅度不足","deduct":100}]',
        'ENABLED',
        'SYSTEM',
        1,
        '正面全身，双手、肩膀、髋部和脚踝保持可见'
) AS seed
WHERE NOT EXISTS (
    SELECT 1 FROM exercise_analysis_config existing
    WHERE existing.exercise_code = seed.exercise_code
);


-- 动作库扩展配置：均为未启用，需真实视频验证后再启用；不包含波比跳、HIIT循环、游泳
INSERT INTO exercise_analysis_config
    (exercise_id, exercise_code, exercise_name, algorithm, params_json, rules_json,
     status, source, rule_version, recommended_view)
SELECT
    exercise.id,
    CONCAT('EXERCISE_', exercise.id),
    exercise.name,
    seed.algorithm,
    seed.params_json,
    seed.rules_json,
    'DISABLED',
    'SYSTEM',
    1,
    seed.recommended_view
FROM exercise_lib exercise
JOIN (
    SELECT '哑铃卧推' AS exercise_name, 'JOINT_ANGLE_CYCLE' AS algorithm,
           '{"joint":"ELBOW","direction":"DECREASE_INCREASE","enterThreshold":130,"exitThreshold":155,"minFrames":3}' AS params_json,
           '[{"metric":"minAngle","operator":">","threshold":110,"message":"下放深度不足","deduct":20},{"metric":"maxAngle","operator":"<","threshold":160,"message":"推起伸展不足","deduct":15}]' AS rules_json,
           '侧面或侧前方，肩、肘、腕和躯干保持可见' AS recommended_view
    UNION ALL SELECT '上斜哑铃卧推','JOINT_ANGLE_CYCLE',
           '{"joint":"ELBOW","direction":"DECREASE_INCREASE","enterThreshold":130,"exitThreshold":155,"minFrames":3}',
           '[{"metric":"minAngle","operator":">","threshold":110,"message":"下放深度不足","deduct":20},{"metric":"maxAngle","operator":"<","threshold":160,"message":"推起伸展不足","deduct":15}]',
           '侧面上斜凳完整入镜，肩、肘、腕保持可见'
    UNION ALL SELECT '哑铃飞鸟','JOINT_ANGLE_CYCLE',
           '{"joint":"SHOULDER","direction":"INCREASE_DECREASE","enterThreshold":45,"exitThreshold":20,"minFrames":2}',
           '[{"metric":"maxAngle","operator":"<","threshold":60,"message":"展开幅度不足","deduct":20},{"metric":"minAngle","operator":">","threshold":15,"message":"收回不充分","deduct":10}]',
           '正面或略侧方，肩、肘、腕保持可见'
    UNION ALL SELECT '双杠臂屈伸','JOINT_ANGLE_CYCLE',
           '{"joint":"ELBOW","direction":"DECREASE_INCREASE","enterThreshold":140,"exitThreshold":160,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":110,"message":"下降深度不足","deduct":20},{"metric":"maxAngle","operator":"<","threshold":165,"message":"推起伸展不足","deduct":15}]',
           '侧面全身，肩、肘、腕保持可见'
    UNION ALL SELECT '绳索夹胸','JOINT_ANGLE_CYCLE',
           '{"joint":"SHOULDER","direction":"INCREASE_DECREASE","enterThreshold":35,"exitThreshold":15,"minFrames":2}',
           '[{"metric":"maxAngle","operator":"<","threshold":50,"message":"展开幅度不足","deduct":20},{"metric":"minAngle","operator":">","threshold":10,"message":"收回不充分","deduct":10}]',
           '正面，肩、肘、腕和躯干保持可见'
    UNION ALL SELECT '引体向上','JOINT_ANGLE_CYCLE',
           '{"joint":"ELBOW","direction":"DECREASE_INCREASE","enterThreshold":145,"exitThreshold":160,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":110,"message":"上拉高度不足","deduct":20},{"metric":"maxAngle","operator":"<","threshold":165,"message":"下放伸展不足","deduct":10}]',
           '正面或侧面全身，肩、肘、腕保持可见'
    UNION ALL SELECT '杠铃划船','JOINT_ANGLE_CYCLE',
           '{"joint":"ELBOW","direction":"DECREASE_INCREASE","enterThreshold":140,"exitThreshold":155,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":110,"message":"后拉幅度不足","deduct":20},{"metric":"bodyAngle","operator":"<","threshold":120,"message":"躯干角度变化可能过大","deduct":10}]',
           '侧面，肩、肘、腕、髋、膝和脚踝保持可见'
    UNION ALL SELECT '哑铃单臂划船','JOINT_ANGLE_CYCLE',
           '{"joint":"ELBOW","direction":"DECREASE_INCREASE","enterThreshold":140,"exitThreshold":155,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":110,"message":"后拉幅度不足","deduct":20},{"metric":"maxAngle","operator":"<","threshold":160,"message":"回程伸展不足","deduct":10}]',
           '侧面，支撑稳定且肩、肘、腕保持可见'
    UNION ALL SELECT '高位下拉','JOINT_ANGLE_CYCLE',
           '{"joint":"ELBOW","direction":"DECREASE_INCREASE","enterThreshold":145,"exitThreshold":160,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":115,"message":"下拉幅度不足","deduct":20},{"metric":"maxAngle","operator":"<","threshold":165,"message":"回程伸展不足","deduct":10}]',
           '正面或侧面，肩、肘、腕保持可见'
    UNION ALL SELECT '坐姿划船','JOINT_ANGLE_CYCLE',
           '{"joint":"ELBOW","direction":"DECREASE_INCREASE","enterThreshold":145,"exitThreshold":160,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":115,"message":"后拉幅度不足","deduct":20},{"metric":"maxAngle","operator":"<","threshold":165,"message":"回程伸展不足","deduct":10}]',
           '侧面，躯干、肩、肘、腕保持可见'
    UNION ALL SELECT '直臂下压','JOINT_ANGLE_CYCLE',
           '{"joint":"SHOULDER","direction":"DECREASE_INCREASE","enterThreshold":120,"exitThreshold":145,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":95,"message":"下压幅度不足","deduct":20},{"metric":"angleRange","operator":"<","threshold":30,"message":"动作行程偏小","deduct":10}]',
           '侧面，肩、肘、腕和躯干保持可见'
    UNION ALL SELECT '山羊挺身','JOINT_ANGLE_CYCLE',
           '{"joint":"HIP","direction":"INCREASE_DECREASE","enterThreshold":150,"exitThreshold":120,"minFrames":2}',
           '[{"metric":"maxAngle","operator":"<","threshold":165,"message":"挺身幅度不足","deduct":20},{"metric":"minAngle","operator":">","threshold":110,"message":"下放控制不足","deduct":10}]',
           '侧面，肩、髋、膝和脚踝保持可见'
    UNION ALL SELECT '前蹲','JOINT_ANGLE_CYCLE',
           '{"joint":"KNEE","direction":"DECREASE_INCREASE","enterThreshold":140,"exitThreshold":155,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":120,"message":"下蹲深度不足","deduct":20}]',
           '侧面全身，髋、膝和脚踝保持可见'
    UNION ALL SELECT '箭步蹲','ALTERNATING_CYCLE',
           '{"joint":"KNEE","direction":"DECREASE_INCREASE","enterThreshold":140,"exitThreshold":155,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":120,"message":"下蹲深度不足","deduct":20},{"metric":"sequenceError","operator":">","threshold":0,"message":"左右交替不明显","deduct":10}]',
           '侧面全身，左右腿交替时保持髋、膝、踝可见'
    UNION ALL SELECT '罗马尼亚硬拉','JOINT_ANGLE_CYCLE',
           '{"joint":"HIP","direction":"DECREASE_INCREASE","enterThreshold":150,"exitThreshold":165,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":110,"message":"髋部铰链幅度不足","deduct":20},{"metric":"maxAngle","operator":"<","threshold":170,"message":"顶端伸髋不足","deduct":15}]',
           '侧面全身，肩、髋、膝和脚踝保持可见'
    UNION ALL SELECT '腿举','JOINT_ANGLE_CYCLE',
           '{"joint":"KNEE","direction":"DECREASE_INCREASE","enterThreshold":145,"exitThreshold":160,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":110,"message":"下放幅度不足","deduct":20},{"metric":"maxAngle","operator":"<","threshold":165,"message":"推出伸展不足","deduct":15}]',
           '侧面，髋、膝和脚踝保持可见'
    UNION ALL SELECT '腿屈伸','JOINT_ANGLE_CYCLE',
           '{"joint":"KNEE","direction":"INCREASE_DECREASE","enterThreshold":145,"exitThreshold":110,"minFrames":2}',
           '[{"metric":"maxAngle","operator":"<","threshold":165,"message":"伸展幅度不足","deduct":20},{"metric":"minAngle","operator":">","threshold":100,"message":"回落不充分","deduct":10}]',
           '侧面，髋、膝和脚踝保持可见'
    UNION ALL SELECT '腿弯举','JOINT_ANGLE_CYCLE',
           '{"joint":"KNEE","direction":"DECREASE_INCREASE","enterThreshold":145,"exitThreshold":160,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":110,"message":"弯举幅度不足","deduct":20},{"metric":"maxAngle","operator":"<","threshold":165,"message":"回程伸展不足","deduct":10}]',
           '侧面，髋、膝和脚踝保持可见'
    UNION ALL SELECT '站姿提踵','DISPLACEMENT_CYCLE',
           '{"landmark":"HIP","direction":"UP_DOWN","enterDisplacement":0.025,"exitDisplacement":0.01,"minFrames":2}',
           '[{"metric":"maxDisplacement","operator":"<","threshold":0.04,"message":"提踵高度不足","deduct":20}]',
           '侧面全身固定机位，髋部和脚踝保持可见'
    UNION ALL SELECT '哑铃推举','JOINT_ANGLE_CYCLE',
           '{"joint":"ELBOW","direction":"INCREASE_DECREASE","enterThreshold":135,"exitThreshold":105,"minFrames":2}',
           '[{"metric":"maxAngle","operator":"<","threshold":155,"message":"推举伸展不足","deduct":20},{"metric":"minAngle","operator":">","threshold":95,"message":"下放幅度不足","deduct":10}]',
           '正面或侧面，肩、肘、腕保持可见'
    UNION ALL SELECT '杠铃推举','JOINT_ANGLE_CYCLE',
           '{"joint":"ELBOW","direction":"INCREASE_DECREASE","enterThreshold":135,"exitThreshold":105,"minFrames":2}',
           '[{"metric":"maxAngle","operator":"<","threshold":155,"message":"推举伸展不足","deduct":20},{"metric":"leftRightAngleDiff","operator":">","threshold":15,"message":"左右动作不一致","deduct":10}]',
           '正面，肩、肘、腕保持可见'
    UNION ALL SELECT '侧平举','JOINT_ANGLE_CYCLE',
           '{"joint":"SHOULDER","direction":"INCREASE_DECREASE","enterThreshold":45,"exitThreshold":20,"minFrames":2}',
           '[{"metric":"maxAngle","operator":"<","threshold":65,"message":"侧举高度不足","deduct":20},{"metric":"leftRightAngleDiff","operator":">","threshold":15,"message":"左右动作不一致","deduct":10}]',
           '正面，肩、肘、腕和躯干保持可见'
    UNION ALL SELECT '前平举','JOINT_ANGLE_CYCLE',
           '{"joint":"SHOULDER","direction":"INCREASE_DECREASE","enterThreshold":45,"exitThreshold":20,"minFrames":2}',
           '[{"metric":"maxAngle","operator":"<","threshold":65,"message":"前举高度不足","deduct":20},{"metric":"leftRightAngleDiff","operator":">","threshold":15,"message":"左右动作不一致","deduct":10}]',
           '正面，肩、肘、腕和躯干保持可见'
    UNION ALL SELECT '俯身飞鸟','JOINT_ANGLE_CYCLE',
           '{"joint":"SHOULDER","direction":"INCREASE_DECREASE","enterThreshold":35,"exitThreshold":15,"minFrames":2}',
           '[{"metric":"maxAngle","operator":"<","threshold":50,"message":"展开幅度不足","deduct":20},{"metric":"minAngle","operator":">","threshold":10,"message":"回落不充分","deduct":10}]',
           '侧面或侧前方，躯干、肩、肘、腕保持可见'
    UNION ALL SELECT '面拉','JOINT_ANGLE_CYCLE',
           '{"joint":"ELBOW","direction":"DECREASE_INCREASE","enterThreshold":140,"exitThreshold":155,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":110,"message":"后拉幅度不足","deduct":20},{"metric":"maxAngle","operator":"<","threshold":160,"message":"回程伸展不足","deduct":10}]',
           '正面或侧面，肩、肘、腕保持可见'
    UNION ALL SELECT '哑铃弯举','JOINT_ANGLE_CYCLE',
           '{"joint":"ELBOW","direction":"DECREASE_INCREASE","enterThreshold":140,"exitThreshold":155,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":105,"message":"弯举幅度不足","deduct":20},{"metric":"maxAngle","operator":"<","threshold":160,"message":"下放伸展不足","deduct":10}]',
           '侧面或正面，肩、肘、腕保持可见'
    UNION ALL SELECT '锤式弯举','JOINT_ANGLE_CYCLE',
           '{"joint":"ELBOW","direction":"DECREASE_INCREASE","enterThreshold":140,"exitThreshold":155,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":105,"message":"弯举幅度不足","deduct":20},{"metric":"maxAngle","operator":"<","threshold":160,"message":"下放伸展不足","deduct":10}]',
           '侧面或正面，肩、肘、腕保持可见'
    UNION ALL SELECT '凳上臂屈伸','JOINT_ANGLE_CYCLE',
           '{"joint":"ELBOW","direction":"DECREASE_INCREASE","enterThreshold":140,"exitThreshold":155,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":110,"message":"下降幅度不足","deduct":20},{"metric":"maxAngle","operator":"<","threshold":160,"message":"撑起伸展不足","deduct":15}]',
           '侧面，肩、肘、腕和躯干保持可见'
    UNION ALL SELECT '绳索下压','JOINT_ANGLE_CYCLE',
           '{"joint":"ELBOW","direction":"INCREASE_DECREASE","enterThreshold":130,"exitThreshold":100,"minFrames":2}',
           '[{"metric":"maxAngle","operator":"<","threshold":155,"message":"下压伸展不足","deduct":20},{"metric":"minAngle","operator":">","threshold":90,"message":"回程幅度不足","deduct":10}]',
           '侧面，肩、肘、腕保持可见'
    UNION ALL SELECT '窄距卧推','JOINT_ANGLE_CYCLE',
           '{"joint":"ELBOW","direction":"DECREASE_INCREASE","enterThreshold":130,"exitThreshold":155,"minFrames":3}',
           '[{"metric":"minAngle","operator":">","threshold":110,"message":"下放深度不足","deduct":20},{"metric":"maxAngle","operator":"<","threshold":160,"message":"推起伸展不足","deduct":15}]',
           '侧面或侧前方，肩、肘、腕和躯干保持可见'
    UNION ALL SELECT '平板支撑','HOLD_DURATION',
           '{"targetMin":160,"targetMax":180,"minHoldSeconds":1}',
           '[{"metric":"minValue","operator":"<","threshold":165,"message":"身体直线保持不足","deduct":20}]',
           '侧面全身固定机位，肩、髋和脚踝保持可见'
    UNION ALL SELECT '卷腹','JOINT_ANGLE_CYCLE',
           '{"joint":"HIP","direction":"DECREASE_INCREASE","enterThreshold":135,"exitThreshold":155,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":105,"message":"卷起幅度不足","deduct":20},{"metric":"durationSeconds","operator":"<","threshold":0.6,"message":"动作速度过快","deduct":10}]',
           '侧面，肩、髋和膝盖保持可见'
    UNION ALL SELECT '悬垂举腿','JOINT_ANGLE_CYCLE',
           '{"joint":"HIP","direction":"DECREASE_INCREASE","enterThreshold":135,"exitThreshold":155,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":110,"message":"举腿高度不足","deduct":20},{"metric":"durationSeconds","operator":"<","threshold":0.6,"message":"动作速度过快","deduct":10}]',
           '侧面全身，肩、髋、膝和脚踝保持可见'
    UNION ALL SELECT '俄罗斯转体','ROTATION_CYCLE',
           '{"enterThreshold":0.08,"exitThreshold":0.025,"minFrames":2}',
           '[{"metric":"valueRange","operator":"<","threshold":0.12,"message":"旋转幅度不足","deduct":20},{"metric":"sequenceError","operator":">","threshold":0,"message":"左右旋转不连续","deduct":10}]',
           '正面固定机位，双肩和髋部保持可见'
    UNION ALL SELECT '死虫式','ALTERNATING_CYCLE',
           '{"joint":"KNEE","direction":"INCREASE_DECREASE","enterThreshold":140,"exitThreshold":110,"minFrames":2}',
           '[{"metric":"maxAngle","operator":"<","threshold":155,"message":"腿部伸展不足","deduct":20},{"metric":"sequenceError","operator":">","threshold":0,"message":"左右交替不明显","deduct":10}]',
           '侧面，髋、膝和脚踝保持可见'
    UNION ALL SELECT '慢跑','STEP_CYCLE',
           '{"mode":"ALTERNATING","enterHeight":0.05,"exitHeight":0.02,"minFrames":1,"minIntervalSeconds":0.2}',
           '[{"metric":"maxDisplacement","operator":"<","threshold":0.07,"message":"抬脚幅度较小","deduct":10},{"metric":"sequenceError","operator":">","threshold":0,"message":"左右脚步不连续","deduct":10}]',
           '侧面全身固定机位，髋、膝和脚踝保持可见'
    UNION ALL SELECT '跳绳','STEP_CYCLE',
           '{"mode":"SIMULTANEOUS","enterHeight":0.04,"exitHeight":0.015,"minFrames":1,"minIntervalSeconds":0.2}',
           '[{"metric":"maxDisplacement","operator":"<","threshold":0.06,"message":"跳跃高度不足","deduct":10}]',
           '正面全身固定机位，脚踝始终可见'
    UNION ALL SELECT '动感单车','STEP_CYCLE',
           '{"mode":"ALTERNATING","enterHeight":0.035,"exitHeight":0.015,"minFrames":2,"minIntervalSeconds":0.15}',
           '[{"metric":"sequenceError","operator":">","threshold":0,"message":"左右踩踏不连续","deduct":10}]',
           '侧面固定机位，髋、膝和脚踝尽量无遮挡'
    UNION ALL SELECT '划船机','JOINT_ANGLE_CYCLE',
           '{"joint":"ELBOW","direction":"DECREASE_INCREASE","enterThreshold":140,"exitThreshold":155,"minFrames":2}',
           '[{"metric":"minAngle","operator":">","threshold":110,"message":"后拉幅度不足","deduct":20},{"metric":"durationSeconds","operator":"<","threshold":0.8,"message":"动作速度过快","deduct":10}]',
           '侧面固定机位，躯干、肩、肘、腕和腿部保持可见'
) AS seed ON seed.exercise_name = exercise.name
WHERE NOT EXISTS (
    SELECT 1 FROM exercise_analysis_config existing
    WHERE existing.exercise_id = exercise.id
);


-- 杠铃弯举：DeepSeek 生成后人工审核修正，完成合成规则验证后启用
INSERT INTO exercise_analysis_config
    (exercise_id, exercise_code, exercise_name, algorithm, params_json, rules_json,
     status, source, rule_version, recommended_view)
SELECT
    id,
    'EXERCISE_29',
    '杠铃弯举',
    'JOINT_ANGLE_CYCLE',
    '{"joint":"ELBOW","direction":"DECREASE_INCREASE","enterThreshold":135,"exitThreshold":155,"minFrames":3}',
    '[{"metric":"minAngle","operator":">","threshold":110,"message":"弯举幅度不足，请在稳定躯干的前提下充分屈肘","deduct":20},{"metric":"maxAngle","operator":"<","threshold":165,"message":"下放伸展不足，请控制完成下放","deduct":15},{"metric":"angleRange","operator":"<","threshold":45,"message":"动作行程偏小，请检查弯举和下放幅度","deduct":10},{"metric":"leftRightAngleDiff","operator":">","threshold":20,"message":"左右肘关节角度差异较大，请保持两侧同步","deduct":10}]',
    'ENABLED',
    'MANUAL',
    2,
    '正面或侧前方固定机位，完整拍到肩、肘、腕和躯干'
FROM exercise_lib
WHERE name = '杠铃弯举'
  AND NOT EXISTS (
      SELECT 1 FROM exercise_analysis_config existing
      WHERE existing.exercise_code = 'EXERCISE_29'
  );


-- 状态简化为启用/未启用，未配置由没有配置记录表示
UPDATE exercise_analysis_config SET status = 'DISABLED' WHERE status = 'DRAFT';
