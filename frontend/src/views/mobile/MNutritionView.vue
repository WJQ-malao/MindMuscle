<template>
  <div>
    <div class="hero" role="button" title="点击编辑代谢与营养目标"
         @click="router.push('/m/nutrition/metabolism')">
      <div class="hero-top">
        <div>
          <div class="hero-title">饮食营养</div>
          <div class="hero-date">{{ selectedDate }}</div>
        </div>
        <el-date-picker v-model="selectedDate" type="date" value-format="YYYY-MM-DD"
                        :disabled-date="disableFuture" size="small" class="date-picker"
                        :cell-class-name="cellClassName" @panel-change="onPanelChange"
                        @change="onDateChange" @click.stop />
      </div>
      <div class="calorie-main">
        <span class="big">{{ daily.totals.calories }}</span>
        <span class="unit">/ {{ daily.goal?.calorieTarget ?? '-' }} kcal</span>
      </div>
      <el-progress :percentage="caloriePercent" :stroke-width="7" :show-text="false" color="#fff" class="cal-progress" />
      <div class="calorie-sub">
        <span>剩余 {{ daily.goal ? remainingCalories : '-' }} kcal</span>
        <span>{{ caloriePercent }}%</span>
      </div>
      <div class="hero-camera">🎯 点击编辑代谢与营养目标</div>
    </div>

    <div class="macro-grid">
      <div v-for="m in macros" :key="m.key" class="macro-card">
        <div class="macro-value">{{ m.current }}<small>g</small></div>
        <div class="macro-label">{{ m.label }}</div>
        <div class="macro-target">目标 {{ m.target }}g</div>
      </div>
    </div>
    <div class="ratio-entry">
      <span>想调整蛋白质、碳水、脂肪比例？</span>
      <el-button text type="primary" size="small" @click="ratioVisible = true">调节比例</el-button>
    </div>

    <el-card shadow="never" class="m-card">
      <template #header>
        <div class="card-header">
          <span>🍽️ 今日饮食</span>
          <div class="diet-actions">
            <FoodRecognitionEntry show-meal-selector @confirm="saveRecognized" />
            <el-button type="primary" size="small" round @click="goRecord">＋ 记录</el-button>
          </div>
        </div>
      </template>
      <div v-if="groupedRecords.length" class="meal-list">
        <div v-for="group in groupedRecords" :key="group.type" class="meal-group">
          <div class="meal-title">
            <span>{{ group.icon }} {{ group.label }}</span>
            <span>{{ group.calories.toFixed(0) }} kcal</span>
          </div>
          <div v-for="r in group.items" :key="r.id" class="diet-item">
            <div>
              <div class="food">{{ r.foodName }} · {{ r.amountGrams }}g</div>
              <div class="detail">{{ r.calories }} kcal · 蛋白{{ r.proteinG }}g · 碳水{{ r.carbsG }}g · 脂肪{{ r.fatG }}g</div>
            </div>
            <el-button text type="danger" size="small" @click="removeRecord(r)">删除</el-button>
          </div>
        </div>
      </div>
      <el-empty v-else :image-size="48" description="还没有记录饮食">
        <el-button type="primary" size="small" round @click="goRecord">记录今天的第一餐</el-button>
      </el-empty>
    </el-card>

    <MacroRatioDialog v-model="ratioVisible" :goal="daily.goal" @saved="loadDaily" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessageBox } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import MacroRatioDialog from '../MacroRatioDialog.vue'
import FoodRecognitionEntry from '../FoodRecognitionEntry.vue'
import { useDateMarks } from '../../utils/useDateMarks'
import {
  dietApi,
  nutritionApi,
  type DailyNutrition,
  type DietRecord,
  type FoodRecognitionItem,
} from '../../api'

const router = useRouter()
const route = useRoute()
const mealOptions = [
  { value: 'BREAKFAST', label: '早餐', icon: '🌅' },
  { value: 'LUNCH', label: '午餐', icon: '☀️' },
  { value: 'DINNER', label: '晚餐', icon: '🌙' },
  { value: 'SNACK', label: '加餐', icon: '🍎' },
]

function localDate(): string {
  const d = new Date()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${m}-${day}`
}

const selectedDate = ref(typeof route.query.date === 'string' ? route.query.date : localDate())
const ratioVisible = ref(false)
const { loadMonth: loadMarkedDates, cellClassName, onPanelChange } = useDateMarks('diet')
const daily = ref<DailyNutrition>({
  date: selectedDate.value,
  records: [],
  totals: { calories: 0, protein: 0, carbs: 0, fat: 0 },
  goal: null,
  remaining: null,
})

const remainingCalories = computed(() => daily.value.remaining?.calories ?? 0)
const caloriePercent = computed(() => {
  if (!daily.value.goal?.calorieTarget) return 0
  return Math.min(100, Math.round((daily.value.totals.calories / daily.value.goal.calorieTarget) * 100))
})
const macros = computed(() => [
  { key: 'protein', label: '蛋白质', current: daily.value.totals.protein, target: daily.value.goal?.proteinTarget ?? '-' },
  { key: 'carbs', label: '碳水', current: daily.value.totals.carbs, target: daily.value.goal?.carbsTarget ?? '-' },
  { key: 'fat', label: '脂肪', current: daily.value.totals.fat, target: daily.value.goal?.fatTarget ?? '-' },
])
const groupedRecords = computed(() =>
  mealOptions.map((m) => {
    const items = daily.value.records.filter((r) => r.mealType === m.value)
    return {
      type: m.value,
      label: m.label,
      icon: m.icon,
      items,
      calories: items.reduce((sum, r) => sum + r.calories, 0),
    }
  }).filter((g) => g.items.length > 0),
)

function disableFuture(date: Date): boolean {
  return date.getTime() > Date.now()
}

async function loadDaily() {
  const res: any = await nutritionApi.daily(selectedDate.value)
  daily.value = res.data
}

function onDateChange() {
  loadDaily()
  loadMarkedDates(selectedDate.value)
}

async function saveRecognized(item: FoodRecognitionItem, mealType: string) {
  await dietApi.add({
    recordDate: selectedDate.value,
    mealType,
    foodId: item.matchedFood?.id ?? null,
    custom: !item.matchedFood,
    customFood: item.matchedFood ? null : {
      name: item.recognizedName,
      caloriesPer100g: item.caloriesPer100g ?? 0,
      proteinPer100g: item.proteinPer100g ?? 0,
      carbsPer100g: item.carbsPer100g ?? 0,
      fatPer100g: item.fatPer100g ?? 0,
    },
    amountGrams: item.estimatedGrams,
  })
  await loadDaily()
  loadMarkedDates(selectedDate.value)
}

function goRecord() {
  router.push({ path: '/m/nutrition/record', query: { date: selectedDate.value } })
}

async function removeRecord(record: DietRecord) {
  await ElMessageBox.confirm(`删除「${record.foodName}」这条记录吗？`, '提示', { type: 'warning' })
  await dietApi.remove(record.id)
  await loadDaily()
  loadMarkedDates(selectedDate.value)
}

onMounted(async () => {
  await Promise.all([loadDaily(), loadMarkedDates(selectedDate.value)])
})
</script>

<style scoped>
.hero {
  background: linear-gradient(135deg, #4f7cff 0%, #7a5af8 100%);
  color: #fff; border-radius: 16px; padding: 16px; box-shadow: 0 10px 24px rgba(91, 124, 255, 0.28);
  cursor: pointer;
}
.hero-camera { margin-top: 10px; padding-top: 9px; border-top: 1px solid rgba(255,255,255,0.2); font-size: 12px; opacity: 0.9; }
.hero-recognition { display: none; }
.diet-actions { display: flex; align-items: center; gap: 6px; }
.hero-top { display: flex; justify-content: space-between; align-items: flex-start; }
.hero-title { font-size: 20px; font-weight: 700; }
.hero-date { font-size: 12px; opacity: 0.82; margin-top: 3px; }
.date-picker { width: 120px; }
.date-picker :deep(.el-input__wrapper) { background: rgba(255, 255, 255, 0.2); box-shadow: none; }
.date-picker :deep(.el-input__inner) { color: #fff; }
.calorie-main { margin-top: 18px; display: flex; align-items: baseline; gap: 5px; }
.calorie-main .big { font-size: 38px; font-weight: 700; line-height: 1; }
.calorie-main .unit { font-size: 13px; opacity: 0.85; }
.cal-progress { margin-top: 14px; }
.cal-progress :deep(.el-progress-bar__outer) { background: rgba(255, 255, 255, 0.22); }
.calorie-sub { display: flex; justify-content: space-between; font-size: 12px; opacity: 0.86; margin-top: 6px; }
.macro-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-top: 10px; }
.macro-card { background: #fff; border-radius: 12px; padding: 12px 8px; text-align: center; }
.macro-value { font-size: 21px; font-weight: 700; color: #1f2329; }
.macro-value small { font-size: 11px; color: #999; font-weight: 400; }
.macro-label { font-size: 12px; color: #666; margin-top: 2px; }
.macro-target { font-size: 11px; color: #aaa; margin-top: 2px; }
.ratio-entry {
  display: flex; justify-content: flex-end; align-items: center; gap: 2px;
  margin-top: 6px; color: #9aa0aa; font-size: 11px;
}
.ratio-entry :deep(.el-button) { padding: 2px 4px; }
.m-card { margin-top: 12px; border-radius: 12px; }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.meal-group { margin-bottom: 12px; }
.meal-title { display: flex; justify-content: space-between; font-size: 13px; font-weight: 600;
  color: #555; background: #f7f8fa; border-radius: 8px; padding: 7px 10px; }
.diet-item { display: flex; justify-content: space-between; align-items: center; padding: 9px 4px;
  border-bottom: 1px solid #f3f4f6; }
.food { font-size: 14px; font-weight: 600; }
.detail { color: #999; font-size: 11px; margin-top: 3px; }
.preview { color: #409eff; font-size: 18px; font-weight: 700; }
</style>
