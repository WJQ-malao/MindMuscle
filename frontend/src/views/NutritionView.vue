<template>
  <div>
    <div class="nutrition-hero">
    <div class="mm-page-header header-row">
      <div>
        <h2>饮食营养</h2>
        <div class="sub">记录每日饮食，按食物库自动计算热量与三大营养素</div>
      </div>
      <el-button type="primary" round class="metabolism-btn"
                 @click="router.push('/nutrition/metabolism')">
        <el-icon><DataAnalysis /></el-icon>
        代谢计算
      </el-button>
    </div>

    <el-row :gutter="14" class="summary-row">
      <el-col :xs="12" :sm="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-label">今日摄入</div>
          <div class="stat-value">{{ daily.totals.calories }} <small>kcal</small></div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-label">热量目标</div>
          <div class="stat-value">{{ daily.goal?.calorieTarget ?? '-' }} <small>kcal</small></div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-label">剩余热量</div>
          <div class="stat-value" :class="{ over: remainingCalories < 0 }">
            {{ daily.goal ? remainingCalories : '-' }} <small>kcal</small>
          </div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-label">记录日期</div>
          <el-date-picker v-model="selectedDate" type="date" value-format="YYYY-MM-DD"
                          :disabled-date="disableFuture" size="small" style="width: 100%; margin-top: 8px"
                          :cell-class-name="cellClassName" @panel-change="onPanelChange"
                          @change="onDateChange" />
        </el-card>
      </el-col>
    </el-row>
    </div>

    <el-card shadow="hover" class="macro-card">
      <div class="macro-head">
        <div>
          <div class="macro-title-row">
            <span>营养素进度</span>
            <el-button text type="primary" size="small" @click="ratioVisible = true">
              调节比例
            </el-button>
          </div>
          <div class="macro-tip">蛋白质 {{ daily.totals.protein }} / {{ daily.goal?.proteinTarget ?? '-' }}g
            · 碳水 {{ daily.totals.carbs }} / {{ daily.goal?.carbsTarget ?? '-' }}g
            · 脂肪 {{ daily.totals.fat }} / {{ daily.goal?.fatTarget ?? '-' }}g</div>
        </div>
      </div>
      <div class="macro-bars">
        <div v-for="m in macros" :key="m.key" class="macro-item">
          <div class="macro-label"><span class="macro-name">{{ m.label }}</span><b>{{ m.text }}</b></div>
          <el-progress :percentage="m.percent" :stroke-width="7" :show-text="false"
                       :color="m.color" />
        </div>
      </div>
      <el-alert v-if="!daily.goal" type="info" :closable="false" show-icon class="goal-alert"
                title="还没有设置营养目标，请点击右上角“代谢计算”设置。" />
    </el-card>

    <el-row :gutter="16" class="content-row">
      <el-col :span="24">
        <el-card shadow="hover">
          <template #header>
            <div class="card-header">
              <span>🍽️ 今日饮食</span>
              <div class="header-actions">
                <span class="muted">{{ selectedDate }}</span>
                <FoodRecognitionEntry show-meal-selector @confirm="saveRecognized" />
                <el-button type="primary" @click="goRecord">＋ 记录饮食</el-button>
              </div>
            </div>
          </template>          <div v-if="groupedRecords.length" class="meal-groups">
            <div v-for="group in groupedRecords" :key="group.type" class="meal-group">
              <div class="meal-title">
                <span>{{ group.icon }} {{ group.label }}</span>
                <span class="muted">{{ group.calories.toFixed(1) }} kcal</span>
              </div>
              <div v-for="r in group.items" :key="r.id" class="diet-row">
                <div class="food-name">
                  <b>{{ r.foodName }}</b>
                  <span class="muted">{{ r.amountGrams }}g</span>
                </div>
                <div class="nutrition-text">
                  {{ r.calories }} kcal · 蛋白 {{ r.proteinG }}g · 碳水 {{ r.carbsG }}g · 脂肪 {{ r.fatG }}g
                </div>
                <el-button type="danger" text size="small" @click="removeRecord(r)">删除</el-button>
              </div>
            </div>
          </div>
          <el-empty v-else :image-size="60" description="这一天还没有饮食记录">
            <el-button type="primary" @click="goRecord">记录今天的第一餐</el-button>
          </el-empty>
        </el-card>
      </el-col>
    </el-row>

    <MacroRatioDialog v-model="ratioVisible" :goal="daily.goal" @saved="loadDaily" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import MacroRatioDialog from './MacroRatioDialog.vue'
import FoodRecognitionEntry from './FoodRecognitionEntry.vue'
import { useDateMarks } from '../utils/useDateMarks'
import {
  dietApi,
  nutritionApi,
  type DailyNutrition,
  type DietRecord,
  type FoodRecognitionItem,
} from '../api'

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
const macros = computed(() => {
  const t = daily.value.totals
  const g = daily.value.goal
  return [
    {
      key: 'protein',
      label: '蛋白质',
      text: `${t.protein} / ${g?.proteinTarget ?? '-'}g`,
      percent: g?.proteinTarget ? Math.min(100, Math.round((t.protein / g.proteinTarget) * 100)) : 0,
      color: '#5b8cff',
    },
    {
      key: 'carbs',
      label: '碳水',
      text: `${t.carbs} / ${g?.carbsTarget ?? '-'}g`,
      percent: g?.carbsTarget ? Math.min(100, Math.round((t.carbs / g.carbsTarget) * 100)) : 0,
      color: '#f0a020',
    },
    {
      key: 'fat',
      label: '脂肪',
      text: `${t.fat} / ${g?.fatTarget ?? '-'}g`,
      percent: g?.fatTarget ? Math.min(100, Math.round((t.fat / g.fatTarget) * 100)) : 0,
      color: '#e56b6f',
    },
  ]
})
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
  router.push({ path: '/nutrition/record', query: { date: selectedDate.value } })
}

async function loadDaily() {
  const res: any = await nutritionApi.daily(selectedDate.value)
  daily.value = res.data
}

function onDateChange() {
  loadDaily()
  loadMarkedDates(selectedDate.value)
}

async function removeRecord(record: DietRecord) {
  await ElMessageBox.confirm(`删除「${record.foodName}」这条记录吗？`, '提示', { type: 'warning' })
  await dietApi.remove(record.id)
  ElMessage.success('已删除')
  await loadDaily()
  loadMarkedDates(selectedDate.value)
}

onMounted(async () => {
  await Promise.all([loadDaily(), loadMarkedDates(selectedDate.value)])
})
</script>

<style scoped>
.nutrition-hero {
  margin-bottom: 16px; padding: 20px; border-radius: 18px;
  background: linear-gradient(135deg, #4f7cff 0%, #7a5af8 100%);
  box-shadow: 0 12px 28px rgba(91, 124, 255, 0.22); color: #fff;
}
.nutrition-hero :deep(.mm-page-header h2) { color: #fff; }
.nutrition-hero :deep(.mm-page-header .sub) { color: rgba(255,255,255,0.78); }
.nutrition-hero .summary-row :deep(.el-col) { margin-bottom: 0; }
.nutrition-hero :deep(.stat-card) {
  border: 1px solid rgba(255,255,255,0.22); background: rgba(255,255,255,0.14);
  backdrop-filter: blur(8px); box-shadow: none;
}
.nutrition-hero .stat-label { color: rgba(255,255,255,0.75); }
.nutrition-hero .stat-value, .nutrition-hero .stat-value small { color: #fff; }
.nutrition-hero .stat-value.over { color: #ffe1e1; }
.nutrition-hero :deep(.el-input__wrapper) { background: rgba(255,255,255,0.9); }
.nutrition-hero .metabolism-btn { color: #667eea; background: #fff; }
.nutrition-hero .metabolism-btn:hover { background: #f0f3ff; }
.summary-row :deep(.el-col) { margin-bottom: 14px; }
.stat-card { padding: 2px 4px; }
.stat-label { color: #8a8f99; font-size: 13px; }
.stat-value { font-size: 25px; font-weight: 700; margin-top: 6px; color: #1f2329; }
.stat-value small { font-size: 12px; color: #999; font-weight: 400; }
.stat-value.over { color: #e56b6f; }
.macro-card { margin-bottom: 16px; }
.macro-head { display: flex; justify-content: space-between; gap: 10px; flex-wrap: wrap; font-weight: 600; }
.macro-title-row { display: flex; align-items: center; gap: 4px; }
.macro-title-row :deep(.el-button) { padding: 2px 6px; }
.macro-tip { color: #8a8f99; font-weight: 400; font-size: 12px; margin-top: 4px; }
.macro-bars {
  display: grid; grid-template-columns: 1fr;
  gap: 10px; margin-top: 14px;
}
.macro-item {
  min-width: 0; padding: 12px 14px; background: #f8faff;
  border: 1px solid #edf1f8; border-radius: 10px;
}
.macro-label {
  display: flex; justify-content: space-between; gap: 8px; align-items: center;
  font-size: 12px; color: #666; margin-bottom: 8px;
}
.macro-name { font-weight: 600; color: #444; }
.macro-label b { white-space: nowrap; }
.goal-alert { margin-top: 14px; }
.content-row :deep(.el-col) { margin-bottom: 16px; }
.header-row {
  position: relative; display: flex; flex-direction: column; align-items: flex-start;
  padding-right: 150px;
}
.metabolism-btn {
  position: absolute; right: 0; top: 4px; height: 40px; padding: 0 22px;
  border: none; border-radius: 999px;
  background: linear-gradient(135deg, #409eff 0%, #6f6af8 100%);
  box-shadow: 0 7px 18px rgba(91, 124, 255, 0.28);
  font-weight: 600;
}
.metabolism-btn:hover {
  background: linear-gradient(135deg, #2f8cf0 0%, #5b56ea 100%);
  box-shadow: 0 9px 22px rgba(91, 124, 255, 0.36);
  transform: translateY(-1px);
}
.metabolism-btn .el-icon { margin-right: 6px; }
@media (max-width: 600px) {
  .header-row { padding-right: 0; }
  .metabolism-btn { position: static; margin-top: 12px; }
}
.card-header { display: flex; justify-content: space-between; align-items: center; }
.header-actions { display: flex; align-items: center; gap: 14px; }
.muted { color: #8a8f99; font-size: 12px; }
.meal-group { margin-bottom: 14px; }
.meal-title {
  display: flex; justify-content: space-between; align-items: center;
  padding: 9px 12px; background: #f5f7fb; border-radius: 8px; font-weight: 600;
}
.diet-row {
  display: grid; grid-template-columns: minmax(130px, 1fr) 1.7fr auto;
  align-items: center; gap: 8px; padding: 9px 12px; border-bottom: 1px solid #f3f4f6;
}
.food-name { display: flex; gap: 7px; align-items: baseline; }
.nutrition-text { color: #777; font-size: 12px; }
@media (max-width: 900px) {
  .macro-bars { gap: 8px; }
}
@media (max-width: 600px) {
  .diet-row { grid-template-columns: 1fr auto; }
  .nutrition-text { grid-column: 1 / -1; }
}
</style>
