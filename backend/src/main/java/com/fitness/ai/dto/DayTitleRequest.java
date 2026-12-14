package com.fitness.ai.dto;

import jakarta.validation.constraints.Size;

public record DayTitleRequest(
        @Size(max = 100, message = "计划名称不能超过100字") String title
) {
}
