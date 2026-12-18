package com.fitness.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitness.ai.dto.ExerciseRecognitionResponse;
import com.fitness.ai.entity.ExerciseLib;
import com.fitness.ai.mapper.ExerciseLibMapper;
import org.springframework.ai.content.Media;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeType;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
public class ExerciseRecognitionService {

    private static final long MAX_IMAGE_SIZE = 8 * 1024 * 1024;
    private static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private static final Set<String> MUSCLE_GROUPS = Set.of("胸", "背", "腿", "肩", "手臂", "核心", "有氧");
    private static final Set<String> EQUIPMENTS = Set.of("杠铃", "哑铃", "器械", "自重", "有氧");
    private static final String RECOGNITION_PROMPT = """
            识别图片中的健身动作或健身器械，仅返回合法 JSON，不要 Markdown 代码块或额外解释。
            格式：{"name":"动作名称","muscleGroup":"胸/背/腿/肩/手臂/核心/有氧","equipment":"杠铃/哑铃/器械/自重/有氧","confidence":0.8,"note":"简短说明","alternatives":["相近动作名"]}
            规则：
            1. 如果图片是人在做健身动作，name 填标准动作名称（如：杠铃卧推、深蹲、引体向上）。
            2. 如果图片是健身器械，name 填使用该器械的推荐动作名称（如：坐姿推胸机 -> 坐姿推胸），并在 note 中说明器械名称。
            3. muscleGroup 只能从 胸/背/腿/肩/手臂/核心/有氧 中选一个；equipment 只能从 杠铃/哑铃/器械/自重/有氧 中选一个。
            4. confidence 范围 0-1；无法确定时降低 confidence 并在 note 说明，不要编造。
            5. 如果图片不是健身动作或健身器械，返回 {"name":"","muscleGroup":"","equipment":"","confidence":0,"note":"未识别到健身动作或器械","alternatives":[]}。
            """;

    private final ChatModel chatModel;
    private final ExerciseLibMapper exerciseLibMapper;
    private final ObjectMapper objectMapper;
    private final SysConfigService sysConfigService;

    public ExerciseRecognitionService(ChatModel chatModel, ExerciseLibMapper exerciseLibMapper,
                                      ObjectMapper objectMapper, SysConfigService sysConfigService) {
        this.chatModel = chatModel;
        this.exerciseLibMapper = exerciseLibMapper;
        this.objectMapper = objectMapper;
        this.sysConfigService = sysConfigService;
    }

    public ExerciseRecognitionResponse recognize(MultipartFile file) {
        if (!sysConfigService.isExerciseAnalysisEnabled()) {
            throw new IllegalStateException("动作识别功能暂时关闭，请联系管理员开启后再试");
        }
        validate(file);
        try {
            ByteArrayResource image = new ByteArrayResource(file.getBytes());
            MimeType mimeType = MimeType.valueOf(file.getContentType());
            UserMessage message = UserMessage.builder()
                    .text(RECOGNITION_PROMPT)
                    .media(new Media(mimeType, image))
                    .build();
            String content = chatModel.call(new Prompt(message)).getResult().getOutput().getText();
            JsonNode root = objectMapper.readTree(stripCodeFence(content));
            String name = root.path("name").asText("").trim();
            String muscleGroup = root.path("muscleGroup").asText("").trim();
            if (muscleGroup.isEmpty() || !MUSCLE_GROUPS.contains(muscleGroup)) {
                muscleGroup = "";
            }
            String equipment = root.path("equipment").asText("").trim();
            if (equipment.isEmpty() || !EQUIPMENTS.contains(equipment)) {
                equipment = "";
            }
            double confidence = Math.max(0, Math.min(1, root.path("confidence").asDouble(0)));
            String note = root.path("note").asText("");
            List<String> alternatives = new ArrayList<>();
            for (JsonNode alt : root.path("alternatives")) {
                String text = alt.asText("").trim();
                if (!text.isEmpty() && alternatives.size() < 5) {
                    alternatives.add(text);
                }
            }
            ExerciseLib matched = name.isEmpty() ? null : findBestMatch(name);
            return new ExerciseRecognitionResponse(
                    name, muscleGroup, equipment, confidence, note, matched, alternatives);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("动作图片识别失败，请换一张清晰的图片重试", e);
        }
    }

    private ExerciseLib findBestMatch(String name) {
        List<ExerciseLib> candidates = exerciseLibMapper.selectList(new LambdaQueryWrapper<ExerciseLib>()
                .like(ExerciseLib::getName, name)
                .or()
                .like(ExerciseLib::getName, name.isEmpty() ? name : name.substring(0, Math.min(2, name.length())))
                .last("LIMIT 10"));
        return candidates.stream()
                .filter(c -> c.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElse(candidates.isEmpty() ? null : candidates.get(0));
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("请选择图片");
        if (file.getSize() > MAX_IMAGE_SIZE) throw new IllegalArgumentException("图片不能超过 8MB");
        if (file.getContentType() == null || !ALLOWED_TYPES.contains(file.getContentType())) {
            throw new IllegalArgumentException("仅支持 JPG、PNG、WebP 图片");
        }
    }

    private String stripCodeFence(String content) {
        String text = content == null ? "" : content.trim();
        if (text.startsWith("```")) {
            int firstLineEnd = text.indexOf('\n');
            int end = text.lastIndexOf("```");
            if (firstLineEnd > 0 && end > firstLineEnd) text = text.substring(firstLineEnd + 1, end).trim();
        }
        return text;
    }
}
