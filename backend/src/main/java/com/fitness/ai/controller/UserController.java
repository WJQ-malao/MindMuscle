package com.fitness.ai.controller;

import com.fitness.ai.common.Result;
import com.fitness.ai.dto.ProfileUpdateRequest;
import com.fitness.ai.entity.BodyMetric;
import com.fitness.ai.entity.User;
import com.fitness.ai.mapper.UserMapper;
import com.fitness.ai.service.BodyMetricService;
import com.fitness.ai.util.UserContext;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** 个人资料：当前登录用户的头像上传等 */
@RestController
@RequestMapping("/api/user")
public class UserController {

    /** 头像存储目录，见 app.avatars.dir */
    @Value("${app.avatars.dir:./avatars}")
    private String avatarDir;

    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> GENDERS = Set.of("MALE", "FEMALE");
    private static final Set<String> ACTIVITY_LEVELS = Set.of(
            "SEDENTARY", "LIGHT", "MODERATE", "HIGH", "VERY_HIGH");

    private final UserMapper userMapper;
    private final BodyMetricService bodyMetricService;

    public UserController(UserMapper userMapper, BodyMetricService bodyMetricService) {
        this.userMapper = userMapper;
        this.bodyMetricService = bodyMetricService;
    }

    /** 热量预算所需的个人资料（不返回密码等敏感字段） */
    @GetMapping("/profile")
    public Result<Map<String, Object>> profile() {
        User user = userMapper.selectById(UserContext.getUserId());
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        Map<String, Object> result = new HashMap<>();
        BodyMetric latest = bodyMetricService.latest(user.getId());
        result.put("heightCm", user.getHeightCm());
        result.put("weightKg", latest == null ? null : latest.getWeightKg());
        result.put("gender", user.getGender());
        result.put("birthDate", user.getBirthDate());
        result.put("activityLevel", user.getActivityLevel());
        return Result.ok(result);
    }

    @PutMapping("/profile")
    public Result<Map<String, Object>> updateProfile(@Valid @RequestBody ProfileUpdateRequest request) {
        String gender = normalizeEnum(request.gender(), GENDERS, "性别应为 MALE/FEMALE");
        String activityLevel = normalizeEnum(request.activityLevel(), ACTIVITY_LEVELS,
                "活动量应为 SEDENTARY/LIGHT/MODERATE/HIGH/VERY_HIGH");
        if (request.birthDate() != null && request.birthDate().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("出生日期不能晚于今天");
        }
        User update = new User();
        update.setId(UserContext.getUserId());
        update.setHeightCm(request.heightCm());
        update.setGender(gender);
        update.setBirthDate(request.birthDate());
        update.setActivityLevel(activityLevel);
        userMapper.updateById(update);
        bodyMetricService.upsertTodayWeight(UserContext.getUserId(), request.weightKg());
        return profile();
    }

    /**
     * 上传头像（multipart 表单字段 file）。
     * 前端先用 cropperjs 裁剪为方形 JPG/PNG 再上传；返回可匿名访问的 /api/avatars/** 地址。
     */
    @PostMapping("/avatar")
    public Result<Map<String, String>> uploadAvatar(@RequestParam("file") MultipartFile file) throws Exception {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("文件为空");
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = original.contains(".") ? original.substring(original.lastIndexOf('.') + 1).toLowerCase() : "";
        if (!ALLOWED_EXT.contains(ext)) {
            throw new IllegalArgumentException("仅支持 jpg / png / webp 图片");
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new IllegalArgumentException("图片不能超过 5MB");
        }

        Long userId = UserContext.getUserId();
        Path dir = Path.of(avatarDir).toAbsolutePath().normalize();
        Files.createDirectories(dir);
        // 同名覆盖：一个用户只有一张头像
        String fileName = userId + "." + ext;
        Path target = dir.resolve(fileName);
        Files.copy(file.getInputStream(), target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);

        String url = "/api/avatars/" + fileName;
        User update = new User();
        update.setId(userId);
        update.setAvatar(url);
        userMapper.updateById(update);
        return Result.ok(Map.of("url", url));
    }

    private String normalizeEnum(String value, Set<String> allowed, String message) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        if (!allowed.contains(normalized)) {
            throw new IllegalArgumentException(message);
        }
        return normalized;
    }
}
