package com.fitness.ai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.ai.common.Result;
import com.fitness.ai.dto.UserDataResetRequest;
import com.fitness.ai.entity.Notice;
import com.fitness.ai.entity.SysRole;
import com.fitness.ai.entity.User;
import com.fitness.ai.entity.UserNotice;
import com.fitness.ai.entity.UserRole;
import com.fitness.ai.entity.WorkoutDayTitle;
import com.fitness.ai.mapper.CheckinMapper;
import com.fitness.ai.mapper.BodyMetricMapper;
import com.fitness.ai.mapper.CustomFoodMapper;
import com.fitness.ai.mapper.DietRecordMapper;
import com.fitness.ai.mapper.ExerciseAnalysisResultMapper;
import com.fitness.ai.mapper.KnowledgeFileMapper;
import com.fitness.ai.mapper.NoticeMapper;
import com.fitness.ai.mapper.NutritionGoalMapper;
import com.fitness.ai.mapper.PlanArchiveItemMapper;
import com.fitness.ai.mapper.PlanArchiveMapper;
import com.fitness.ai.mapper.SysRoleMapper;
import com.fitness.ai.mapper.UserMapper;
import com.fitness.ai.mapper.UserNoticeMapper;
import com.fitness.ai.mapper.UserRoleMapper;
import com.fitness.ai.mapper.WorkoutDayTitleMapper;
import com.fitness.ai.mapper.WorkoutItemMapper;
import com.fitness.ai.mapper.WorkoutPlanMapper;
import com.fitness.ai.security.RequireRole;
import com.fitness.ai.service.SysConfigService;
import com.fitness.ai.util.UserContext;
import jakarta.validation.Valid;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 平台管理接口：仅管理员可用（RBAC: admin:overview 权限点） */
@RestController
@RequestMapping("/api/admin")
@RequireRole("ADMIN")
public class AdminController {

    private final UserMapper userMapper;
    private final CheckinMapper checkinMapper;
    private final WorkoutPlanMapper planMapper;
    private final WorkoutItemMapper itemMapper;
    private final BodyMetricMapper metricMapper;
    private final PlanArchiveMapper archiveMapper;
    private final PlanArchiveItemMapper archiveItemMapper;
    private final KnowledgeFileMapper knowledgeFileMapper;
    private final UserRoleMapper userRoleMapper;
    private final SysRoleMapper roleMapper;
    private final WorkoutDayTitleMapper dayTitleMapper;
    private final DietRecordMapper dietRecordMapper;
    private final NutritionGoalMapper nutritionGoalMapper;
    private final CustomFoodMapper customFoodMapper;
    private final ExerciseAnalysisResultMapper analysisResultMapper;
    private final UserNoticeMapper userNoticeMapper;
    private final NoticeMapper noticeMapper;
    private final SysConfigService sysConfigService;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AdminController(UserMapper userMapper, CheckinMapper checkinMapper,
                           WorkoutPlanMapper planMapper, WorkoutItemMapper itemMapper,
                           BodyMetricMapper metricMapper, PlanArchiveMapper archiveMapper,
                           PlanArchiveItemMapper archiveItemMapper, KnowledgeFileMapper knowledgeFileMapper,
                           UserRoleMapper userRoleMapper, SysRoleMapper roleMapper,
                           WorkoutDayTitleMapper dayTitleMapper, DietRecordMapper dietRecordMapper,
                           NutritionGoalMapper nutritionGoalMapper, CustomFoodMapper customFoodMapper,
                           ExerciseAnalysisResultMapper analysisResultMapper,
                           UserNoticeMapper userNoticeMapper, NoticeMapper noticeMapper,
                           SysConfigService sysConfigService) {
        this.userMapper = userMapper;
        this.checkinMapper = checkinMapper;
        this.planMapper = planMapper;
        this.itemMapper = itemMapper;
        this.metricMapper = metricMapper;
        this.archiveMapper = archiveMapper;
        this.archiveItemMapper = archiveItemMapper;
        this.knowledgeFileMapper = knowledgeFileMapper;
        this.userRoleMapper = userRoleMapper;
        this.roleMapper = roleMapper;
        this.dayTitleMapper = dayTitleMapper;
        this.dietRecordMapper = dietRecordMapper;
        this.nutritionGoalMapper = nutritionGoalMapper;
        this.customFoodMapper = customFoodMapper;
        this.analysisResultMapper = analysisResultMapper;
        this.userNoticeMapper = userNoticeMapper;
        this.noticeMapper = noticeMapper;
        this.sysConfigService = sysConfigService;
    }

    /** AI 教练开关状态（管理员在知识库管理页查看/操作） */
    @GetMapping("/config/ai-coach")
    public Result<Map<String, Boolean>> aiCoachStatus() {
        return Result.ok(Map.of("enabled", sysConfigService.isAiCoachEnabled()));
    }

    /** 开启/关闭 AI 教练：关闭后普通用户发消息只会收到提示，不调用大模型 */
    @PutMapping("/config/ai-coach")
    public Result<String> setAiCoach(@RequestBody Map<String, Boolean> body) {
        boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        sysConfigService.setAiCoachEnabled(enabled);
        return Result.ok(enabled ? "AI 教练已开启" : "AI 教练已关闭");
    }

    @GetMapping("/config/ai-features")
    public Result<Map<String, Boolean>> aiFeatures() {
        return Result.ok(sysConfigService.aiFeatures());
    }

    @PutMapping("/config/ai-features/{feature}")
    public Result<String> setAiFeature(@PathVariable String feature, @RequestBody Map<String, Boolean> body) {
        boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        String name = switch (feature) {
            case "coach" -> {
                sysConfigService.setAiCoachEnabled(enabled);
                yield "AI 教练";
            }
            case "exercise" -> {
                sysConfigService.setExerciseAnalysisEnabled(enabled);
                yield "动作识别";
            }
            case "food" -> {
                sysConfigService.setFoodRecognitionEnabled(enabled);
                yield "食物识别";
            }
            default -> throw new IllegalArgumentException("未知的 AI 功能");
        };
        return Result.ok(name + (enabled ? "已开启" : "已关闭"));
    }

    /** 平台概览：核心指标 + 最近注册用户 */
    @GetMapping("/overview")
    public Result<Map<String, Object>> overview() {
        Map<String, Object> result = new HashMap<>();
        result.put("totalUsers", userMapper.selectCount(null));
        result.put("totalCheckins", checkinMapper.selectCount(null));
        result.put("totalPlans", planMapper.selectCount(null));
        result.put("knowledgeFiles", knowledgeFileMapper.selectCount(null));

        List<User> recentUsers = userMapper.selectList(new LambdaQueryWrapper<User>()
                .select(User::getId, User::getUsername, User::getNickname, User::getRole, User::getCreateTime)
                .orderByDesc(User::getId)
                .last("LIMIT 10"));
        result.put("recentUsers", recentUsers);
        return Result.ok(result);
    }

    /** 用户管理：全量用户列表（含关联表解析出的角色集合） */
    @GetMapping("/users")
    public Result<List<Map<String, Object>>> users() {
        List<User> users = userMapper.selectList(new LambdaQueryWrapper<User>()
                .select(User::getId, User::getUsername, User::getNickname, User::getCreateTime)
                .orderByAsc(User::getId));
        List<SysRole> allRoles = roleMapper.selectList(null);

        List<Map<String, Object>> result = users.stream().map(u -> {
            Map<String, Object> row = new HashMap<>();
            row.put("id", u.getId());
            row.put("username", u.getUsername());
            row.put("nickname", u.getNickname());
            row.put("createTime", u.getCreateTime());
            List<Long> roleIds = userRoleMapper.selectList(new LambdaQueryWrapper<UserRole>()
                            .eq(UserRole::getUserId, u.getId())).stream()
                    .map(UserRole::getRoleId).toList();
            List<String> roleCodes = allRoles.stream()
                    .filter(r -> roleIds.contains(r.getId()))
                    .map(SysRole::getRoleCode).toList();
            row.put("roles", roleCodes);
            return row;
        }).toList();
        return Result.ok(result);
    }

    /** 调整用户角色：整体替换该用户的角色集合（事务） */
    @PutMapping("/users/{userId}/roles")
    @Transactional
    public Result<String> updateRoles(@PathVariable Long userId, @RequestBody Map<String, List<String>> body) {
        List<String> roleCodes = body.getOrDefault("roles", List.of());
        if (Objects.equals(userId, UserContext.getUserId())) {
            throw new IllegalArgumentException("不能修改自己的角色");
        }
        User target = userMapper.selectById(userId);
        if (target == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        List<SysRole> allRoles = roleMapper.selectList(null);
        List<SysRole> newRoles = allRoles.stream()
                .filter(r -> roleCodes.contains(r.getRoleCode()))
                .toList();
        if (newRoles.isEmpty()) {
            throw new IllegalArgumentException("至少保留一个角色");
        }

        // 安全护栏：若剥夺某用户的 ADMIN，需保证系统至少还剩一个管理员
        boolean hadAdmin = userRoleMapper.selectCount(new LambdaQueryWrapper<UserRole>()
                .eq(UserRole::getUserId, userId)
                .in(UserRole::getRoleId, adminRoleIds(allRoles))) > 0;
        boolean keepsAdmin = newRoles.stream().anyMatch(r -> "ADMIN".equals(r.getRoleCode()));
        if (hadAdmin && !keepsAdmin) {
            long otherAdmins = userRoleMapper.selectCount(new LambdaQueryWrapper<UserRole>()
                    .ne(UserRole::getUserId, userId)
                    .in(UserRole::getRoleId, adminRoleIds(allRoles)));
            if (otherAdmins == 0) {
                throw new IllegalArgumentException("系统至少保留一名管理员");
            }
        }

        userRoleMapper.delete(new LambdaQueryWrapper<UserRole>().eq(UserRole::getUserId, userId));
        for (SysRole role : newRoles) {
            UserRole mapping = new UserRole();
            mapping.setUserId(userId);
            mapping.setRoleId(role.getId());
            userRoleMapper.insert(mapping);
        }
        // 冗余主角色字段同步（兼容旧逻辑）
        target.setRole(newRoles.stream().anyMatch(r -> "ADMIN".equals(r.getRoleCode())) ? "ADMIN" : "USER");
        userMapper.updateById(target);
        return Result.ok("角色已更新");
    }

    private List<Long> adminRoleIds(List<SysRole> allRoles) {
        return allRoles.stream()
                .filter(r -> "ADMIN".equals(r.getRoleCode()))
                .map(SysRole::getId)
                .toList();
    }

    /** 用户资料详情：基本信息 + 训练/打卡/体测/存档统计 + 最近体测记录 */
    @GetMapping("/users/{userId}")
    public Result<Map<String, Object>> userProfile(@PathVariable Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        List<SysRole> allRoles = roleMapper.selectList(null);
        List<Long> roleIds = userRoleMapper.selectList(new LambdaQueryWrapper<UserRole>()
                        .eq(UserRole::getUserId, userId)).stream()
                .map(UserRole::getRoleId).toList();
        List<String> roleCodes = allRoles.stream()
                .filter(r -> roleIds.contains(r.getId()))
                .map(SysRole::getRoleCode).toList();

        Map<String, Object> profile = new HashMap<>();
        profile.put("id", user.getId());
        profile.put("username", user.getUsername());
        profile.put("nickname", user.getNickname());
        profile.put("heightCm", user.getHeightCm());
        profile.put("role", user.getRole());
        profile.put("roles", roleCodes);
        profile.put("createTime", user.getCreateTime());
        profile.put("planCount", planMapper.selectCount(
                new LambdaQueryWrapper<com.fitness.ai.entity.WorkoutPlan>().eq(com.fitness.ai.entity.WorkoutPlan::getUserId, userId)));
        profile.put("checkinCount", checkinMapper.selectCount(
                new LambdaQueryWrapper<com.fitness.ai.entity.Checkin>().eq(com.fitness.ai.entity.Checkin::getUserId, userId)));
        profile.put("metricCount", metricMapper.selectCount(
                new LambdaQueryWrapper<com.fitness.ai.entity.BodyMetric>().eq(com.fitness.ai.entity.BodyMetric::getUserId, userId)));
        profile.put("archiveCount", archiveMapper.selectCount(
                new LambdaQueryWrapper<com.fitness.ai.entity.PlanArchive>().eq(com.fitness.ai.entity.PlanArchive::getUserId, userId)));
        profile.put("recentMetrics", metricMapper.selectList(new LambdaQueryWrapper<com.fitness.ai.entity.BodyMetric>()
                .eq(com.fitness.ai.entity.BodyMetric::getUserId, userId)
                .orderByDesc(com.fitness.ai.entity.BodyMetric::getRecordDate)
                .last("LIMIT 7")));
        return Result.ok(profile);
    }

    /** 重设用户密码（管理员兜底操作，不校验旧密码） */
    @PutMapping("/users/{userId}/reset-password")
    public Result<String> resetPassword(@PathVariable Long userId, @RequestBody Map<String, String> body) {
        String newPassword = body.get("newPassword");
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("新密码至少 6 位");
        }
        User target = userMapper.selectById(userId);
        if (target == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        target.setPassword(encoder.encode(newPassword));
        userMapper.updateById(target);
        return Result.ok("密码已重置");
    }

    /** 删除用户：级联清理其角色、计划、打卡、体测、存档等全部个人数据 */
    @DeleteMapping("/users/{userId}")
    @Transactional
    public Result<String> deleteUser(@PathVariable Long userId) {
        if (Objects.equals(userId, UserContext.getUserId())) {
            throw new IllegalArgumentException("不能删除自己的账号");
        }
        User target = userMapper.selectById(userId);
        if (target == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        List<SysRole> allRoles = roleMapper.selectList(null);
        boolean isAdmin = userRoleMapper.selectCount(new LambdaQueryWrapper<UserRole>()
                .eq(UserRole::getUserId, userId)
                .in(UserRole::getRoleId, adminRoleIds(allRoles))) > 0;
        if (isAdmin) {
            long otherAdmins = userRoleMapper.selectCount(new LambdaQueryWrapper<UserRole>()
                    .ne(UserRole::getUserId, userId)
                    .in(UserRole::getRoleId, adminRoleIds(allRoles)));
            if (otherAdmins == 0) {
                throw new IllegalArgumentException("系统至少保留一名管理员");
            }
        }
        deletePlans(userId);
        deleteArchives(userId);
        checkinMapper.delete(new LambdaQueryWrapper<com.fitness.ai.entity.Checkin>()
                .eq(com.fitness.ai.entity.Checkin::getUserId, userId));
        metricMapper.delete(new LambdaQueryWrapper<com.fitness.ai.entity.BodyMetric>()
                .eq(com.fitness.ai.entity.BodyMetric::getUserId, userId));
        dietRecordMapper.delete(new LambdaQueryWrapper<com.fitness.ai.entity.DietRecord>()
                .eq(com.fitness.ai.entity.DietRecord::getUserId, userId));
        nutritionGoalMapper.delete(new LambdaQueryWrapper<com.fitness.ai.entity.NutritionGoal>()
                .eq(com.fitness.ai.entity.NutritionGoal::getUserId, userId));
        customFoodMapper.delete(new LambdaQueryWrapper<com.fitness.ai.entity.CustomFood>()
                .eq(com.fitness.ai.entity.CustomFood::getUserId, userId));
        analysisResultMapper.delete(new LambdaQueryWrapper<com.fitness.ai.entity.ExerciseAnalysisResult>()
                .eq(com.fitness.ai.entity.ExerciseAnalysisResult::getUserId, userId));
        deleteNotices(userId);
        userRoleMapper.delete(new LambdaQueryWrapper<UserRole>().eq(UserRole::getUserId, userId));
        userMapper.deleteById(userId);
        return Result.ok("用户已删除");
    }

    /** 管理员数据重置：按所选类别清理该用户的个人数据，账号、密码、角色保留 */
    @PostMapping("/users/{userId}/reset-data")
    @Transactional
    public Result<Map<String, Object>> resetUserData(@PathVariable Long userId,
                                                     @Valid @RequestBody UserDataResetRequest request) {
        User target = userMapper.selectById(userId);
        if (target == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String category : request.categories()) {
            switch (category) {
                case "plan" -> counts.put("plan", deletePlans(userId));
                case "archive" -> counts.put("archive", deleteArchives(userId));
                case "checkin" -> counts.put("checkin", checkinMapper.delete(
                        new LambdaQueryWrapper<com.fitness.ai.entity.Checkin>()
                                .eq(com.fitness.ai.entity.Checkin::getUserId, userId)));
                case "metric" -> counts.put("metric", metricMapper.delete(
                        new LambdaQueryWrapper<com.fitness.ai.entity.BodyMetric>()
                                .eq(com.fitness.ai.entity.BodyMetric::getUserId, userId)));
                case "diet" -> counts.put("diet", dietRecordMapper.delete(
                        new LambdaQueryWrapper<com.fitness.ai.entity.DietRecord>()
                                .eq(com.fitness.ai.entity.DietRecord::getUserId, userId)));
                case "nutrition" -> counts.put("nutrition", nutritionGoalMapper.delete(
                        new LambdaQueryWrapper<com.fitness.ai.entity.NutritionGoal>()
                                .eq(com.fitness.ai.entity.NutritionGoal::getUserId, userId)));
                case "customFood" -> counts.put("customFood", customFoodMapper.delete(
                        new LambdaQueryWrapper<com.fitness.ai.entity.CustomFood>()
                                .eq(com.fitness.ai.entity.CustomFood::getUserId, userId)));
                case "notice" -> counts.put("notice", deleteNotices(userId));
                default -> throw new IllegalArgumentException("未知的数据类别：" + category);
            }
        }
        Map<String, Object> result = new HashMap<>();
        result.put("userId", userId);
        result.put("counts", counts);
        result.put("total", counts.values().stream().mapToInt(Integer::intValue).sum());
        return Result.ok(result);
    }

    /** 删除用户全部训练计划及其动作项、按天名称，返回删除的计划数 */
    private int deletePlans(Long userId) {
        List<Long> planIds = planMapper.selectList(new LambdaQueryWrapper<com.fitness.ai.entity.WorkoutPlan>()
                        .select(com.fitness.ai.entity.WorkoutPlan::getId)
                        .eq(com.fitness.ai.entity.WorkoutPlan::getUserId, userId)).stream()
                .map(com.fitness.ai.entity.WorkoutPlan::getId).toList();
        if (planIds.isEmpty()) {
            return 0;
        }
        dayTitleMapper.delete(new LambdaQueryWrapper<WorkoutDayTitle>()
                .in(WorkoutDayTitle::getPlanId, planIds));
        itemMapper.delete(new LambdaQueryWrapper<com.fitness.ai.entity.WorkoutItem>()
                .in(com.fitness.ai.entity.WorkoutItem::getPlanId, planIds));
        planMapper.deleteBatchIds(planIds);
        return planIds.size();
    }

    /** 删除用户全部计划存档及明细，返回删除的存档数 */
    private int deleteArchives(Long userId) {
        List<Long> archiveIds = archiveMapper.selectList(new LambdaQueryWrapper<com.fitness.ai.entity.PlanArchive>()
                        .select(com.fitness.ai.entity.PlanArchive::getId)
                        .eq(com.fitness.ai.entity.PlanArchive::getUserId, userId)).stream()
                .map(com.fitness.ai.entity.PlanArchive::getId).toList();
        if (archiveIds.isEmpty()) {
            return 0;
        }
        archiveItemMapper.delete(new LambdaQueryWrapper<com.fitness.ai.entity.PlanArchiveItem>()
                .in(com.fitness.ai.entity.PlanArchiveItem::getArchiveId, archiveIds));
        archiveMapper.deleteBatchIds(archiveIds);
        return archiveIds.size();
    }

    /** 删除用户消息接收记录以及该用户发出的通知，返回删除的接收记录数 */
    private int deleteNotices(Long userId) {
        List<Long> sentNoticeIds = noticeMapper.selectList(new LambdaQueryWrapper<Notice>()
                        .select(Notice::getId)
                        .eq(Notice::getSenderId, userId)).stream()
                .map(Notice::getId).toList();
        int removed = userNoticeMapper.delete(new LambdaQueryWrapper<UserNotice>()
                .eq(UserNotice::getUserId, userId));
        if (!sentNoticeIds.isEmpty()) {
            removed += userNoticeMapper.delete(new LambdaQueryWrapper<UserNotice>()
                    .in(UserNotice::getNoticeId, sentNoticeIds));
            noticeMapper.deleteBatchIds(sentNoticeIds);
        }
        return removed;
    }
}
