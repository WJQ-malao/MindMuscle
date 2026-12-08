package com.fitness.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("diet_record")
public class DietRecord {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private LocalDate recordDate;
    /** BREAKFAST/LUNCH/DINNER/SNACK */
    private String mealType;
    private Long foodId;
    private String foodName;
    private Double amountGrams;
    private Double calories;
    private Double proteinG;
    private Double carbsG;
    private Double fatG;
    private LocalDateTime createTime;
}
