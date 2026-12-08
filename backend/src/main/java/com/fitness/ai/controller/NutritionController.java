package com.fitness.ai.controller;

import com.fitness.ai.common.Result;
import com.fitness.ai.dto.CalorieBudgetResponse;
import com.fitness.ai.dto.DailyNutritionResponse;
import com.fitness.ai.dto.NutritionGoalRequest;
import com.fitness.ai.entity.NutritionGoal;
import com.fitness.ai.service.NutritionService;
import com.fitness.ai.util.UserContext;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/nutrition")
public class NutritionController {

    private final NutritionService nutritionService;

    public NutritionController(NutritionService nutritionService) {
        this.nutritionService = nutritionService;
    }

    @GetMapping("/daily")
    public Result<DailyNutritionResponse> daily(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.ok(nutritionService.daily(UserContext.getUserId(), date));
    }

    @GetMapping("/goal")
    public Result<NutritionGoal> goal() {
        return Result.ok(nutritionService.getGoal(UserContext.getUserId()));
    }

    @PutMapping("/goal")
    public Result<NutritionGoal> saveGoal(@Valid @RequestBody NutritionGoalRequest request) {
        return Result.ok(nutritionService.saveGoal(UserContext.getUserId(), request));
    }

    @GetMapping("/budget")
    public Result<CalorieBudgetResponse> budget(@RequestParam(required = false) String goalType) {
        return Result.ok(nutritionService.calculateBudget(UserContext.getUserId(), goalType));
    }
}
