package com.fitness.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("notice")
public class Notice {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String title;
    private String content;
    /** SYSTEM/ANNOUNCEMENT/TRAINING/DIET/REPORT */
    private String type;
    private String link;
    /** ALL/SPECIFIC */
    private String sendScope;
    private Integer recipientCount;
    private Integer readCount;
    private Long senderId;
    private String eventKey;
    private LocalDateTime createTime;
}
