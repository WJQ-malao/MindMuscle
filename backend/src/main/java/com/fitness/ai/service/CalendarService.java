package com.fitness.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.ai.dto.CalendarMarks;
import com.fitness.ai.entity.WorkoutItem;
import com.fitness.ai.entity.WorkoutPlan;
import com.fitness.ai.mapper.DietRecordMapper;
import com.fitness.ai.mapper.WorkoutItemMapper;
import com.fitness.ai.mapper.WorkoutPlanMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
public class CalendarService {

    private final WorkoutPlanMapper planMapper;
    private final WorkoutItemMapper itemMapper;
    private final DietRecordMapper dietRecordMapper;

    public CalendarService(WorkoutPlanMapper planMapper, WorkoutItemMapper itemMapper,
                           DietRecordMapper dietRecordMapper) {
        this.planMapper = planMapper;
        this.itemMapper = itemMapper;
        this.dietRecordMapper = dietRecordMapper;
    }

    public CalendarMarks marks(Long userId, LocalDate start, LocalDate end) {
        return new CalendarMarks(trainingDates(userId, start, end), dietDates(userId, start, end));
    }

    private List<LocalDate> trainingDates(Long userId, LocalDate start, LocalDate end) {
        List<WorkoutPlan> plans = planMapper.selectList(new LambdaQueryWrapper<WorkoutPlan>()
                .eq(WorkoutPlan::getUserId, userId)
                .isNotNull(WorkoutPlan::getWeekStart)
                .ge(WorkoutPlan::getWeekStart, start.minusDays(6))
                .le(WorkoutPlan::getWeekStart, end));
        if (plans.isEmpty()) {
            return List.of();
        }
        List<Long> planIds = plans.stream().map(WorkoutPlan::getId).toList();
        var itemsByPlan = itemMapper.selectList(new LambdaQueryWrapper<WorkoutItem>()
                        .in(WorkoutItem::getPlanId, planIds))
                .stream().collect(Collectors.groupingBy(WorkoutItem::getPlanId));

        Set<LocalDate> dates = new TreeSet<>();
        for (WorkoutPlan plan : plans) {
            for (WorkoutItem item : itemsByPlan.getOrDefault(plan.getId(), List.of())) {
                LocalDate date = plan.getWeekStart().plusDays(item.getDayOfWeek() - 1L);
                if (!date.isBefore(start) && !date.isAfter(end)) {
                    dates.add(date);
                }
            }
        }
        return List.copyOf(dates);
    }

    private List<LocalDate> dietDates(Long userId, LocalDate start, LocalDate end) {
        Collection<LocalDate> dates = dietRecordMapper.distinctDates(userId, start, end);
        return dates.stream().sorted().toList();
    }
}
