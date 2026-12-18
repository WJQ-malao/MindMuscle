package com.fitness.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ExerciseAnalysisResponse {
    private Long id;
    private String exercise;
    private String exerciseName;
    private Integer totalReps;
    private Integer validReps;
    private Integer score;
    private List<AnalysisError> errors;
    private Double durationSeconds;
    private Integer framesAnalyzed;
    private Map<String, Object> metrics;
    private String model;
    private String ruleVersion;
    private String advice;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AnalysisError {
        private String type;
        private Integer count;
    }
}
