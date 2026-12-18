package com.fitness.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitness.ai.dto.ExerciseAnalysisResponse;
import com.fitness.ai.entity.ExerciseAnalysisConfig;
import com.fitness.ai.entity.ExerciseAnalysisResult;
import com.fitness.ai.mapper.ExerciseAnalysisResultMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class ExerciseAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(ExerciseAnalysisService.class);
    private static final long MAX_VIDEO_SIZE = 50 * 1024 * 1024;

    private final HttpClient analysisClient;
    private final String analysisServiceUrl;
    private final ExerciseAnalysisResultMapper resultMapper;
    private final ExerciseAnalysisConfigService configService;
    private final SysConfigService sysConfigService;
    private final ChatModel chatModel;
    private final ObjectMapper objectMapper;

    public ExerciseAnalysisService(
            @Value("${ai.exercise-service-url:http://localhost:8000}") String serviceUrl,
            ExerciseAnalysisResultMapper resultMapper, ExerciseAnalysisConfigService configService,
            SysConfigService sysConfigService, ChatModel chatModel, ObjectMapper objectMapper) {
        this.analysisClient = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
        this.analysisServiceUrl = serviceUrl;
        this.resultMapper = resultMapper;
        this.configService = configService;
        this.sysConfigService = sysConfigService;
        this.chatModel = chatModel;
        this.objectMapper = objectMapper;
    }

    public ExerciseAnalysisResponse analyze(Long userId, MultipartFile file, String exercise) {
        if (!sysConfigService.isExerciseAnalysisEnabled()) {
            throw new IllegalStateException("动作视频分析功能暂时关闭，请联系管理员开启后再试");
        }
        validate(file);
        ExerciseAnalysisConfig config = configService.enabledConfig(exercise);
        try {
            ExerciseAnalysisResponse response = callAnalysisService(file, configService.analysisPayload(config));
            response.setAdvice(generateAdvice(response));
            Long id = saveResult(userId, response);
            response.setId(id);
            return response;
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("视频分析服务暂时不可用，请稍后重试或改用手动记录", e);
        }
    }

    public List<ExerciseAnalysisResponse> list(Long userId) {
        return resultMapper.selectList(new LambdaQueryWrapper<ExerciseAnalysisResult>()
                        .eq(ExerciseAnalysisResult::getUserId, userId)
                        .orderByDesc(ExerciseAnalysisResult::getId)
                        .last("LIMIT 50")).stream()
                .map(this::fromEntity)
                .toList();
    }

    public List<Map<String, Object>> supportedExercises() {
        return configService.supportedExercises();
    }

    private ExerciseAnalysisResponse callAnalysisService(MultipartFile file, Map<String, Object> config) throws Exception {
        String boundary = "----MindMuscle" + UUID.randomUUID();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        writeText(output, "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"exercise\"\r\n\r\n"
                + config.get("exercise") + "\r\n");
        writeText(output, "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"config\"\r\n"
                + "Content-Type: application/json; charset=UTF-8\r\n\r\n"
                + objectMapper.writeValueAsString(config) + "\r\n");
        String filename = file.getOriginalFilename() == null ? "exercise.mp4"
                : file.getOriginalFilename().replaceAll("[\\r\\n\\\"]", "_");
        writeText(output, "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + filename + "\"\r\n"
                + "Content-Type: " + videoContentType(file) + "\r\n\r\n");
        output.write(file.getBytes());
        writeText(output, "\r\n--" + boundary + "--\r\n");
        HttpRequest request = HttpRequest.newBuilder(URI.create(analysisServiceUrl + "/analyze"))
                .timeout(Duration.ofSeconds(120))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(output.toByteArray()))
                .build();
        HttpResponse<String> response = analysisClient.send(
                request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() >= 400) {
            String detail = response.body();
            String message = detail;
            try {
                var detailNode = objectMapper.readTree(detail).path("detail");
                if (detailNode.isTextual()) message = detailNode.asText(message);
            } catch (Exception ignored) {
            }
            if (message == null || message.isBlank()) message = "视频分析失败，请检查视频内容后重试";
            throw new IllegalStateException(message);
        }
        return objectMapper.readValue(response.body(), ExerciseAnalysisResponse.class);
    }

    private void writeText(ByteArrayOutputStream output, String text) {
        output.writeBytes(text.getBytes(StandardCharsets.UTF_8));
    }

    private boolean hasVideoExtension(MultipartFile file) {
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.contains(".")) return false;
        String extension = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
        return Set.of("mp4", "mov", "m4v", "webm").contains(extension);
    }

    private String videoContentType(MultipartFile file) {
        return file.getContentType() == null || file.getContentType().isBlank()
                ? "application/octet-stream" : file.getContentType();
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("请选择训练视频");
        if (file.getSize() > MAX_VIDEO_SIZE) throw new IllegalArgumentException("视频不能超过 50MB");
        if ((file.getContentType() == null || !file.getContentType().startsWith("video/"))
                && !hasVideoExtension(file)) {
            throw new IllegalArgumentException("请上传 MP4、MOV、M4V 或 WebM 视频");
        }
    }

    private String generateAdvice(ExerciseAnalysisResponse response) {
        try {
            String resultJson = objectMapper.writeValueAsString(response);
            String prompt = """
                    你是一名健身教练。根据以下真实的视频动作分析结果，生成不超过180字的中文建议。
                    不得修改次数、评分和错误次数，不得编造未提供的指标。先指出主要问题，再给出两条可执行的改善建议。
                    如果没有明显错误，则给予鼓励并建议保持稳定训练。
                    """ + resultJson;
            String advice = chatModel.call(new Prompt(prompt)).getResult().getOutput().getText();
            return advice == null || advice.isBlank() ? "AI 建议暂时不可用，请参考上方基础分析结果。" : advice.trim();
        } catch (Exception e) {
            log.warn("生成动作分析建议失败", e);
            return "AI 建议暂时不可用，请参考上方基础分析结果。";
        }
    }

    private Long saveResult(Long userId, ExerciseAnalysisResponse response) {
        try {
            ExerciseAnalysisResult entity = new ExerciseAnalysisResult();
            entity.setUserId(userId);
            entity.setExercise(response.getExercise());
            entity.setTotalReps(response.getTotalReps());
            entity.setValidReps(response.getValidReps());
            entity.setScore(response.getScore());
            entity.setDurationSeconds(response.getDurationSeconds());
            entity.setFramesAnalyzed(response.getFramesAnalyzed());
            entity.setResultJson(objectMapper.writeValueAsString(response));
            entity.setAdvice(response.getAdvice());
            resultMapper.insert(entity);
            return entity.getId();
        } catch (Exception e) {
            throw new IllegalStateException("分析结果保存失败", e);
        }
    }

    private ExerciseAnalysisResponse fromEntity(ExerciseAnalysisResult entity) {
        try {
            ExerciseAnalysisResponse response = objectMapper.readValue(
                    entity.getResultJson(), ExerciseAnalysisResponse.class);
            response.setId(entity.getId());
            response.setAdvice(entity.getAdvice());
            return response;
        } catch (Exception e) {
            throw new IllegalStateException("历史分析结果读取失败", e);
        }
    }
}
