package com.fitness.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("exercise_analysis_result")
public class ExerciseAnalysisResult {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String exercise;
    private Integer totalReps;
    private Integer validReps;
    private Integer score;
    private Double durationSeconds;
    private Integer framesAnalyzed;
    private String resultJson;
    private String advice;
    private LocalDateTime createTime;
}
