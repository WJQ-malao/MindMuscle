package com.fitness.ai.controller;

import com.fitness.ai.common.Result;
import com.fitness.ai.dto.DietRecordRequest;
import com.fitness.ai.entity.DietRecord;
import com.fitness.ai.service.NutritionService;
import com.fitness.ai.util.UserContext;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/diets")
public class DietController {

    private final NutritionService nutritionService;

    public DietController(NutritionService nutritionService) {
        this.nutritionService = nutritionService;
    }

    @PostMapping
    public Result<DietRecord> add(@Valid @RequestBody DietRecordRequest request) {
        return Result.ok(nutritionService.addRecord(UserContext.getUserId(), request));
    }

    @GetMapping
    public Result<List<DietRecord>> list(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.ok(nutritionService.listRecords(UserContext.getUserId(), date));
    }

    @DeleteMapping("/{id}")
    public Result<String> delete(@PathVariable Long id) {
        nutritionService.deleteRecord(UserContext.getUserId(), id);
        return Result.ok("已删除");
    }
}
