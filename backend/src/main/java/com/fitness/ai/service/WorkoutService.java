package com.fitness.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.ai.dto.PlanCreateRequest;
import com.fitness.ai.entity.Checkin;
import com.fitness.ai.entity.WorkoutDayTitle;
import com.fitness.ai.entity.WorkoutItem;
import com.fitness.ai.entity.WorkoutPlan;
import com.fitness.ai.event.CheckinCompletedEvent;
import com.fitness.ai.mapper.CheckinMapper;
import com.fitness.ai.mapper.WorkoutDayTitleMapper;
import com.fitness.ai.mapper.WorkoutItemMapper;
import com.fitness.ai.mapper.WorkoutPlanMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class WorkoutService {

    private final WorkoutPlanMapper planMapper;
    private final WorkoutItemMapper itemMapper;
    private final CheckinMapper checkinMapper;
    private final WorkoutDayTitleMapper dayTitleMapper;
    private final ApplicationEventPublisher eventPublisher;

    public WorkoutService(WorkoutPlanMapper planMapper, WorkoutItemMapper itemMapper,
                          CheckinMapper checkinMapper, WorkoutDayTitleMapper dayTitleMapper,
                          ApplicationEventPublisher eventPublisher) {
        this.planMapper = planMapper;
        this.itemMapper = itemMapper;
        this.checkinMapper = checkinMapper;
        this.dayTitleMapper = dayTitleMapper;
        this.eventPublisher = eventPublisher;
    }

    public List<WorkoutPlan> listPlans(Long userId) {
        archiveExpiredPlans(userId);
        return planMapper.selectList(new LambdaQueryWrapper<WorkoutPlan>()
                .eq(WorkoutPlan::getUserId, userId)
                .orderByDesc(WorkoutPlan::getId));
    }

    /** 一天一计划：所属周已结束的 ACTIVE 计划自动归档（weekStart 为空的历史数据不动） */
    private void archiveExpiredPlans(Long userId) {
        LocalDate today = LocalDate.now();
        List<WorkoutPlan> expired = planMapper.selectList(new LambdaQueryWrapper<WorkoutPlan>()
                .eq(WorkoutPlan::getUserId, userId)
                .eq(WorkoutPlan::getStatus, "ACTIVE")
                .isNotNull(WorkoutPlan::getWeekStart)
                .lt(WorkoutPlan::getWeekStart, today.minusDays(6)));
        for (WorkoutPlan plan : expired) {
            plan.setStatus("ARCHIVED");
            planMapper.updateById(plan);
        }
    }

    /** 当前周的周一日期 */
    public static LocalDate currentWeekMonday() {
        return LocalDate.now().with(java.time.DayOfWeek.MONDAY);
    }

    /** 周区间展示文本，如 11/17-11/23 */
    public static String weekRangeText(LocalDate weekStart) {
        if (weekStart == null) {
            return "";
        }
        java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("MM/dd");
        return weekStart.format(fmt) + "-" + weekStart.plusDays(6).format(fmt);
    }

    public List<WorkoutItem> listItems(Long planId) {
        return itemMapper.selectList(new LambdaQueryWrapper<WorkoutItem>()
                .eq(WorkoutItem::getPlanId, planId)
                .orderByAsc(WorkoutItem::getDayOfWeek)
                .orderByAsc(WorkoutItem::getSort));
    }

    @Transactional
    public WorkoutPlan updatePlanDetails(Long userId, Long planId, String title, String goal) {
        WorkoutPlan plan = planMapper.selectById(planId);
        if (plan == null || !plan.getUserId().equals(userId)) {
            throw new IllegalArgumentException("计划不存在或无权操作");
        }
        String normalizedGoal = goal == null || goal.isBlank() ? "保持" : goal.trim();
        plan.setTitle(title == null ? "" : title.trim());
        plan.setGoal(normalizedGoal);
        planMapper.updateById(plan);
        return plan;
    }

    /** 计划的按天名称：{dayOfWeek: title} */
    public Map<Integer, String> listDayTitles(Long userId, Long planId) {
        requireOwnedPlan(userId, planId);
        Map<Integer, String> titles = new LinkedHashMap<>();
        dayTitleMapper.selectList(new LambdaQueryWrapper<WorkoutDayTitle>()
                        .eq(WorkoutDayTitle::getPlanId, planId)
                        .orderByAsc(WorkoutDayTitle::getDayOfWeek))
                .forEach(t -> titles.put(t.getDayOfWeek(), t.getTitle()));
        return titles;
    }

    /** 设置某一天的名称，留空则删除该天名称（前端回退显示当天日期） */
    @Transactional
    public Map<Integer, String> updateDayTitle(Long userId, Long planId, int dayOfWeek, String title) {
        requireOwnedPlan(userId, planId);
        if (dayOfWeek < 1 || dayOfWeek > 7) {
            throw new IllegalArgumentException("训练日必须在 1-7 之间");
        }
        WorkoutDayTitle existing = dayTitleMapper.selectOne(new LambdaQueryWrapper<WorkoutDayTitle>()
                .eq(WorkoutDayTitle::getPlanId, planId)
                .eq(WorkoutDayTitle::getDayOfWeek, dayOfWeek));
        String clean = title == null ? "" : title.trim();
        if (clean.isEmpty()) {
            if (existing != null) {
                dayTitleMapper.deleteById(existing.getId());
            }
        } else if (existing != null) {
            existing.setTitle(clean);
            dayTitleMapper.updateById(existing);
        } else {
            WorkoutDayTitle created = new WorkoutDayTitle();
            created.setPlanId(planId);
            created.setDayOfWeek(dayOfWeek);
            created.setTitle(clean);
            dayTitleMapper.insert(created);
        }
        return listDayTitles(userId, planId);
    }

    /** 规则模板生成训练计划：具体动作编排由确定性规则完成，
     * 大模型只负责对话和触发，不参与数值与编排决策（护栏设计）。
     * AI 计划为连续 1-3 天；没有进行中计划时从今天开始，否则从明天开始。
     * 新计划创建时自动归档旧的进行中计划，保证同时只有一个 ACTIVE。
     */
    @Transactional
    public WorkoutPlan generatePlan(Long userId, String goal, int days) {
        if (days < 1 || days > 3) {
            throw new IllegalArgumentException("AI 生成的连续训练天数必须在 1-3 之间");
        }
        archiveExpiredPlans(userId);
        List<WorkoutPlan> activePlans = planMapper.selectList(new LambdaQueryWrapper<WorkoutPlan>()
                .eq(WorkoutPlan::getUserId, userId)
                .eq(WorkoutPlan::getStatus, "ACTIVE"));
        for (WorkoutPlan old : activePlans) {
            old.setStatus("ARCHIVED");
            planMapper.updateById(old);
        }

        LocalDate startDate = activePlans.isEmpty() ? LocalDate.now() : LocalDate.now().plusDays(1);
        LocalDate endDate = startDate.plusDays(days - 1L);
        LocalDate weekStart = startDate.minusDays(startDate.getDayOfWeek().getValue() - 1L);
        java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("MM/dd");
        WorkoutPlan plan = new WorkoutPlan();
        plan.setUserId(userId);
        plan.setGoal(goal);
        plan.setStatus("ACTIVE");
        plan.setSource("AI");
        plan.setWeekStart(weekStart);
        plan.setTitle(goal + "·连续" + days + "天（" + startDate.format(fmt) + "-" + endDate.format(fmt) + "）");
        planMapper.insert(plan);

        int[] consecutiveDays = java.util.stream.IntStream.range(0, days)
                .map(i -> startDate.plusDays(i).getDayOfWeek().getValue())
                .toArray();
        List<WorkoutItem> items = buildTemplate(goal, consecutiveDays);
        for (WorkoutItem item : items) {
            item.setPlanId(plan.getId());
            itemMapper.insert(item);
        }
        return plan;
    }

    /** 经典分化模板：根据本周训练日列表轮换肌群 */
    private List<WorkoutItem> buildTemplate(String goal, int[] trainingDays) {
        List<WorkoutItem> items = new ArrayList<>();
        int sort = 0;
        for (int i = 0; i < trainingDays.length; i++) {
            String[] session = pickSession(goal, trainingDays.length, i);
            int finalI = i;
            int finalSort = sort;
            items.addAll(List.of(
                    item(trainingDays[finalI], session[0], session[1], 4, 10, finalSort),
                    item(trainingDays[finalI], session[0], session[2], 3, 12, finalSort + 1),
                    item(trainingDays[finalI], "有氧", "慢跑/跳绳", 20, 1, finalSort + 2)
            ));
            sort += 3;
        }
        return items;
    }

    /** 返回 {肌群, 动作1, 动作2}，按目标和当天序号轮换 */
    private String[] pickSession(String goal, int daysPerWeek, int index) {
        boolean fatLoss = goal != null && goal.contains("脂");
        String[][] rotation = fatLoss
                ? new String[][]{
                    {"腿", "深蹲", "箭步蹲"},
                    {"胸", "俯卧撑", "哑铃卧推"},
                    {"背", "引体向上", "划船"},
                    {"核心", "平板支撑", "卷腹"},
                    {"有氧", "HIIT循环", "波比跳"}}
                : new String[][]{
                    {"胸", "杠铃卧推", "哑铃飞鸟"},
                    {"背", "引体向上", "杠铃划船"},
                    {"腿", "深蹲", "硬拉"},
                    {"肩", "哑铃推举", "侧平举"},
                    {"手臂", "弯举", "臂屈伸"}};
        return rotation[index % rotation.length];
    }

    private WorkoutItem item(int day, String muscle, String exercise, int sets, int reps, int sort) {
        WorkoutItem it = new WorkoutItem();
        it.setDayOfWeek(day);
        it.setMuscleGroup(muscle);
        it.setExerciseName(exercise);
        it.setSets(sets);
        it.setReps(reps);
        it.setSort(sort);
        return it;
    }

    /**
     * 按组打卡：一个记录 = 某动作的某一组。
     * 同组重复打卡视为修改该组数据（次数/重量）。
     */
    @Transactional
    public Checkin checkin(Long userId, Long itemId, int setNo, int repsDone, Double weightUsed) {
        WorkoutItem item = requireOwnedItem(userId, itemId);
        if (setNo < 1 || setNo > item.getSets()) {
            throw new IllegalArgumentException(
                    "组序号超出计划范围（「" + item.getExerciseName() + "」计划为 " + item.getSets() + " 组）");
        }
        Checkin existing = checkinMapper.selectOne(new LambdaQueryWrapper<Checkin>()
                .eq(Checkin::getUserId, userId)
                .eq(Checkin::getItemId, itemId)
                .eq(Checkin::getCheckinDate, LocalDate.now())
                .eq(Checkin::getSetNo, setNo));
        if (existing != null) {
            existing.setRepsDone(repsDone);
            existing.setWeightUsed(weightUsed == null ? 0 : weightUsed);
            checkinMapper.updateById(existing);
            eventPublisher.publishEvent(new CheckinCompletedEvent(userId, LocalDate.now()));
            return existing;
        }
        Checkin checkin = new Checkin();
        checkin.setUserId(userId);
        checkin.setItemId(itemId);
        checkin.setSetNo(setNo);
        checkin.setSetsDone(setNo);
        checkin.setRepsDone(repsDone);
        checkin.setWeightUsed(weightUsed == null ? 0 : weightUsed);
        checkin.setCheckinDate(LocalDate.now());
        checkinMapper.insert(checkin);
        eventPublisher.publishEvent(new CheckinCompletedEvent(userId, LocalDate.now()));
        return checkin;
    }

    public List<Checkin> recentCheckins(Long userId, int limit) {
        return checkinMapper.selectList(new LambdaQueryWrapper<Checkin>()
                .eq(Checkin::getUserId, userId)
                .orderByDesc(Checkin::getId)
                .last("LIMIT " + limit));
    }

    /** 指定日期已打卡的"动作→已打组号列表"映射（按组打卡状态展示） */
    public Map<Long, List<Integer>> checkedSets(Long userId, LocalDate date) {
        return checkinMapper.selectList(new LambdaQueryWrapper<Checkin>()
                        .eq(Checkin::getUserId, userId)
                        .eq(Checkin::getCheckinDate, date)).stream()
                .collect(Collectors.groupingBy(Checkin::getItemId,
                        Collectors.mapping(Checkin::getSetNo, Collectors.toList())));
    }

    /** 撤销某一组的打卡 */
    public void undoSetCheckin(Long userId, Long itemId, int setNo, LocalDate date) {
        checkinMapper.delete(new LambdaQueryWrapper<Checkin>()
                .eq(Checkin::getUserId, userId)
                .eq(Checkin::getItemId, itemId)
                .eq(Checkin::getCheckinDate, date)
                .eq(Checkin::getSetNo, setNo));
    }

    // ============ 手动编辑（Keep 式） ============

    /** 手动创建空计划（来源 MANUAL），绑定到目标周（默认当前周），同一周旧的进行中计划自动归档 */
    @Transactional
    public WorkoutPlan createManualPlan(Long userId, String title, String goal, LocalDate weekStart) {
        archiveExpiredPlans(userId);
        LocalDate targetWeek = (weekStart == null ? currentWeekMonday() : weekStart)
                .with(java.time.DayOfWeek.MONDAY);
        List<WorkoutPlan> activePlans = planMapper.selectList(new LambdaQueryWrapper<WorkoutPlan>()
                .eq(WorkoutPlan::getUserId, userId)
                .eq(WorkoutPlan::getStatus, "ACTIVE")
                .eq(WorkoutPlan::getWeekStart, targetWeek));
        for (WorkoutPlan old : activePlans) {
            old.setStatus("ARCHIVED");
            planMapper.updateById(old);
        }
        WorkoutPlan plan = new WorkoutPlan();
        plan.setUserId(userId);
        plan.setTitle(title);
        plan.setGoal(goal);
        plan.setStatus("ACTIVE");
        plan.setSource("MANUAL");
        plan.setWeekStart(targetWeek);
        planMapper.insert(plan);
        return plan;
    }

    /**
     * 篮子模式创建计划（Keep 式流程：先选动作再建计划）：
     * 动作按选择顺序轮流分摊到每周 N 个训练日，之后再手动微调。
     */
    @Transactional
    public WorkoutPlan createPlanFromBasket(Long userId, String title, String goal, int daysPerWeek,
                                            LocalDate weekStart, List<PlanCreateRequest.Item> items) {
        WorkoutPlan plan = createManualPlan(userId, title, goal, weekStart);
        int[] daySort = new int[8];
        Set<Integer> usedDays = new java.util.TreeSet<>();
        for (int i = 0; i < items.size(); i++) {
            PlanCreateRequest.Item src = items.get(i);
            // 从存档复用时保留原训练日；手动创建则轮流分配
            int dayOfWeek = src.dayOfWeek() != null ? src.dayOfWeek() : (i % daysPerWeek + 1);
            WorkoutItem it = new WorkoutItem();
            it.setPlanId(plan.getId());
            it.setExerciseName(src.exerciseName());
            it.setMuscleGroup(src.muscleGroup());
            it.setDayOfWeek(dayOfWeek);
            it.setSets(src.sets());
            it.setReps(src.reps());
            it.setWeightKg(src.weightKg());
            it.setSort(daySort[dayOfWeek]++);
            itemMapper.insert(it);
            usedDays.add(dayOfWeek);
        }
        // 创建计划时填写的计划名称同步写入各训练日的标题，页面顶部可直接显示
        String planTitle = plan.getTitle() == null ? "" : plan.getTitle().trim();
        if (!planTitle.isEmpty()) {
            for (Integer dayOfWeek : usedDays) {
                WorkoutDayTitle dayTitle = new WorkoutDayTitle();
                dayTitle.setPlanId(plan.getId());
                dayTitle.setDayOfWeek(dayOfWeek);
                dayTitle.setTitle(planTitle);
                dayTitleMapper.insert(dayTitle);
            }
        }
        return plan;
    }

    /** 为计划的某一天添加动作 */
    public WorkoutItem addItem(Long userId, Long planId, String exerciseName, String muscleGroup,
                               int dayOfWeek, int sets, int reps, Double weightKg) {
        requireOwnedPlan(userId, planId);
        WorkoutItem it = new WorkoutItem();
        it.setPlanId(planId);
        it.setExerciseName(exerciseName);
        it.setMuscleGroup(muscleGroup);
        it.setDayOfWeek(dayOfWeek);
        it.setSets(sets);
        it.setReps(reps);
        it.setWeightKg(weightKg);
        Long maxSort = itemMapper.selectCount(new LambdaQueryWrapper<WorkoutItem>()
                .eq(WorkoutItem::getPlanId, planId)
                .eq(WorkoutItem::getDayOfWeek, dayOfWeek));
        it.setSort(maxSort.intValue());
        itemMapper.insert(it);
        return it;
    }

    /** 修改动作（换动作/调组数次数重量/移到别的训练日） */
    public WorkoutItem updateItem(Long userId, Long itemId, String exerciseName, String muscleGroup,
                                  int dayOfWeek, int sets, int reps, Double weightKg) {
        WorkoutItem it = requireOwnedItem(userId, itemId);
        it.setExerciseName(exerciseName);
        it.setMuscleGroup(muscleGroup);
        it.setDayOfWeek(dayOfWeek);
        it.setSets(sets);
        it.setReps(reps);
        it.setWeightKg(weightKg);
        itemMapper.updateById(it);
        return it;
    }

    /** 删除某个动作 */
    public void deleteItem(Long userId, Long itemId) {
        WorkoutItem it = requireOwnedItem(userId, itemId);
        itemMapper.deleteById(it.getId());
    }

    private WorkoutPlan requireOwnedPlan(Long userId, Long planId) {
        WorkoutPlan plan = planMapper.selectById(planId);
        if (plan == null || !plan.getUserId().equals(userId)) {
            throw new IllegalArgumentException("计划不存在或无权操作");
        }
        return plan;
    }

    /** 带归属校验的明细查询（对外接口用） */
    public List<WorkoutItem> listItemsChecked(Long userId, Long planId) {
        requireOwnedPlan(userId, planId);
        return listItems(planId);
    }

    private WorkoutItem requireOwnedItem(Long userId, Long itemId) {
        WorkoutItem it = itemMapper.selectById(itemId);
        if (it == null) {
            throw new IllegalArgumentException("训练项不存在");
        }
        requireOwnedPlan(userId, it.getPlanId());
        return it;
    }

    /** 供 AI 工具读取：用户本周计划 + 明细的文本摘要 */
    public String summarizeActivePlan(Long userId) {
        archiveExpiredPlans(userId);
        WorkoutPlan plan = planMapper.selectOne(new LambdaQueryWrapper<WorkoutPlan>()
                .eq(WorkoutPlan::getUserId, userId)
                .eq(WorkoutPlan::getStatus, "ACTIVE")
                .orderByDesc(WorkoutPlan::getId)
                .last("LIMIT 1"));
        if (plan == null) {
            return "当前没有进行中的训练计划（计划按周生成，可让 AI 为本周生成一份）";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("本周计划（").append(weekRangeText(plan.getWeekStart())).append("）：")
                .append(plan.getTitle()).append("，目标：").append(plan.getGoal()).append("。\n");
        Map<Integer, List<WorkoutItem>> byDay = new LinkedHashMap<>();
        for (WorkoutItem it : listItems(plan.getId())) {
            byDay.computeIfAbsent(it.getDayOfWeek(), k -> new ArrayList<>()).add(it);
        }
        String[] dayNames = {"", "周一", "周二", "周三", "周四", "周五", "周六", "周日"};
        byDay.forEach((day, list) -> {
            sb.append(dayNames[day]).append("：");
            list.forEach(it -> sb.append(it.getExerciseName())
                    .append(it.getWeightKg() != null ? " " + it.getWeightKg() + "kg" : "")
                    .append(" ").append(it.getSets()).append("组x").append(it.getReps())
                    .append(it.getMuscleGroup().equals("有氧") ? "分钟" : "次").append("；"));
            sb.append("\n");
        });
        return sb.toString();
    }
}
