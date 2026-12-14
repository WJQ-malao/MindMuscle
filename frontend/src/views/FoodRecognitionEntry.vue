<template>
  <span class="recognition-entry">
    <el-button type="primary" class="recognize-btn" :loading="false" @click="imageInput?.click()">
      <el-icon><Camera /></el-icon><span>AI 拍照识别</span>
    </el-button>
    <input ref="imageInput" type="file" accept="image/jpeg,image/png,image/webp"
           class="image-input" @change="onImageSelected" />

    <el-dialog v-model="progressVisible" title="AI 正在分析" width="420px" class="progress-dialog"
               append-to-body :show-close="false" :close-on-click-modal="false" :close-on-press-escape="false">
      <div class="progress-food-icon">🍽️</div>
      <div v-for="(step, index) in steps" :key="step" class="progress-step"
           :class="{ active: index === recognitionStep, done: index < recognitionStep }">
        <span class="step-dot">{{ index < recognitionStep ? '✓' : index + 1 }}</span>
        <span>{{ step }}</span>
      </div>
      <div class="progress-note">分析需要一些时间，请稍候，完成后会自动展示结果。</div>
    </el-dialog>

    <el-dialog v-model="recognitionVisible" title="AI 食物识别" width="620px"
               class="recognition-dialog" append-to-body @close="clearRecognition">
      <img v-if="previewUrl" :src="previewUrl" class="recognition-preview" alt="待识别食物" />
      <div class="recognition-tip">识别与份量均为 AI 估算，请确认后再加入；未匹配食物只保存到本次饮食，不进入个人食物库。</div>
      <el-form v-if="showMealSelector" inline class="meal-selector">
        <el-form-item label="保存餐次">
          <el-select v-model="selectedMeal" style="width: 140px">
            <el-option label="早餐" value="BREAKFAST" /><el-option label="午餐" value="LUNCH" />
            <el-option label="晚餐" value="DINNER" /><el-option label="加餐" value="SNACK" />
          </el-select>
        </el-form-item>
      </el-form>
      <div v-for="(item, index) in recognitionFoods" :key="index" class="recognition-item">
        <div class="recognition-item-head">
          <div><b>{{ item.recognizedName }}</b><span class="confidence">置信度 {{ Math.round(item.confidence * 100) }}%</span></div>
          <el-tag v-if="item.matchedFood" type="success">已匹配：{{ item.matchedFood.name }}</el-tag>
          <el-tag v-else type="warning">食物库暂无匹配</el-tag>
        </div>
        <div class="recognition-controls">
          <span>估计重量</span>
          <el-input-number v-model="item.estimatedGrams" :min="1" :max="2000" :precision="0" size="small" /><span>g</span>
        </div>
        <div v-if="item.matchedFood" class="recognition-nutrition">
          每100g：{{ item.matchedFood.caloriesPer100g }} kcal · 蛋白 {{ item.matchedFood.proteinPer100g }}g
          · 碳水 {{ item.matchedFood.carbsPer100g }}g · 脂肪 {{ item.matchedFood.fatPer100g }}g
        </div>
        <div v-else class="recognition-nutrition">
          AI 估算每100g：{{ item.caloriesPer100g ?? '未知' }} kcal · 蛋白 {{ item.proteinPer100g ?? '未知' }}g
          · 碳水 {{ item.carbsPer100g ?? '未知' }}g · 脂肪 {{ item.fatPer100g ?? '未知' }}g
        </div>
        <div class="recognition-note">{{ item.note }}</div>
        <el-button type="primary" size="small" @click="confirm(item)">确认并加入已选</el-button>
      </div>
      <el-empty v-if="!recognitionFoods.length" :image-size="60" description="没有识别出食物，请换一张清晰图片" />
    </el-dialog>
  </span>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { foodApi, type FoodRecognitionItem } from '../api'

const props = withDefaults(defineProps<{ mealType?: string; showMealSelector?: boolean }>(), {
  mealType: 'BREAKFAST', showMealSelector: false,
})
const emit = defineEmits<{
  (e: 'confirm', item: FoodRecognitionItem, mealType: string): void
}>()

const steps = ['正在读取并优化图片', '正在识别图片中的食物', '正在计算热量与营养参考', '正在整理识别结果']
const imageInput = ref<HTMLInputElement>()
const progressVisible = ref(false)
const recognitionStep = ref(0)
const recognitionVisible = ref(false)
const recognitionFoods = ref<FoodRecognitionItem[]>([])
const previewUrl = ref('')
const selectedMeal = ref(props.mealType)
let progressTimer: number | undefined

function open() {
  imageInput.value?.click()
}

async function onImageSelected(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  if (file.size > 20 * 1024 * 1024) {
    ElMessage.warning('原始图片不能超过 20MB')
    input.value = ''
    return
  }
  recognitionStep.value = 0
  progressVisible.value = true
  progressTimer = window.setInterval(() => {
    if (recognitionStep.value < steps.length - 1) recognitionStep.value++
  }, 1800)
  try {
    const compressed = await compressImage(file)
    recognitionStep.value = Math.max(recognitionStep.value, 1)
    previewUrl.value = URL.createObjectURL(compressed)
    selectedMeal.value = props.mealType
    const res: any = await foodApi.recognize(compressed)
    recognitionStep.value = steps.length - 1
    recognitionFoods.value = res.data?.foods ?? []
    recognitionVisible.value = true
  } catch (e) {
    console.error(e)
  } finally {
    if (progressTimer) window.clearInterval(progressTimer)
    progressTimer = undefined
    progressVisible.value = false
    input.value = ''
  }
}

async function compressImage(file: File): Promise<File> {
  const source = URL.createObjectURL(file)
  try {
    const image = new Image()
    image.src = source
    await image.decode()
    const scale = Math.min(1, 1280 / Math.max(image.naturalWidth, image.naturalHeight))
    const canvas = document.createElement('canvas')
    canvas.width = Math.max(1, Math.round(image.naturalWidth * scale))
    canvas.height = Math.max(1, Math.round(image.naturalHeight * scale))
    const context = canvas.getContext('2d')
    if (!context) throw new Error('当前浏览器不支持图片压缩')
    context.drawImage(image, 0, 0, canvas.width, canvas.height)
    const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, 'image/jpeg', 0.82))
    if (!blob) throw new Error('图片压缩失败')
    return new File([blob], 'food.jpg', { type: 'image/jpeg' })
  } finally {
    URL.revokeObjectURL(source)
  }
}

function confirm(item: FoodRecognitionItem) {
  emit('confirm', item, selectedMeal.value)
  recognitionVisible.value = false
}

function clearRecognition() {
  recognitionFoods.value = []
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  previewUrl.value = ''
}

defineExpose({ open })
</script>

<style scoped>
.recognition-entry { display: inline-flex; }
.recognize-btn {
  border: 0; border-radius: 999px; padding: 10px 16px;
  background: linear-gradient(135deg, #409eff, #7468f2);
  box-shadow: 0 4px 12px rgba(64, 126, 255, 0.28); font-weight: 600;
}
.recognize-btn :deep(.el-icon) { margin-right: 5px; font-size: 17px; }
.image-input { display: none; }
.progress-food-icon { text-align: center; font-size: 42px; margin-bottom: 14px; animation: pulse 1.2s infinite; }
.progress-step { display: flex; align-items: center; gap: 10px; padding: 9px 0; color: #b0b5bf; }
.progress-step.active { color: #409eff; font-weight: 600; }
.progress-step.done { color: #67c23a; }
.step-dot { width: 24px; height: 24px; border-radius: 50%; background: #f0f2f5; display: flex; align-items: center; justify-content: center; font-size: 12px; }
.progress-step.active .step-dot { background: #409eff; color: #fff; }
.progress-step.done .step-dot { background: #67c23a; color: #fff; }
.progress-note { margin-top: 12px; color: #9aa0aa; font-size: 12px; text-align: center; }
@keyframes pulse { 50% { transform: scale(1.08); } }
.recognition-preview { display: block; max-width: 100%; max-height: 220px; margin: 0 auto 10px; border-radius: 10px; }
.recognition-tip { margin-bottom: 12px; color: #8a8f99; font-size: 12px; }
.meal-selector { margin-bottom: 8px; }
.recognition-item { padding: 14px 0; border-top: 1px solid #eef1f6; }
.recognition-item-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 10px; }
.confidence { margin-left: 10px; color: #9aa0aa; font-size: 12px; }
.recognition-controls { display: flex; align-items: center; gap: 8px; margin-top: 12px; font-size: 13px; }
.recognition-nutrition { margin: 10px 0; color: #606266; font-size: 13px; line-height: 1.7; }
.recognition-note { margin-bottom: 10px; color: #9aa0aa; font-size: 12px; }
:global(.recognition-dialog), :global(.progress-dialog) { max-width: 92vw; }
</style>
