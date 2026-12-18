package com.fitness.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitness.ai.dto.FoodRecognitionResponse;
import com.fitness.ai.entity.FoodItem;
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
public class FoodRecognitionService {

    private static final long MAX_IMAGE_SIZE = 8 * 1024 * 1024;
    private static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private static final String RECOGNITION_PROMPT = """
            识别图片中的食物，仅返回合法 JSON，不要 Markdown 代码块或额外解释。
            格式：{"foods":[{"name":"食物名称","estimatedGrams":100,"confidence":0.8,
            "caloriesPer100g":100,"proteinPer100g":10,"carbsPer100g":10,"fatPer100g":5,"note":"简短说明"}]}
            最多返回 5 种食物。estimatedGrams 为根据画面估算的可食部克数，范围 1-2000；
            confidence 范围 0-1；营养值均为每 100 克可食部的估算值。
            无法确定时降低 confidence 并在 note 中说明，不要编造精确保留位数。
            如果不是食物图片或无法识别，返回 {"foods":[]}。
            """;

    private final ChatModel chatModel;
    private final NutritionService nutritionService;
    private final ObjectMapper objectMapper;
    private final SysConfigService sysConfigService;

    public FoodRecognitionService(ChatModel chatModel, NutritionService nutritionService,
                                  ObjectMapper objectMapper, SysConfigService sysConfigService) {
        this.chatModel = chatModel;
        this.nutritionService = nutritionService;
        this.objectMapper = objectMapper;
        this.sysConfigService = sysConfigService;
    }

    public FoodRecognitionResponse recognize(MultipartFile file) {
        if (!sysConfigService.isFoodRecognitionEnabled()) {
            throw new IllegalStateException("食物识别功能暂时关闭，请联系管理员开启后再试");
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
            List<FoodRecognitionResponse.Item> foods = new ArrayList<>();
            for (JsonNode node : root.path("foods")) {
                if (foods.size() >= 5) break;
                String name = node.path("name").asText("").trim();
                if (name.isEmpty()) continue;
                FoodItem matched = findBestMatch(name);
                foods.add(new FoodRecognitionResponse.Item(
                        name,
                        boundedDouble(node, "estimatedGrams", 100, 1, 2000),
                        boundedDouble(node, "confidence", 0, 0, 1),
                        node.path("note").asText("营养与份量均为估算，请确认后使用"),
                        matched,
                        nonNegative(node, "caloriesPer100g"),
                        nonNegative(node, "proteinPer100g"),
                        nonNegative(node, "carbsPer100g"),
                        nonNegative(node, "fatPer100g")
                ));
            }
            return new FoodRecognitionResponse(foods);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("食物图片识别失败，请换一张清晰的图片重试", e);
        }
    }

    private FoodItem findBestMatch(String recognizedName) {
        List<FoodItem> candidates = nutritionService.searchFoods(recognizedName, 10);
        for (FoodItem candidate : candidates) {
            if (candidate.getName().equalsIgnoreCase(recognizedName)) return candidate;
        }
        return candidates.isEmpty() ? null : candidates.get(0);
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("请选择食物图片");
        if (file.getSize() > MAX_IMAGE_SIZE) throw new IllegalArgumentException("压缩后的图片不能超过 8MB");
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

    private double boundedDouble(JsonNode node, String field, double fallback, double min, double max) {
        double value = node.path(field).isNumber() ? node.path(field).asDouble() : fallback;
        return Math.max(min, Math.min(max, value));
    }

    private Double nonNegative(JsonNode node, String field) {
        if (!node.path(field).isNumber()) return null;
        return Math.max(0, node.path(field).asDouble());
    }
}
