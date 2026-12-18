package com.fitness.ai.controller;

import com.fitness.ai.common.Result;
import com.fitness.ai.dto.ExerciseAnalysisConfigRequest;
import com.fitness.ai.entity.ExerciseAnalysisConfig;
import com.fitness.ai.security.RequireRole;
import com.fitness.ai.service.ExerciseAnalysisConfigService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/exercise-analysis-configs")
@RequireRole("ADMIN")
public class AdminExerciseAnalysisConfigController {

    private final ExerciseAnalysisConfigService configService;

    public AdminExerciseAnalysisConfigController(ExerciseAnalysisConfigService configService) {
        this.configService = configService;
    }

    @GetMapping
    public Result<List<ExerciseAnalysisConfig>> list() {
        return Result.ok(configService.listAll());
    }

    @PostMapping("/exercises/{exerciseId}")
    public Result<ExerciseAnalysisConfig> create(@PathVariable Long exerciseId,
                                                 @Valid @RequestBody ExerciseAnalysisConfigRequest request) {
        return Result.ok(configService.createManual(exerciseId, request));
    }

    @PostMapping("/exercises/{exerciseId}/generate")
    public Result<ExerciseAnalysisConfig> generate(@PathVariable Long exerciseId) {
        return Result.ok(configService.generateDraft(exerciseId));
    }

    @PutMapping("/{id}")
    public Result<ExerciseAnalysisConfig> update(@PathVariable Long id,
                                                 @Valid @RequestBody ExerciseAnalysisConfigRequest request) {
        return Result.ok(configService.update(id, request));
    }
}
