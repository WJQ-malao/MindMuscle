package com.fitness.ai.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserNoticeView {

    private Long noticeId;
    private String title;
    private String content;
    private String type;
    private String link;
    private String senderName;
    private LocalDateTime createTime;
    private Boolean isRead;
    private LocalDateTime readTime;
}
