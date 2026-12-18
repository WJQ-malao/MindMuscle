package com.fitness.ai.controller;

import com.fitness.ai.common.Result;
import com.fitness.ai.dto.ExerciseAnalysisResponse;
import com.fitness.ai.service.ExerciseAnalysisService;
import com.fitness.ai.util.UserContext;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/exercise-analysis")
public class ExerciseAnalysisController {

    private final ExerciseAnalysisService analysisService;

    public ExerciseAnalysisController(ExerciseAnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<ExerciseAnalysisResponse> analyze(@RequestParam("file") MultipartFile file,
                                                    @RequestParam("exercise") String exercise) {
        return Result.ok(analysisService.analyze(UserContext.getUserId(), file, exercise));
    }

    @GetMapping
    public Result<List<ExerciseAnalysisResponse>> list() {
        return Result.ok(analysisService.list(UserContext.getUserId()));
    }

    @GetMapping("/supported")
    public Result<List<Map<String, Object>>> supported() {
        return Result.ok(analysisService.supportedExercises());
    }
}
