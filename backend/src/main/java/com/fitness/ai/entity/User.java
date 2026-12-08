package com.fitness.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("sys_user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String password;
    private String nickname;
    /** USER / ADMIN */
    private String role;
    /** 身高（cm），注册时可不填 */
    private Double heightCm;
    /** MALE/FEMALE */
    private String gender;
    private LocalDate birthDate;
    /** SEDENTARY/LIGHT/MODERATE/HIGH/VERY_HIGH */
    private String activityLevel;
    /** 头像地址（/api/avatars/**），未设置时为 null */
    private String avatar;
    private LocalDateTime createTime;
}
