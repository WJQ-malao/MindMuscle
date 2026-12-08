package com.fitness.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("nutrition_goal")
public class NutritionGoal {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    /** LOSE_FAT/MAINTAIN/MUSCLE_GAIN */
    private String goalType;
    /** 目标生效日期，修改从当天起生效 */
    private LocalDate effectiveDate;
    private Double calorieTarget;
    private Double proteinTarget;
    private Double carbsTarget;
    private Double fatTarget;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
