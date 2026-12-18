package com.fitness.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("exercise_analysis_config")
public class ExerciseAnalysisConfig {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long exerciseId;
    private String exerciseCode;
    private String exerciseName;
    private String algorithm;
    private String paramsJson;
    private String rulesJson;
    private String status;
    private String source;
    private Integer ruleVersion;
    private String recommendedView;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
