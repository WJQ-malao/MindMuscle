package com.fitness.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.ai.dto.CustomFoodRequest;
import com.fitness.ai.entity.CustomFood;
import com.fitness.ai.entity.FoodItem;
import com.fitness.ai.mapper.CustomFoodMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CustomFoodService {

    private final CustomFoodMapper customFoodMapper;

    public CustomFoodService(CustomFoodMapper customFoodMapper) {
        this.customFoodMapper = customFoodMapper;
    }

    public List<FoodItem> list(Long userId) {
        return customFoodMapper.selectList(new LambdaQueryWrapper<CustomFood>()
                        .eq(CustomFood::getUserId, userId)
                        .orderByAsc(CustomFood::getName))
                .stream().map(this::toFoodItem).toList();
    }

    public FoodItem create(Long userId, CustomFoodRequest request) {
        CustomFood food = new CustomFood();
        food.setUserId(userId);
        food.setName(request.name().trim());
        food.setIcon(request.icon() == null || request.icon().isBlank() ? "🍽️" : request.icon().trim());
        food.setCaloriesPer100g(request.caloriesPer100g());
        food.setProteinPer100g(request.proteinPer100g());
        food.setCarbsPer100g(request.carbsPer100g());
        food.setFatPer100g(request.fatPer100g());
        try {
            customFoodMapper.insert(food);
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("该自定义食物已存在");
        }
        return toFoodItem(food);
    }

    public FoodItem getOwned(Long userId, Long id) {
        CustomFood food = customFoodMapper.selectOne(new LambdaQueryWrapper<CustomFood>()
                .eq(CustomFood::getUserId, userId)
                .eq(CustomFood::getId, id));
        if (food == null) throw new IllegalArgumentException("自定义食物不存在或无权使用");
        return toFoodItem(food);
    }

    public void delete(Long userId, Long id) {
        int deleted = customFoodMapper.delete(new LambdaQueryWrapper<CustomFood>()
                .eq(CustomFood::getUserId, userId)
                .eq(CustomFood::getId, id));
        if (deleted == 0) throw new IllegalArgumentException("自定义食物不存在或无权删除");
    }

    private FoodItem toFoodItem(CustomFood food) {
        FoodItem item = new FoodItem();
        item.setId(food.getId());
        item.setName(food.getName());
        item.setCategory("自定义");
        item.setIcon(food.getIcon());
        item.setCaloriesPer100g(food.getCaloriesPer100g());
        item.setProteinPer100g(food.getProteinPer100g());
        item.setCarbsPer100g(food.getCarbsPer100g());
        item.setFatPer100g(food.getFatPer100g());
        item.setDataSource("个人自定义");
        item.setCustom(true);
        return item;
    }
}
