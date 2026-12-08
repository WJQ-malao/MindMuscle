package com.fitness.ai.controller;

import com.fitness.ai.common.Result;
import com.fitness.ai.entity.FoodItem;
import com.fitness.ai.service.NutritionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 食物库查询：供饮食记录选择食物 */
@RestController
@RequestMapping("/api/foods")
public class FoodController {

    private final NutritionService nutritionService;

    public FoodController(NutritionService nutritionService) {
        this.nutritionService = nutritionService;
    }

    @GetMapping
    public Result<List<FoodItem>> list(@RequestParam(required = false) String keyword,
                                       @RequestParam(defaultValue = "100") int limit) {
        return Result.ok(nutritionService.searchFoods(keyword, limit));
    }
}
