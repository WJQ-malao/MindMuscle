package com.fitness.ai.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record NutritionGoalRequest(
        @NotBlank(message = "目标类型不能为空") String goalType,
        @NotNull(message = "热量目标不能为空")
        @DecimalMin(value = "1", message = "热量目标必须大于 0") Double calorieTarget,
        @NotNull(message = "蛋白质目标不能为空")
        @DecimalMin(value = "0", message = "蛋白质目标不能为负数") Double proteinTarget,
        @NotNull(message = "碳水目标不能为空")
        @DecimalMin(value = "0", message = "碳水目标不能为负数") Double carbsTarget,
        @NotNull(message = "脂肪目标不能为空")
        @DecimalMin(value = "0", message = "脂肪目标不能为负数") Double fatTarget
) {
}
