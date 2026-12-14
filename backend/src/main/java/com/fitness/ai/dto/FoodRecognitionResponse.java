package com.fitness.ai.dto;

import com.fitness.ai.entity.FoodItem;

import java.util.List;

public record FoodRecognitionResponse(List<Item> foods) {

    public record Item(
            String recognizedName,
            Double estimatedGrams,
            Double confidence,
            String note,
            FoodItem matchedFood,
            Double caloriesPer100g,
            Double proteinPer100g,
            Double carbsPer100g,
            Double fatPer100g
    ) {
    }
}
