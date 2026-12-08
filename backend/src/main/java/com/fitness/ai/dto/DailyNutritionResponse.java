package com.fitness.ai.dto;

import com.fitness.ai.entity.DietRecord;
import com.fitness.ai.entity.NutritionGoal;

import java.time.LocalDate;
import java.util.List;

public record DailyNutritionResponse(
        LocalDate date,
        List<DietRecord> records,
        NutritionSummary totals,
        NutritionGoal goal,
        NutritionSummary remaining
) {
}
