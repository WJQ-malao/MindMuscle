package com.fitness.ai.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/** 管理员数据重置：选择要清理的用户数据类别 */
public record UserDataResetRequest(
        @NotEmpty(message = "请至少选择一类要清理的数据") List<String> categories
) {
}
