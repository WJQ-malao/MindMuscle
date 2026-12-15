package com.fitness.ai.dto;

import com.fitness.ai.entity.ExerciseLib;

import java.util.List;

public record ExerciseRecognitionResponse(
        String name,
        String muscleGroup,
        String equipment,
        Double confidence,
        String note,
        ExerciseLib matchedExercise,
        List<String> alternatives
) {
}
