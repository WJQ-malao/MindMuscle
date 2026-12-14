package com.fitness.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("workout_day_title")
public class WorkoutDayTitle {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long planId;
    /** 1-7 对应周一到周日 */
    private Integer dayOfWeek;
    private String title;
}
