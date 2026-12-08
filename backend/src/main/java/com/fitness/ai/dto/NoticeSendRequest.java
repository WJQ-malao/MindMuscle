package com.fitness.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record NoticeSendRequest(
        @NotBlank(message = "消息标题不能为空")
        @Size(max = 200, message = "消息标题不能超过 200 字") String title,
        @NotBlank(message = "消息内容不能为空") String content,
        @NotBlank(message = "消息类型不能为空") String type,
        @Size(max = 255, message = "跳转地址不能超过 255 字") String link,
        @NotBlank(message = "发送范围不能为空") String sendScope,
        List<Long> recipientIds
) {
}
