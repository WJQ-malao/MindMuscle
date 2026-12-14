package com.fitness.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("custom_food")
public class CustomFood {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String name;
    private String icon;
    @TableField("calories_per_100g")
    private Double caloriesPer100g;
    @TableField("protein_per_100g")
    private Double proteinPer100g;
    @TableField("carbs_per_100g")
    private Double carbsPer100g;
    @TableField("fat_per_100g")
    private Double fatPer100g;
    private LocalDateTime createTime;
}
