<template>
  <div>
    <div class="hero">
      <div class="hero-top">
        <div>
          <div class="hero-title">饮食营养</div>
          <div class="hero-date">{{ selectedDate }}</div>
        </div>
        <el-date-picker v-model="selectedDate" type="date" value-format="YYYY-MM-DD"
                        :disabled-date="disableFuture" size="small" class="date-picker"
                        @change="loadDaily" />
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
    </div>

    <div class="macro-grid">
      <div v-for="m in macros" :key="m.key" class="macro-card">
        <div class="macro-value">{{ m.current }}<small>g</small></div>
        <div class="macro-label">{{ m.label }}</div>
        <div class="macro-target">目标 {{ m.target }}g</div>
      </div>
    </div>

    <el-card shadow="never" class="m-card">
      <template #header>
        <div class="card-header">
          <span>🍽️ 今日饮食</span>
          <el-button type="primary" size="small" round @click="openAdd">＋ 记录</el-button>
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
      <el-empty v-else :image-size="48" description="还没有记录饮食" />
    </el-card>

    <el-card shadow="never" class="m-card target-card" @click="router.push('/m/nutrition/metabolism')">
      <div class="target-row">
        <div>
          <div class="target-title">🎯 代谢计算</div>
          <div class="target-sub">{{ goalText }}</div>
        </div>
        <span class="arrow">›</span>
      </div>
    </el-card>

    <el-dialog v-model="addVisible" title="记录饮食" width="92%" style="max-width: 430px">
      <el-form label-width="70px">
        <el-form-item label="餐次">
          <el-radio-group v-model="recordForm.mealType">
            <el-radio-button v-for="m in mealOptions" :key="m.value" :value="m.value">{{ m.label }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="食物">
          <el-select v-model="recordForm.foodId" filterable placeholder="搜索食物" style="width: 100%">
            <el-option v-for="f in foods" :key="f.id" :value="f.id"
                       :label="`${f.name} · ${f.caloriesPer100g}kcal/100g`" />
          </el-select>
        </el-form-item>
        <el-form-item label="重量(g)">
          <el-input-number v-model="recordForm.amountGrams" :min="1" :max="5000" :precision="0"
                           size="large" style="width: 100%" />
        </el-form-item>
        <el-form-item label="预计">
          <span class="preview">{{ previewCalories }} kcal</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button size="large" @click="addVisible = false">取消</el-button>
        <el-button size="large" type="primary" :loading="adding" @click="addRecord">添加</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useRouter } from 'vue-router'
import {
  dietApi,
  foodApi,
  nutritionApi,
  type DailyNutrition,
  type DietRecord,
  type FoodItem,
} from '../../api'

const router = useRouter()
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

const selectedDate = ref(localDate())
const foods = ref<FoodItem[]>([])
const daily = ref<DailyNutrition>({
  date: selectedDate.value,
  records: [],
  totals: { calories: 0, protein: 0, carbs: 0, fat: 0 },
  goal: null,
  remaining: null,
})
const addVisible = ref(false)
const adding = ref(false)
const recordForm = reactive<{ mealType: string; foodId?: number; amountGrams: number }>({
  mealType: 'BREAKFAST',
  amountGrams: 100,
})

const selectedFood = computed(() => foods.value.find((f) => f.id === recordForm.foodId))
const previewCalories = computed(() => {
  if (!selectedFood.value) return 0
  return Math.round(selectedFood.value.caloriesPer100g * recordForm.amountGrams) / 100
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
const goalText = computed(() => {
  if (!daily.value.goal) return '尚未设置每日营养目标'
  const labels: Record<string, string> = { LOSE_FAT: '减脂', MAINTAIN: '维持', MUSCLE_GAIN: '增肌' }
  return `${labels[daily.value.goal.goalType] ?? ''} · ${daily.value.goal.calorieTarget} kcal/天`
})

function disableFuture(date: Date): boolean {
  return date.getTime() > Date.now()
}

async function loadDaily() {
  const res: any = await nutritionApi.daily(selectedDate.value)
  daily.value = res.data
}

async function loadFoods() {
  const res: any = await foodApi.list()
  foods.value = res.data ?? []
}

function openAdd() {
  addVisible.value = true
}

async function addRecord() {
  if (!recordForm.foodId) {
    ElMessage.warning('请选择食物')
    return
  }
  adding.value = true
  try {
    await dietApi.add({
      recordDate: selectedDate.value,
      mealType: recordForm.mealType,
      foodId: recordForm.foodId,
      amountGrams: recordForm.amountGrams,
    })
    ElMessage.success('已记录')
    addVisible.value = false
    recordForm.amountGrams = 100
    await loadDaily()
  } finally {
    adding.value = false
  }
}

async function removeRecord(record: DietRecord) {
  await ElMessageBox.confirm(`删除「${record.foodName}」这条记录吗？`, '提示', { type: 'warning' })
  await dietApi.remove(record.id)
  await loadDaily()
}

onMounted(async () => {
  await Promise.all([loadFoods(), loadDaily()])
})
</script>

<style scoped>
.hero {
  background: linear-gradient(135deg, #4f7cff 0%, #7a5af8 100%);
  color: #fff; border-radius: 16px; padding: 16px; box-shadow: 0 10px 24px rgba(91, 124, 255, 0.28);
}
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
.m-card { margin-top: 12px; border-radius: 12px; }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.meal-group { margin-bottom: 12px; }
.meal-title { display: flex; justify-content: space-between; font-size: 13px; font-weight: 600;
  color: #555; background: #f7f8fa; border-radius: 8px; padding: 7px 10px; }
.diet-item { display: flex; justify-content: space-between; align-items: center; padding: 9px 4px;
  border-bottom: 1px solid #f3f4f6; }
.food { font-size: 14px; font-weight: 600; }
.detail { color: #999; font-size: 11px; margin-top: 3px; }
.target-row { display: flex; justify-content: space-between; align-items: center; }
.target-title { font-weight: 600; }
.target-sub { color: #999; font-size: 12px; margin-top: 4px; }
.arrow { font-size: 26px; color: #ccc; }
.preview { color: #409eff; font-size: 18px; font-weight: 700; }
</style>
