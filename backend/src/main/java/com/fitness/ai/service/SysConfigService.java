package com.fitness.ai.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fitness.ai.entity.SysConfig;
import com.fitness.ai.mapper.SysConfigMapper;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class SysConfigService {

    public static final String AI_COACH_ENABLED_KEY = "ai_coach_enabled";
    public static final String FOOD_RECOGNITION_ENABLED_KEY = "ai_food_recognition_enabled";
    public static final String EXERCISE_ANALYSIS_ENABLED_KEY = "ai_exercise_analysis_enabled";
    public static final String DISABLED_TIP = "AI 教练功能暂时关闭，请联系管理员开启后再试";

    private final SysConfigMapper configMapper;

    public SysConfigService(SysConfigMapper configMapper) {
        this.configMapper = configMapper;
    }

    public boolean isAiCoachEnabled() {
        return isEnabled(AI_COACH_ENABLED_KEY);
    }

    public boolean isFoodRecognitionEnabled() {
        return isEnabled(FOOD_RECOGNITION_ENABLED_KEY);
    }

    public boolean isExerciseAnalysisEnabled() {
        return isEnabled(EXERCISE_ANALYSIS_ENABLED_KEY);
    }

    public Map<String, Boolean> aiFeatures() {
        Map<String, Boolean> features = new LinkedHashMap<>();
        features.put("coach", isAiCoachEnabled());
        features.put("exercise", isExerciseAnalysisEnabled());
        features.put("food", isFoodRecognitionEnabled());
        return features;
    }

    public void setAiCoachEnabled(boolean enabled) {
        setEnabled(AI_COACH_ENABLED_KEY, enabled);
    }

    public void setFoodRecognitionEnabled(boolean enabled) {
        setEnabled(FOOD_RECOGNITION_ENABLED_KEY, enabled);
    }

    public void setExerciseAnalysisEnabled(boolean enabled) {
        setEnabled(EXERCISE_ANALYSIS_ENABLED_KEY, enabled);
    }

    private boolean isEnabled(String key) {
        SysConfig config = configMapper.selectById(key);
        return config == null || !"0".equals(config.getConfigValue());
    }

    private void setEnabled(String key, boolean enabled) {
        String value = enabled ? "1" : "0";
        int updated = configMapper.update(null, new LambdaUpdateWrapper<SysConfig>()
                .eq(SysConfig::getConfigKey, key)
                .set(SysConfig::getConfigValue, value));
        if (updated == 0) {
            SysConfig config = new SysConfig();
            config.setConfigKey(key);
            config.setConfigValue(value);
            configMapper.insert(config);
        }
    }
}
