package com.fitness.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

public record ExerciseAnalysisConfigRequest(
        @NotBlank(message = "算法不能为空")
        String algorithm,
        @NotNull(message = "算法参数不能为空")
        Map<String, Object> params,
        @NotNull(message = "错误规则不能为空")
        List<Map<String, Object>> rules,
        @NotBlank(message = "配置状态不能为空")
        @Pattern(regexp = "ENABLED|DISABLED", message = "配置状态只能是启用或未启用")
        String status,
        @Size(max = 255, message = "推荐拍摄角度不能超过 255 字")
        String recommendedView
) {
}
