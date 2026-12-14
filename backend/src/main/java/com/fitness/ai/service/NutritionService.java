package com.fitness.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.ai.dto.CalorieBudgetResponse;
import com.fitness.ai.dto.CustomFoodRequest;
import com.fitness.ai.dto.DailyNutritionResponse;
import com.fitness.ai.dto.DietRecordRequest;
import com.fitness.ai.dto.NutritionGoalRequest;
import com.fitness.ai.dto.NutritionSummary;
import com.fitness.ai.entity.BodyMetric;
import com.fitness.ai.entity.DietRecord;
import com.fitness.ai.entity.FoodItem;
import com.fitness.ai.entity.NutritionGoal;
import com.fitness.ai.entity.User;
import com.fitness.ai.mapper.DietRecordMapper;
import com.fitness.ai.mapper.FoodItemMapper;
import com.fitness.ai.mapper.NutritionGoalMapper;
import com.fitness.ai.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class NutritionService {

    public static final Set<String> MEAL_TYPES = Set.of("BREAKFAST", "LUNCH", "DINNER", "SNACK");
    public static final Set<String> GOAL_TYPES = Set.of("LOSE_FAT", "MAINTAIN", "MUSCLE_GAIN");

    private static final Map<String, Double> ACTIVITY_FACTORS = Map.of(
            "SEDENTARY", 1.2,
            "LIGHT", 1.375,
            "MODERATE", 1.55,
            "HIGH", 1.725,
            "VERY_HIGH", 1.9
    );

    private final FoodItemMapper foodItemMapper;
    private final DietRecordMapper dietRecordMapper;
    private final NutritionGoalMapper nutritionGoalMapper;
    private final UserMapper userMapper;
    private final BodyMetricService bodyMetricService;
    private final CustomFoodService customFoodService;

    public NutritionService(FoodItemMapper foodItemMapper,
                            DietRecordMapper dietRecordMapper,
                            NutritionGoalMapper nutritionGoalMapper,
                            UserMapper userMapper,
                            BodyMetricService bodyMetricService,
                            CustomFoodService customFoodService) {
        this.foodItemMapper = foodItemMapper;
        this.dietRecordMapper = dietRecordMapper;
        this.nutritionGoalMapper = nutritionGoalMapper;
        this.userMapper = userMapper;
        this.bodyMetricService = bodyMetricService;
        this.customFoodService = customFoodService;
    }

    public List<FoodItem> searchFoods(String keyword, int limit) {
        LambdaQueryWrapper<FoodItem> wrapper = new LambdaQueryWrapper<FoodItem>()
                .eq(FoodItem::getEnabled, 1);
        if (keyword != null && !keyword.isBlank()) {
            wrapper.like(FoodItem::getName, keyword.trim());
        }
        wrapper.orderByAsc(FoodItem::getCategory)
                .orderByAsc(FoodItem::getName)
                .last("LIMIT " + Math.max(1, Math.min(limit, 100)));
        return foodItemMapper.selectList(wrapper);
    }

    @Transactional
    public DietRecord addRecord(Long userId, DietRecordRequest request) {
        FoodItem food;
        if (Boolean.TRUE.equals(request.custom())) {
            if (request.foodId() != null) {
                food = customFoodService.getOwned(userId, request.foodId());
            } else {
                food = oneOffFood(request.customFood());
            }
        } else {
            if (request.foodId() == null) throw new IllegalArgumentException("食物不能为空");
            food = foodItemMapper.selectById(request.foodId());
            if (food == null || !Integer.valueOf(1).equals(food.getEnabled())) {
                throw new IllegalArgumentException("食物不存在或已停用");
            }
        }
        String mealType = normalizeMealType(request.mealType());
        double grams = request.amountGrams();
        double ratio = grams / 100.0;

        DietRecord record = new DietRecord();
        record.setUserId(userId);
        record.setRecordDate(request.recordDate() == null ? LocalDate.now() : request.recordDate());
        record.setMealType(mealType);
        record.setFoodId(Boolean.TRUE.equals(request.custom()) ? null : food.getId());
        record.setFoodName(food.getName());
        record.setAmountGrams(round1(grams));
        record.setCalories(round1(food.getCaloriesPer100g() * ratio));
        record.setProteinG(round1(food.getProteinPer100g() * ratio));
        record.setCarbsG(round1(food.getCarbsPer100g() * ratio));
        record.setFatG(round1(food.getFatPer100g() * ratio));
        dietRecordMapper.insert(record);
        return record;
    }

    private FoodItem oneOffFood(CustomFoodRequest request) {
        if (request == null) throw new IllegalArgumentException("自定义食物信息不能为空");
        FoodItem food = new FoodItem();
        food.setName(request.name().trim());
        food.setCaloriesPer100g(request.caloriesPer100g());
        food.setProteinPer100g(request.proteinPer100g());
        food.setCarbsPer100g(request.carbsPer100g());
        food.setFatPer100g(request.fatPer100g());
        return food;
    }

    public List<DietRecord> listRecords(Long userId, LocalDate date) {
        LocalDate day = date == null ? LocalDate.now() : date;
        return dietRecordMapper.selectList(new LambdaQueryWrapper<DietRecord>()
                .eq(DietRecord::getUserId, userId)
                .eq(DietRecord::getRecordDate, day)
                .orderByAsc(DietRecord::getId));
    }

    public void deleteRecord(Long userId, Long id) {
        int deleted = dietRecordMapper.delete(new LambdaQueryWrapper<DietRecord>()
                .eq(DietRecord::getId, id)
                .eq(DietRecord::getUserId, userId));
        if (deleted == 0) {
            throw new IllegalArgumentException("饮食记录不存在或无权操作");
        }
    }

    /** 今天正在使用的目标 */
    public NutritionGoal getGoal(Long userId) {
        return getGoal(userId, LocalDate.now());
    }

    /** 指定日期正在使用的目标：取生效日期不晚于该日的最新版本 */
    public NutritionGoal getGoal(Long userId, LocalDate date) {
        return nutritionGoalMapper.selectOne(new LambdaQueryWrapper<NutritionGoal>()
                .eq(NutritionGoal::getUserId, userId)
                .le(NutritionGoal::getEffectiveDate, date)
                .orderByDesc(NutritionGoal::getEffectiveDate)
                .orderByDesc(NutritionGoal::getId)
                .last("LIMIT 1"));
    }

    @Transactional
    public NutritionGoal saveGoal(Long userId, NutritionGoalRequest request) {
        String goalType = normalizeGoalType(request.goalType());
        LocalDate today = LocalDate.now();
        // 同一天重复修改只更新当天版本，历史版本保持不动
        NutritionGoal goal = nutritionGoalMapper.selectOne(new LambdaQueryWrapper<NutritionGoal>()
                .eq(NutritionGoal::getUserId, userId)
                .eq(NutritionGoal::getEffectiveDate, today)
                .last("LIMIT 1"));
        if (goal == null) {
            goal = new NutritionGoal();
            goal.setUserId(userId);
            goal.setEffectiveDate(today);
        }
        goal.setGoalType(goalType);
        goal.setCalorieTarget(round1(request.calorieTarget()));
        goal.setProteinTarget(round1(request.proteinTarget()));
        goal.setCarbsTarget(round1(request.carbsTarget()));
        goal.setFatTarget(round1(request.fatTarget()));
        if (goal.getId() == null) {
            nutritionGoalMapper.insert(goal);
        } else {
            nutritionGoalMapper.updateById(goal);
        }
        return goal;
    }

    public DailyNutritionResponse daily(Long userId, LocalDate date) {
        LocalDate day = date == null ? LocalDate.now() : date;
        List<DietRecord> records = listRecords(userId, day);
        NutritionSummary totals = sum(records);
        NutritionGoal goal = getGoal(userId, day);
        NutritionSummary remaining = goal == null ? null : new NutritionSummary(
                round1(goal.getCalorieTarget() - totals.calories()),
                round1(goal.getProteinTarget() - totals.protein()),
                round1(goal.getCarbsTarget() - totals.carbs()),
                round1(goal.getFatTarget() - totals.fat())
        );
        return new DailyNutritionResponse(day, records, totals, goal, remaining);
    }

    /**
     * 基于 Mifflin-St Jeor 公式和活动系数做确定性热量估算。
     * 蛋白质、脂肪、碳水目标按目标类型拆分，结果仅用于日常记录参考。
     */
    public CalorieBudgetResponse calculateBudget(Long userId, String requestedGoalType) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        BodyMetric latest = bodyMetricService.latest(userId);
        if (latest == null) {
            throw new IllegalStateException("请先在身体数据中记录体重");
        }
        if (user.getHeightCm() == null) {
            throw new IllegalStateException("请先完善身高资料");
        }
        if (user.getBirthDate() == null || user.getGender() == null) {
            throw new IllegalStateException("请先完善性别和出生日期资料");
        }
        if (user.getActivityLevel() == null || !ACTIVITY_FACTORS.containsKey(user.getActivityLevel())) {
            throw new IllegalStateException("请先选择日常活动量");
        }
        int age = Period.between(user.getBirthDate(), LocalDate.now()).getYears();
        if (age < 10 || age > 100) {
            throw new IllegalArgumentException("出生日期不合理，请检查");
        }
        double weight = latest.getWeightKg();
        double height = user.getHeightCm();
        double bmr = 10 * weight + 6.25 * height - 5 * age
                + ("MALE".equals(user.getGender()) ? 5 : -161);
        double tdee = bmr * ACTIVITY_FACTORS.get(user.getActivityLevel());

        NutritionGoal currentGoal = getGoal(userId);
        String goalType = requestedGoalType == null || requestedGoalType.isBlank()
                ? (currentGoal == null ? "MAINTAIN" : currentGoal.getGoalType())
                : normalizeGoalType(requestedGoalType);        double calorieTarget = switch (goalType) {
            case "LOSE_FAT" -> tdee - 300;
            case "MUSCLE_GAIN" -> tdee + 300;
            default -> tdee;
        };
        if ("LOSE_FAT".equals(goalType)) {
            calorieTarget = Math.max(calorieTarget, "MALE".equals(user.getGender()) ? 1500 : 1200);
        }
        double proteinPerKg = switch (goalType) {
            case "LOSE_FAT" -> 1.6;
            case "MUSCLE_GAIN" -> 1.8;
            default -> 1.4;
        };
        double proteinTarget = weight * proteinPerKg;
        double fatTarget = calorieTarget * 0.25 / 9;
        double carbsTarget = Math.max(0, (calorieTarget - proteinTarget * 4 - fatTarget * 9) / 4);

        return new CalorieBudgetResponse(
                round1(bmr),
                round1(tdee),
                goalType,
                round1(calorieTarget),
                round1(proteinTarget),
                round1(carbsTarget),
                round1(fatTarget),
                round1(weight),
                round1(height),
                age,
                user.getActivityLevel(),
                "Mifflin-St Jeor",
                "根据最近体重和活动量估算，仅用于日常记录参考；特殊健康状况请咨询专业人士。"
        );
    }

    /** 供 AI 工具使用的每日营养文本摘要 */
    public String summarizeDaily(Long userId, LocalDate date) {
        DailyNutritionResponse daily = daily(userId, date);
        StringBuilder sb = new StringBuilder();
        sb.append(daily.date()).append("：已记录 ").append(daily.records().size()).append(" 项饮食，")
                .append(String.format("摄入 %.1f kcal、蛋白质 %.1fg、碳水 %.1fg、脂肪 %.1fg。",
                        daily.totals().calories(), daily.totals().protein(),
                        daily.totals().carbs(), daily.totals().fat()));
        if (daily.goal() == null) {
            sb.append("尚未设置每日营养目标。");
        } else {
            sb.append(String.format("目标 %.1f kcal；剩余 %.1f kcal、蛋白质 %.1fg、碳水 %.1fg、脂肪 %.1fg。",
                    daily.goal().getCalorieTarget(),
                    daily.remaining().calories(), daily.remaining().protein(),
                    daily.remaining().carbs(), daily.remaining().fat()));
        }
        return sb.toString();
    }

    private NutritionSummary sum(List<DietRecord> records) {
        double calories = 0;
        double protein = 0;
        double carbs = 0;
        double fat = 0;
        for (DietRecord record : records) {
            calories += record.getCalories();
            protein += record.getProteinG();
            carbs += record.getCarbsG();
            fat += record.getFatG();
        }
        return new NutritionSummary(round1(calories), round1(protein), round1(carbs), round1(fat));
    }

    private String normalizeMealType(String mealType) {
        String normalized = mealType == null ? "" : mealType.trim().toUpperCase();
        if (!MEAL_TYPES.contains(normalized)) {
            throw new IllegalArgumentException("餐次应为 BREAKFAST/LUNCH/DINNER/SNACK");
        }
        return normalized;
    }

    private String normalizeGoalType(String goalType) {
        String normalized = goalType == null ? "" : goalType.trim().toUpperCase();
        if (!GOAL_TYPES.contains(normalized)) {
            throw new IllegalArgumentException("目标类型应为 LOSE_FAT/MAINTAIN/MUSCLE_GAIN");
        }
        return normalized;
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
