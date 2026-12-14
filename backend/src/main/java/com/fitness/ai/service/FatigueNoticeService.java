package com.fitness.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.ai.dto.FatigueResult;
import com.fitness.ai.entity.Notice;
import com.fitness.ai.entity.WorkoutItem;
import com.fitness.ai.entity.WorkoutPlan;
import com.fitness.ai.event.CheckinCompletedEvent;
import com.fitness.ai.mapper.StatsMapper;
import com.fitness.ai.mapper.WorkoutItemMapper;
import com.fitness.ai.mapper.WorkoutPlanMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 系统训练疲劳指数：
 * 以当天计划容量相对个人近期日均容量或当前计划训练日均值的比例估算负荷。
 * 指数 50 表示与基线持平，80 以上判定为高负荷。
 */
@Component
public class FatigueNoticeService {

    private static final Logger log = LoggerFactory.getLogger(FatigueNoticeService.class);
    private static final int HIGH_FATIGUE_SCORE = 80;

    private final WorkoutPlanMapper planMapper;
    private final WorkoutItemMapper itemMapper;
    private final StatsMapper statsMapper;
    private final NoticeService noticeService;

    public FatigueNoticeService(WorkoutPlanMapper planMapper,
                                WorkoutItemMapper itemMapper,
                                StatsMapper statsMapper,
                                NoticeService noticeService) {
        this.planMapper = planMapper;
        this.itemMapper = itemMapper;
        this.statsMapper = statsMapper;
        this.noticeService = noticeService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCheckinCompleted(CheckinCompletedEvent event) {
        try {
            evaluateAndNotify(event.userId(), event.date());
        } catch (Exception e) {
            log.warn("训练疲劳提醒生成失败 userId={}, date={}: {}",
                    event.userId(), event.date(), e.getMessage());
        }
    }

    public FatigueResult evaluateAndNotify(Long userId, LocalDate date) {
        WorkoutPlan plan = activePlan(userId, date);
        double plannedVolume = plan == null ? 0 : plannedVolume(plan, date);
        if (plannedVolume <= 0) {
            return new FatigueResult(0, "LOW", 0, 0, 0, "无训练安排", false);
        }

        double historicalBaseline = historicalBaseline(userId, date);
        double planBaseline = planAverageVolume(plan);
        double baseline = historicalBaseline > 0 ? historicalBaseline : planBaseline;
        String source = historicalBaseline > 0 ? "近 4 周日均训练容量" : "当前计划训练日均容量";
        if (baseline <= 0) {
            return new FatigueResult(50, "LOW", round1(plannedVolume), 0, 0, "暂无历史基线", false);
        }

        double ratio = plannedVolume / baseline;
        int score = (int) Math.round(Math.max(0, Math.min(100, 50 + (ratio - 1) * 100)));
        String level = score >= HIGH_FATIGUE_SCORE ? "HIGH" : score >= 60 ? "MEDIUM" : "LOW";
        boolean alertCreated = false;
        if (score >= HIGH_FATIGUE_SCORE && date.equals(LocalDate.now())) {
            String content = String.format(
                    "系统根据当前计划估算，今日训练容量约 %.0f，是%s（约 %.0f）的 %.0f%%。" +
                            "训练负荷偏高，建议适当减少组数或强度，并优先保证休息和恢复。",
                    plannedVolume, source, baseline, ratio * 100);
            Notice notice = noticeService.sendSystemNotice(
                    userId, "TRAINING", "今日训练负荷偏高", content, null,
                    "FATIGUE:" + userId + ":" + date);
            alertCreated = notice != null;
        }
        return new FatigueResult(score, level, round1(plannedVolume), round1(baseline),
                round1(ratio), source, alertCreated);
    }

    /** 只取 date 所属周的计划，其他周的计划不参与当天疲劳计算 */
    private WorkoutPlan activePlan(Long userId, LocalDate date) {
        LocalDate weekStart = date.with(java.time.DayOfWeek.MONDAY);
        return planMapper.selectOne(new LambdaQueryWrapper<WorkoutPlan>()
                .eq(WorkoutPlan::getUserId, userId)
                .eq(WorkoutPlan::getWeekStart, weekStart)
                .orderByDesc(WorkoutPlan::getId)
                .last("LIMIT 1"));
    }

    /** 当天计划容量：Σ 组数 × 次数 × 重量；自重动作按 1 计 */
    private double plannedVolume(WorkoutPlan plan, LocalDate date) {
        int dayOfWeek = date.getDayOfWeek().getValue();
        return itemMapper.selectList(new LambdaQueryWrapper<WorkoutItem>()
                        .eq(WorkoutItem::getPlanId, plan.getId())
                        .eq(WorkoutItem::getDayOfWeek, dayOfWeek))
                .stream()
                .mapToDouble(item -> (double) item.getSets() * item.getReps()
                        * Math.max(item.getWeightKg() == null ? 1 : item.getWeightKg(), 1))
                .sum();
    }

    /** 近 28 个有效训练日的平均实际容量 */
    private double historicalBaseline(Long userId, LocalDate date) {
        List<Double> volumes = statsMapper.dailyVolumes(userId, date.minusDays(28), date);
        return volumes.stream()
                .filter(java.util.Objects::nonNull)
                .filter(value -> value > 0)
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(0);
    }

    /** 无历史时，用当前计划各训练日的平均容量作为基线 */
    private double planAverageVolume(WorkoutPlan plan) {
        if (plan == null) {
            return 0;
        }
        List<WorkoutItem> items = itemMapper.selectList(new LambdaQueryWrapper<WorkoutItem>()
                .eq(WorkoutItem::getPlanId, plan.getId()));
        Map<Integer, Double> byDay = items.stream().collect(Collectors.groupingBy(
                WorkoutItem::getDayOfWeek,
                Collectors.summingDouble(item -> (double) item.getSets() * item.getReps()
                        * Math.max(item.getWeightKg() == null ? 1 : item.getWeightKg(), 1))));
        return byDay.values().stream().mapToDouble(Double::doubleValue).average().orElse(0);
    }

    private double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
