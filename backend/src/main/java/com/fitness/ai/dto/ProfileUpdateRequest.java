package com.fitness.ai.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

import java.time.LocalDate;

public record ProfileUpdateRequest(
        @DecimalMin(value = "20", message = "体重应在 20-300kg 之间")
        @DecimalMax(value = "300", message = "体重应在 20-300kg 之间") Double weightKg,
        @DecimalMin(value = "50", message = "身高应在 50-250cm 之间")
        @DecimalMax(value = "250", message = "身高应在 50-250cm 之间") Double heightCm,
        String gender,
        LocalDate birthDate,
        String activityLevel
) {
}
