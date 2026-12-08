package com.fitness.ai.dto;

public record CalorieBudgetResponse(
        double bmr,
        double tdee,
        String goalType,
        double calorieTarget,
        double proteinTarget,
        double carbsTarget,
        double fatTarget,
        double weightKg,
        double heightCm,
        int age,
        String activityLevel,
        String formula,
        String note
) {
}
