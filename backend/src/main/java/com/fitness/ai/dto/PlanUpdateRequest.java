package com.fitness.ai.dto;

import jakarta.validation.constraints.Size;

public record PlanUpdateRequest(
        @Size(max = 200, message = "计划名称不能超过200字") String title,
        @Size(max = 50, message = "训练目标不能超过50字") String goal
) {
}
