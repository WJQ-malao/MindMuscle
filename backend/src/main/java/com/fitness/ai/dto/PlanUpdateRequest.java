package com.fitness.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PlanUpdateRequest(
        @NotBlank(message = "计划名称不能为空") @Size(max = 200, message = "计划名称不能超过200字") String title,
        @Size(max = 50, message = "训练目标不能超过50字") String goal
) {
}
