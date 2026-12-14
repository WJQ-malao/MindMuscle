package com.fitness.ai.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CustomFoodRequest(
        @NotBlank(message = "食物名称不能为空") String name,
        String icon,
        @NotNull(message = "热量不能为空") @DecimalMin("0") @DecimalMax("2000") Double caloriesPer100g,
        @NotNull(message = "蛋白质不能为空") @DecimalMin("0") @DecimalMax("100") Double proteinPer100g,
        @NotNull(message = "碳水不能为空") @DecimalMin("0") @DecimalMax("100") Double carbsPer100g,
        @NotNull(message = "脂肪不能为空") @DecimalMin("0") @DecimalMax("100") Double fatPer100g
) {
}
