package com.fitness.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitness.ai.dto.ExerciseAnalysisConfigRequest;
import com.fitness.ai.entity.ExerciseAnalysisConfig;
import com.fitness.ai.entity.ExerciseLib;
import com.fitness.ai.mapper.ExerciseAnalysisConfigMapper;
import com.fitness.ai.mapper.ExerciseLibMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ExerciseAnalysisConfigService {

    private static final Logger log = LoggerFactory.getLogger(ExerciseAnalysisConfigService.class);
    private static final Set<String> JOINTS = Set.of("ELBOW", "SHOULDER", "HIP", "KNEE", "ANKLE");
    private static final Set<String> JOINT_RULE_METRICS = Set.of(
            "minAngle", "maxAngle", "angleRange", "bodyAngle", "leftRightAngleDiff", "durationSeconds");
    private static final Set<String> OPEN_CLOSE_RULE_METRICS = Set.of(
            "maxValue", "minValue", "valueRange", "durationSeconds");
    private static final Set<String> ALTERNATING_RULE_METRICS = Set.of(
            "minAngle", "maxAngle", "angleRange", "bodyAngle", "leftRightAngleDiff", "durationSeconds", "sequenceError");
    private static final Set<String> DISPLACEMENT_RULE_METRICS = Set.of(
            "maxValue", "minValue", "valueRange", "durationSeconds", "maxDisplacement");
    private static final Set<String> ROTATION_RULE_METRICS = Set.of(
            "maxValue", "minValue", "valueRange", "durationSeconds", "sequenceError");
    private static final Set<String> STEP_RULE_METRICS = Set.of(
            "maxValue", "minValue", "valueRange", "durationSeconds", "maxDisplacement", "sequenceError");
    private static final Set<String> OPERATORS = Set.of(">", ">=", "<", "<=");

    private final ExerciseAnalysisConfigMapper configMapper;
    private final ExerciseLibMapper exerciseLibMapper;
    private final ObjectMapper objectMapper;
    private final ChatModel chatModel;

    public ExerciseAnalysisConfigService(ExerciseAnalysisConfigMapper configMapper,
                                         ExerciseLibMapper exerciseLibMapper,
                                         ObjectMapper objectMapper, ChatModel chatModel) {
        this.configMapper = configMapper;
        this.exerciseLibMapper = exerciseLibMapper;
        this.objectMapper = objectMapper;
        this.chatModel = chatModel;
    }

    public ExerciseAnalysisConfig enabledConfig(String exerciseCode) {
        ExerciseAnalysisConfig config = configMapper.selectOne(new LambdaQueryWrapper<ExerciseAnalysisConfig>()
                .eq(ExerciseAnalysisConfig::getExerciseCode, exerciseCode)
                .eq(ExerciseAnalysisConfig::getStatus, "ENABLED"));
        if (config == null) {
            throw new IllegalArgumentException("该动作暂不支持视频分析或配置尚未启用");
        }
        analysisPayload(config);
        return config;
    }

    public List<Map<String, Object>> supportedExercises() {
        List<ExerciseAnalysisConfig> configs = configMapper.selectList(
                new LambdaQueryWrapper<ExerciseAnalysisConfig>()
                        .eq(ExerciseAnalysisConfig::getStatus, "ENABLED")
                        .orderByAsc(ExerciseAnalysisConfig::getId));
        List<Map<String, Object>> result = new ArrayList<>();
        for (ExerciseAnalysisConfig config : configs) {
            try {
                analysisPayload(config);
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("exerciseId", config.getExerciseId());
                item.put("code", config.getExerciseCode());
                item.put("name", config.getExerciseName());
                item.put("recommendedView", config.getRecommendedView());
                result.add(item);
            } catch (IllegalArgumentException e) {
                log.warn("忽略无效的动作分析配置 {}: {}", config.getExerciseCode(), e.getMessage());
            }
        }
        return result;
    }

    public Map<String, Object> analysisPayload(ExerciseAnalysisConfig config) {
        NormalizedConfig normalized = normalize(
                config.getAlgorithm(), readParams(config.getParamsJson()), readRules(config.getRulesJson()));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("exercise", config.getExerciseCode());
        payload.put("exerciseName", config.getExerciseName());
        payload.put("algorithm", normalized.algorithm());
        payload.put("params", normalized.params());
        payload.put("rules", normalized.rules());
        payload.put("ruleVersion", config.getRuleVersion());
        payload.put("recommendedView", config.getRecommendedView());
        return payload;
    }

    public List<ExerciseAnalysisConfig> listAll() {
        return configMapper.selectList(new LambdaQueryWrapper<ExerciseAnalysisConfig>()
                .orderByDesc(ExerciseAnalysisConfig::getUpdateTime)
                .orderByDesc(ExerciseAnalysisConfig::getId));
    }

    public ExerciseAnalysisConfig createManual(Long exerciseId, ExerciseAnalysisConfigRequest request) {
        ExerciseLib exercise = exercise(exerciseId);
        ensureNoConfig(exerciseId);
        NormalizedConfig normalized = normalize(request.algorithm(), request.params(), request.rules());
        ExerciseAnalysisConfig config = new ExerciseAnalysisConfig();
        config.setExerciseId(exercise.getId());
        config.setExerciseCode("EXERCISE_" + exercise.getId());
        config.setExerciseName(exercise.getName());
        config.setStatus(request.status());
        config.setSource("MANUAL");
        config.setRuleVersion(1);
        apply(config, normalized, request.recommendedView());
        configMapper.insert(config);
        return config;
    }

    public ExerciseAnalysisConfig update(Long id, ExerciseAnalysisConfigRequest request) {
        ExerciseAnalysisConfig config = configMapper.selectById(id);
        if (config == null) {
            throw new IllegalArgumentException("动作分析配置不存在");
        }
        NormalizedConfig normalized = normalize(request.algorithm(), request.params(), request.rules());
        apply(config, normalized, request.recommendedView());
        config.setStatus(request.status());
        config.setSource("MANUAL");
        config.setRuleVersion(config.getRuleVersion() + 1);
        configMapper.updateById(config);
        return config;
    }

    public ExerciseAnalysisConfig generateDraft(Long exerciseId) {
        ExerciseLib exercise = exercise(exerciseId);
        ensureNoConfig(exerciseId);
        String prompt = """
                为健身视频分析系统生成动作配置草稿，仅返回合法 JSON，不要 Markdown 或额外解释。
                只能从以下主算法中选择：
                1. JOINT_ANGLE_CYCLE：单侧关节屈伸周期。参数：joint(ELBOW/SHOULDER/HIP/KNEE/ANKLE)、
                   direction(DECREASE_INCREASE/INCREASE_DECREASE)、enterThreshold、exitThreshold(0-180)、minFrames。
                   指标：minAngle、maxAngle、angleRange、bodyAngle、leftRightAngleDiff、durationSeconds。
                2. OPEN_CLOSE_CYCLE：开合跳式手脚展开收回。参数：openThreshold、closeThreshold、
                   wristAboveShoulderMargin、minFrames。指标：maxValue、minValue、valueRange、durationSeconds。
                3. HOLD_DURATION：平板支撑等静态姿势。参数：targetMin、targetMax(身体直线角度0-180)、
                   minHoldSeconds(0.1-10)。指标：minValue、maxValue、valueRange、durationSeconds。
                4. ROTATION_CYCLE：俄罗斯转体等左右旋转。参数：enterThreshold、exitThreshold(0-5，进入大于回正)、
                   minFrames。指标：maxValue、minValue、valueRange、durationSeconds、sequenceError。
                5. ALTERNATING_CYCLE：箭步蹲等左右关节交替屈伸。参数同 JOINT_ANGLE_CYCLE，
                   另可用 sequenceError 检查同侧连续动作。
                6. STEP_CYCLE：慢跑或跳绳。参数：mode(ALTERNATING左右交替/SIMULTANEOUS双脚同步)、
                   enterHeight、exitHeight(0-1，进入大于复位)、minFrames、minIntervalSeconds。
                   指标：maxValue、minValue、valueRange、durationSeconds、maxDisplacement、sequenceError。
                7. DISPLACEMENT_CYCLE：提踵、举腿等部位位移周期。参数：landmark(WRIST/HIP/KNEE/ANKLE)、
                   direction(UP_DOWN/DOWN_UP)、enterDisplacement、exitDisplacement(0-1，进入大于复位)、minFrames。
                   指标：maxValue、minValue、valueRange、durationSeconds、maxDisplacement。
                错误规则格式：{"metric":"指标","operator":">/>=/</<=","threshold":数值,
                "message":"不超过100字的中文提示","deduct":0到100}，最多20条。
                输出格式：{"algorithm":"算法编码","params":{},"rules":[],"recommendedView":"推荐拍摄角度"}。
                不得输出其他字段，不得生成代码。阈值只是待验证草稿，不要声称已经验证。
                进入阈值用于开始记录一次可能不完整动作，不能只在动作已经很标准时才开始记录。
                对 DECREASE_INCREASE，minAngle 的 > 或 >= 错误阈值必须小于 enterThreshold；
                maxAngle 的 < 或 <= 错误阈值必须大于 exitThreshold。INCREASE_DECREASE 按相反方向处理。
                对 OPEN_CLOSE_CYCLE，maxValue 的 < 或 <= 错误阈值必须大于 openThreshold，确保规则能够触发。
                如果动作不属于这些模板，返回 {"unsupported":true}。
                动作名称：%s
                动作要点：%s
                """.formatted(exercise.getName(), exercise.getTips() == null ? "无" : exercise.getTips());
        try {
            String content = chatModel.call(new Prompt(prompt)).getResult().getOutput().getText();
            JsonNode root = objectMapper.readTree(stripCodeFence(content));
            if (root.path("unsupported").asBoolean(false)) {
                throw new IllegalArgumentException("该动作不适用当前算法模板，请等待新增算法");
            }
            Map<String, Object> params = objectMapper.convertValue(
                    root.path("params"), new TypeReference<>() {
                    });
            List<Map<String, Object>> rules = objectMapper.convertValue(
                    root.path("rules"), new TypeReference<>() {
                    });
            NormalizedConfig normalized = normalize(root.path("algorithm").asText(), params, rules);
            ExerciseAnalysisConfig config = new ExerciseAnalysisConfig();
            config.setExerciseId(exercise.getId());
            config.setExerciseCode("EXERCISE_" + exercise.getId());
            config.setExerciseName(exercise.getName());
            config.setStatus("DISABLED");
            config.setSource("DEEPSEEK");
            config.setRuleVersion(1);
            apply(config, normalized, root.path("recommendedView").asText(""));
            configMapper.insert(config);
            return config;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("DeepSeek 配置草稿生成失败，请重试或手动配置", e);
        }
    }

    private ExerciseLib exercise(Long id) {
        ExerciseLib exercise = exerciseLibMapper.selectById(id);
        if (exercise == null) {
            throw new IllegalArgumentException("动作不存在");
        }
        return exercise;
    }

    private void ensureNoConfig(Long exerciseId) {
        Long count = configMapper.selectCount(new LambdaQueryWrapper<ExerciseAnalysisConfig>()
                .eq(ExerciseAnalysisConfig::getExerciseId, exerciseId));
        if (count > 0) {
            throw new IllegalArgumentException("该动作已有分析配置，请直接编辑");
        }
    }

    private void apply(ExerciseAnalysisConfig config, NormalizedConfig normalized, String recommendedView) {
        String view = recommendedView == null || recommendedView.isBlank() ? null : recommendedView.trim();
        if (view != null && view.length() > 255) {
            throw new IllegalArgumentException("推荐拍摄角度不能超过 255 字");
        }
        try {
            config.setAlgorithm(normalized.algorithm());
            config.setParamsJson(objectMapper.writeValueAsString(normalized.params()));
            config.setRulesJson(objectMapper.writeValueAsString(normalized.rules()));
            config.setRecommendedView(view);
        } catch (Exception e) {
            throw new IllegalArgumentException("动作分析配置序列化失败", e);
        }
    }

    private NormalizedConfig normalize(String algorithm, Map<String, Object> params,
                                       List<Map<String, Object>> rules) {
        if (params == null || rules == null || rules.size() > 20) {
            throw new IllegalArgumentException("参数不能为空，错误规则最多 20 条");
        }
        Map<String, Object> normalizedParams = new LinkedHashMap<>();
        Set<String> ruleMetrics;
        if ("JOINT_ANGLE_CYCLE".equals(algorithm) || "ALTERNATING_CYCLE".equals(algorithm)) {
            String joint = text(params, "joint");
            String direction = text(params, "direction");
            if (!JOINTS.contains(joint)) {
                throw new IllegalArgumentException("检测关节不受支持");
            }
            if (!Set.of("DECREASE_INCREASE", "INCREASE_DECREASE").contains(direction)) {
                throw new IllegalArgumentException("动作方向不受支持");
            }
            double enter = number(params, "enterThreshold", 0, 180);
            double exit = number(params, "exitThreshold", 0, 180);
            if ("DECREASE_INCREASE".equals(direction) && enter >= exit
                    || "INCREASE_DECREASE".equals(direction) && enter <= exit) {
                throw new IllegalArgumentException("进入阈值与完成阈值的方向不匹配");
            }
            normalizedParams.put("joint", joint);
            normalizedParams.put("direction", direction);
            normalizedParams.put("enterThreshold", enter);
            normalizedParams.put("exitThreshold", exit);
            normalizedParams.put("minFrames", integer(params, "minFrames", 1, 100));
            ruleMetrics = "ALTERNATING_CYCLE".equals(algorithm) ? ALTERNATING_RULE_METRICS : JOINT_RULE_METRICS;
        } else if ("OPEN_CLOSE_CYCLE".equals(algorithm)) {
            double open = number(params, "openThreshold", 0, 20);
            double close = number(params, "closeThreshold", 0, 20);
            if (open <= close) {
                throw new IllegalArgumentException("展开阈值必须大于收回阈值");
            }
            normalizedParams.put("openThreshold", open);
            normalizedParams.put("closeThreshold", close);
            normalizedParams.put("wristAboveShoulderMargin",
                    number(params, "wristAboveShoulderMargin", 0, 1));
            normalizedParams.put("minFrames", integer(params, "minFrames", 1, 100));
            ruleMetrics = OPEN_CLOSE_RULE_METRICS;
        } else if ("HOLD_DURATION".equals(algorithm)) {
            double targetMin = number(params, "targetMin", 0, 180);
            double targetMax = number(params, "targetMax", 0, 180);
            if (targetMin >= targetMax) {
                throw new IllegalArgumentException("保持姿势的最小角度必须小于最大角度");
            }
            normalizedParams.put("targetMin", targetMin);
            normalizedParams.put("targetMax", targetMax);
            normalizedParams.put("minHoldSeconds", number(params, "minHoldSeconds", 0.1, 10));
            ruleMetrics = OPEN_CLOSE_RULE_METRICS;
        } else if ("ROTATION_CYCLE".equals(algorithm)) {
            double enter = number(params, "enterThreshold", 0.001, 5);
            double exit = number(params, "exitThreshold", 0, 5);
            if (enter <= exit) {
                throw new IllegalArgumentException("旋转进入阈值必须大于回正阈值");
            }
            normalizedParams.put("enterThreshold", enter);
            normalizedParams.put("exitThreshold", exit);
            normalizedParams.put("minFrames", integer(params, "minFrames", 1, 100));
            ruleMetrics = ROTATION_RULE_METRICS;
        } else if ("DISPLACEMENT_CYCLE".equals(algorithm)) {
            String landmark = text(params, "landmark");
            String direction = text(params, "direction");
            if (!Set.of("WRIST", "HIP", "KNEE", "ANKLE").contains(landmark)) {
                throw new IllegalArgumentException("位移跟踪部位不受支持");
            }
            if (!Set.of("UP_DOWN", "DOWN_UP").contains(direction)) {
                throw new IllegalArgumentException("位移方向不受支持");
            }
            double enter = number(params, "enterDisplacement", 0.001, 1);
            double exit = number(params, "exitDisplacement", 0, 1);
            if (enter <= exit) {
                throw new IllegalArgumentException("位移进入阈值必须大于复位阈值");
            }
            normalizedParams.put("landmark", landmark);
            normalizedParams.put("direction", direction);
            normalizedParams.put("enterDisplacement", enter);
            normalizedParams.put("exitDisplacement", exit);
            normalizedParams.put("minFrames", integer(params, "minFrames", 1, 100));
            ruleMetrics = DISPLACEMENT_RULE_METRICS;
        } else if ("STEP_CYCLE".equals(algorithm)) {
            String mode = text(params, "mode");
            if (!Set.of("ALTERNATING", "SIMULTANEOUS").contains(mode)) {
                throw new IllegalArgumentException("脚步算法需要交替或同步模式");
            }
            double enter = number(params, "enterHeight", 0.001, 1);
            double exit = number(params, "exitHeight", 0, 1);
            if (enter <= exit) {
                throw new IllegalArgumentException("抬脚进入阈值必须大于落脚复位阈值");
            }
            normalizedParams.put("mode", mode);
            normalizedParams.put("enterHeight", enter);
            normalizedParams.put("exitHeight", exit);
            normalizedParams.put("minFrames", integer(params, "minFrames", 1, 100));
            normalizedParams.put("minIntervalSeconds", number(params, "minIntervalSeconds", 0, 10));
            ruleMetrics = STEP_RULE_METRICS;
        } else {
            throw new IllegalArgumentException("算法模板不受支持");
        }
        List<Map<String, Object>> normalizedRules = new ArrayList<>();
        for (Map<String, Object> rule : rules) {
            String metric = text(rule, "metric");
            String operator = text(rule, "operator");
            String message = text(rule, "message");
            if (!ruleMetrics.contains(metric) || !OPERATORS.contains(operator)) {
                throw new IllegalArgumentException("错误规则包含当前算法不支持的指标或比较方式");
            }
            if (message.isBlank() || message.length() > 100) {
                throw new IllegalArgumentException("错误提示不能为空且不能超过 100 字");
            }
            Map<String, Object> normalizedRule = new LinkedHashMap<>();
            normalizedRule.put("metric", metric);
            normalizedRule.put("operator", operator);
            normalizedRule.put("threshold", number(rule, "threshold", -1000, 1000));
            normalizedRule.put("message", message.trim());
            normalizedRule.put("deduct", number(rule, "deduct", 0, 100));
            normalizedRules.add(normalizedRule);
        }
        validateRuleReachability(algorithm, normalizedParams, normalizedRules);
        return new NormalizedConfig(algorithm, normalizedParams, normalizedRules);
    }

    private void validateRuleReachability(String algorithm, Map<String, Object> params,
                                          List<Map<String, Object>> rules) {
        for (Map<String, Object> rule : rules) {
            String metric = (String) rule.get("metric");
            String operator = (String) rule.get("operator");
            double threshold = ((Number) rule.get("threshold")).doubleValue();
            if ("OPEN_CLOSE_CYCLE".equals(algorithm) && "maxValue".equals(metric)
                    && Set.of("<", "<=").contains(operator)
                    && threshold <= ((Number) params.get("openThreshold")).doubleValue()) {
                throw new IllegalArgumentException("展开不足阈值必须大于展开进入阈值，否则规则无法触发");
            }
            if (!"JOINT_ANGLE_CYCLE".equals(algorithm) && !"ALTERNATING_CYCLE".equals(algorithm)) continue;
            String direction = (String) params.get("direction");
            double enter = ((Number) params.get("enterThreshold")).doubleValue();
            double exit = ((Number) params.get("exitThreshold")).doubleValue();
            if ("DECREASE_INCREASE".equals(direction)) {
                if ("minAngle".equals(metric) && Set.of(">", ">=").contains(operator) && threshold >= enter) {
                    throw new IllegalArgumentException("下降不足阈值必须小于进入阈值，否则不完整动作无法被记录");
                }
                if ("maxAngle".equals(metric) && Set.of("<", "<=").contains(operator) && threshold <= exit) {
                    throw new IllegalArgumentException("伸展不足阈值必须大于完成阈值，否则规则无法触发");
                }
            } else {
                if ("maxAngle".equals(metric) && Set.of("<", "<=").contains(operator) && threshold <= enter) {
                    throw new IllegalArgumentException("上升不足阈值必须大于进入阈值，否则不完整动作无法被记录");
                }
                if ("minAngle".equals(metric) && Set.of(">", ">=").contains(operator) && threshold >= exit) {
                    throw new IllegalArgumentException("回落不足阈值必须小于完成阈值，否则规则无法触发");
                }
            }
        }
    }

    private Map<String, Object> readParams(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (Exception e) {
            throw new IllegalArgumentException("算法参数不是有效的 JSON 对象", e);
        }
    }

    private List<Map<String, Object>> readRules(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (Exception e) {
            throw new IllegalArgumentException("错误规则不是有效的 JSON 数组", e);
        }
    }

    private String text(Map<String, Object> values, String key) {
        Object value = values.get(key);
        return value instanceof String ? ((String) value).trim() : "";
    }

    private double number(Map<String, Object> values, String key, double minimum, double maximum) {
        Object value = values.get(key);
        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException(key + " 必须是数字");
        }
        double result = number.doubleValue();
        if (!Double.isFinite(result) || result < minimum || result > maximum) {
            throw new IllegalArgumentException(key + " 必须在 " + minimum + " 到 " + maximum + " 之间");
        }
        return result;
    }

    private int integer(Map<String, Object> values, String key, int minimum, int maximum) {
        Object value = values.get(key);
        if (!(value instanceof Number number) || number.doubleValue() % 1 != 0) {
            throw new IllegalArgumentException(key + " 必须是整数");
        }
        int result = number.intValue();
        if (result < minimum || result > maximum) {
            throw new IllegalArgumentException(key + " 必须在 " + minimum + " 到 " + maximum + " 之间");
        }
        return result;
    }

    private String stripCodeFence(String content) {
        String text = content == null ? "" : content.trim();
        if (text.startsWith("```")) {
            int firstLineEnd = text.indexOf('\n');
            int end = text.lastIndexOf("```");
            if (firstLineEnd > 0 && end > firstLineEnd) {
                text = text.substring(firstLineEnd + 1, end).trim();
            }
        }
        return text;
    }

    private record NormalizedConfig(String algorithm, Map<String, Object> params,
                                    List<Map<String, Object>> rules) {
    }
}
