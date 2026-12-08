package com.fitness.ai.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AdminNoticeView {

    private Long id;
    private String title;
    private String content;
    private String type;
    private String link;
    private String sendScope;
    private Integer recipientCount;
    private Integer readCount;
    private Long senderId;
    private String senderName;
    private LocalDateTime createTime;
}
