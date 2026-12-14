package com.fitness.ai.controller;

import com.fitness.ai.common.Result;
import com.fitness.ai.dto.CustomFoodRequest;
import com.fitness.ai.dto.FoodRecognitionResponse;
import com.fitness.ai.entity.FoodItem;
import com.fitness.ai.service.CustomFoodService;
import com.fitness.ai.service.FoodRecognitionService;
import com.fitness.ai.service.NutritionService;
import com.fitness.ai.util.UserContext;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

/** 食物库查询：供饮食记录选择食物 */
@RestController
@RequestMapping("/api/foods")
public class FoodController {

    private final NutritionService nutritionService;
    private final FoodRecognitionService foodRecognitionService;
    private final CustomFoodService customFoodService;

    public FoodController(NutritionService nutritionService, FoodRecognitionService foodRecognitionService,
                          CustomFoodService customFoodService) {
        this.nutritionService = nutritionService;
        this.foodRecognitionService = foodRecognitionService;
        this.customFoodService = customFoodService;
    }

    @GetMapping
    public Result<List<FoodItem>> list(@RequestParam(required = false) String keyword,
                                       @RequestParam(defaultValue = "100") int limit) {
        List<FoodItem> foods = new ArrayList<>(customFoodService.list(UserContext.getUserId()));
        foods.addAll(nutritionService.searchFoods(keyword, limit));
        return Result.ok(foods);
    }

    @PostMapping("/custom")
    public Result<FoodItem> createCustom(@Valid @RequestBody CustomFoodRequest request) {
        return Result.ok(customFoodService.create(UserContext.getUserId(), request));
    }

    @DeleteMapping("/custom/{id}")
    public Result<String> deleteCustom(@PathVariable Long id) {
        customFoodService.delete(UserContext.getUserId(), id);
        return Result.ok("已删除");
    }

    @PostMapping("/recognize")
    public Result<FoodRecognitionResponse> recognize(@RequestParam("file") MultipartFile file) {
        return Result.ok(foodRecognitionService.recognize(file));
    }
}
