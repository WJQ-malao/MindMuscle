package com.fitness.ai.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record DietRecordRequest(
        LocalDate recordDate,
        @NotBlank(message = "餐次不能为空") String mealType,
        Long foodId,
        Boolean custom,
        @Valid CustomFoodRequest customFood,
        @NotNull(message = "食用重量不能为空")
        @DecimalMin(value = "1", message = "食用重量至少为 1g")
        @DecimalMax(value = "5000", message = "食用重量不能超过 5000g")
        Double amountGrams
) {
}
