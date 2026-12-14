<template>
  <el-dialog v-model="visible" title="每日营养素摄入" width="560px" append-to-body
             class="macro-ratio-dialog">
    <template v-if="goal">
      <div class="dialog-sub">三大营养素比例 · 热量目标 {{ goal.calorieTarget }} kcal</div>

      <div class="macro-cards">
        <div v-for="item in macroCards" :key="item.key" class="macro-card">
          <div class="macro-icon" :style="{ background: item.bg }">{{ item.icon }}</div>
          <div class="macro-label">{{ item.label }}</div>
          <div class="macro-grams">{{ grams[item.key] }}克</div>
          <div class="macro-percent">{{ percentage[item.key] }}%</div>
        </div>
      </div>

      <div ref="barRef" class="ratio-bar" @pointerdown="startFromBar">
        <div class="ratio-segment carbs" :style="{ width: percentage.carbs + '%' }" />
        <div class="ratio-segment protein" :style="{ width: percentage.protein + '%' }" />
        <div class="ratio-segment fat" :style="{ width: percentage.fat + '%' }" />

        <button class="ratio-handle" :style="{ left: percentage.carbs + '%' }"
                aria-label="调节碳水比例" @pointerdown.stop="startDrag('carbs', $event)" />
        <button class="ratio-handle" :style="{ left: percentage.carbs + percentage.protein + '%' }"
                aria-label="调节蛋白质和脂肪比例" @pointerdown.stop="startDrag('fat', $event)" />
      </div>

      <div class="bar-hint">拖动进度条修改各营养素占比</div>
      <div class="effective-tip">保存后从今天开始生效，历史日期继续使用原目标。</div>

      <div class="dialog-actions">
        <el-button text type="primary" @click="useRecommendation">恢复推荐比例</el-button>
      </div>
    </template>
    <el-empty v-else :image-size="60" description="请先在代谢计算中设置营养目标" />

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :disabled="!goal" :loading="saving" @click="save">
        保存比例
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { nutritionApi, type NutritionGoal } from '../api'

type MacroKey = 'protein' | 'carbs' | 'fat'

const props = defineProps<{
  modelValue: boolean
  goal: NutritionGoal | null
}>()
const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'saved'): void
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value),
})
const saving = ref(false)
const barRef = ref<HTMLElement>()
const dragging = ref<'carbs' | 'fat' | null>(null)
const carbsPercent = ref(50)
const proteinPercent = ref(25)
const macroCards: { key: MacroKey; label: string; icon: string; bg: string }[] = [
  { key: 'carbs', label: '碳水化合物', icon: '🌾', bg: '#e4f8ed' },
  { key: 'protein', label: '蛋白质', icon: '🥚', bg: '#ffeaec' },
  { key: 'fat', label: '脂肪', icon: '🥑', bg: '#fff4d9' },
]

const percentage = computed<Record<MacroKey, number>>(() => ({
  carbs: carbsPercent.value,
  protein: proteinPercent.value,
  fat: Math.max(0, 100 - carbsPercent.value - proteinPercent.value),
}))
const grams = computed<Record<MacroKey, number>>(() => {
  const calories = props.goal?.calorieTarget ?? 0
  return {
    carbs: round1(calories * percentage.value.carbs / 100 / 4),
    protein: round1(calories * percentage.value.protein / 100 / 4),
    fat: round1(calories * percentage.value.fat / 100 / 9),
  }
})

watch(() => props.modelValue, (open) => {
  if (open) initRatio()
})
onMounted(() => {
  window.addEventListener('pointermove', onPointerMove)
  window.addEventListener('pointerup', endDrag)
  window.addEventListener('pointercancel', endDrag)
})
onBeforeUnmount(() => {
  window.removeEventListener('pointermove', onPointerMove)
  window.removeEventListener('pointerup', endDrag)
  window.removeEventListener('pointercancel', endDrag)
})

function initRatio() {
  if (!props.goal || !props.goal.calorieTarget) return
  const calories = props.goal.calorieTarget
  let protein = Math.round(props.goal.proteinTarget * 4 / calories * 100)
  let fat = Math.round(props.goal.fatTarget * 9 / calories * 100)
  protein = clamp(protein)
  fat = clamp(fat)
  let carbs = 100 - protein - fat
  if (carbs < 0) {
    const total = protein + fat
    protein = Math.floor(protein * 100 / total)
    fat = 100 - protein
    carbs = 0
  }
  carbsPercent.value = carbs
  proteinPercent.value = protein
}

function startDrag(type: 'carbs' | 'fat', event: PointerEvent) {
  dragging.value = type
  ;(event.currentTarget as HTMLElement).setPointerCapture?.(event.pointerId)
  event.preventDefault()
}

function startFromBar(event: PointerEvent) {
  if (!barRef.value) return
  const rect = barRef.value.getBoundingClientRect()
  const pct = pointerPercent(event.clientX, rect)
  const distanceCarbs = Math.abs(pct - percentage.value.carbs)
  const distanceFat = Math.abs(pct - (percentage.value.carbs + percentage.value.protein))
  dragging.value = distanceCarbs <= distanceFat ? 'carbs' : 'fat'
  updateBoundary(pct)
}

function onPointerMove(event: PointerEvent) {
  if (!dragging.value || !barRef.value) return
  const rect = barRef.value.getBoundingClientRect()
  updateBoundary(pointerPercent(event.clientX, rect))
}

function endDrag() {
  dragging.value = null
}

function pointerPercent(clientX: number, rect: DOMRect): number {
  return Math.round(clamp((clientX - rect.left) / rect.width * 100))
}

function updateBoundary(pct: number) {
  if (dragging.value === 'carbs') {
    // 右侧分界点保持不动：只重新分配碳水与蛋白质，脂肪不变
    const proteinBoundary = carbsPercent.value + proteinPercent.value
    const nextCarbs = Math.min(pct, proteinBoundary)
    carbsPercent.value = nextCarbs
    proteinPercent.value = proteinBoundary - nextCarbs
  } else if (dragging.value === 'fat') {
    // 左侧分界点保持不动：只重新分配蛋白质与脂肪，碳水不变
    const boundary = Math.max(carbsPercent.value, pct)
    proteinPercent.value = boundary - carbsPercent.value
  }
}

function useRecommendation() {
  const goalType = props.goal?.goalType
  if (goalType === 'LOSE_FAT') {
    carbsPercent.value = 40
    proteinPercent.value = 35
  } else if (goalType === 'MUSCLE_GAIN') {
    carbsPercent.value = 45
    proteinPercent.value = 30
  } else {
    carbsPercent.value = 50
    proteinPercent.value = 25
  }
}

async function save() {
  if (!props.goal) return
  saving.value = true
  try {
    await nutritionApi.saveGoal({
      goalType: props.goal.goalType,
      calorieTarget: props.goal.calorieTarget,
      proteinTarget: grams.value.protein,
      carbsTarget: grams.value.carbs,
      fatTarget: grams.value.fat,
    })
    visible.value = false
    ElMessage.success('营养比例已更新')
    emit('saved')
  } finally {
    saving.value = false
  }
}

function clamp(value: number): number {
  return Math.max(0, Math.min(100, value))
}

function round1(value: number): number {
  return Math.round(value * 10) / 10
}
</script>

<style scoped>
:global(.macro-ratio-dialog) {
  max-width: 92vw; max-height: 90dvh; display: flex; flex-direction: column;
}
:global(.macro-ratio-dialog .el-dialog__body) { overflow-y: auto; min-height: 0; }
:global(.macro-ratio-dialog .el-dialog__footer) { flex-shrink: 0; }
.dialog-sub { color: #9aa0aa; font-size: 12px; margin: -6px 0 16px; }
.macro-cards { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; }
.macro-card {
  padding: 16px 10px 13px; border-radius: 12px; background: #f7f8fc;
  text-align: center;
}
.macro-icon {
  width: 44px; height: 44px; border-radius: 50%; margin: 0 auto 10px;
  display: flex; align-items: center; justify-content: center; font-size: 23px;
}
.macro-label { color: #555; font-size: 13px; font-weight: 600; }
.macro-grams { color: #a0a4ad; font-size: 12px; margin-top: 4px; }
.macro-percent { font-size: 24px; font-weight: 700; color: #1f2329; margin-top: 4px; }
.ratio-bar {
  position: relative; height: 16px; margin: 26px 10px 0;
  display: flex; border-radius: 99px; overflow: visible;
  touch-action: none; cursor: pointer;
}
.ratio-segment { height: 100%; transition: width 0.03s linear; }
.ratio-segment:first-child { border-radius: 99px 0 0 99px; }
.ratio-segment:last-of-type { border-radius: 0 99px 99px 0; }
.ratio-segment.carbs { background: #79d5b7; }
.ratio-segment.protein { background: #f1a1aa; }
.ratio-segment.fat { background: #f4c56a; }
.ratio-handle {
  position: absolute; top: 50%; width: 20px; height: 20px;
  transform: translate(-50%, -50%); border: 3px solid #fff; border-radius: 50%;
  background: #fff; box-shadow: 0 1px 6px rgba(26, 35, 50, 0.22);
  cursor: ew-resize; touch-action: none; padding: 0; z-index: 2;
}
.ratio-handle:focus-visible { outline: 3px solid rgba(64, 158, 255, 0.4); }
.bar-hint { text-align: center; color: #a0a4ad; font-size: 12px; margin-top: 16px; }
.effective-tip { text-align: center; color: #b6bac2; font-size: 11px; margin-top: 5px; }
.dialog-actions { text-align: right; margin-top: 8px; }
.dialog-actions :deep(.el-button) { padding-right: 0; }
@media (max-width: 560px) {
  .macro-cards { gap: 6px; }
  .macro-card { padding: 13px 6px 11px; }
  .macro-percent { font-size: 20px; }
  .macro-label { font-size: 12px; }
}
</style>
