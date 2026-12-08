package com.fitness.ai.dto;

public record FatigueResult(
        int fatigueScore,
        String level,
        double plannedVolume,
        double baselineVolume,
        double ratio,
        String baselineSource,
        boolean alertCreated
) {
}
