<template>
  <div>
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
                          @change="loadDaily" />
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="hover" class="macro-card">
      <div class="macro-head">
        <div>
          <span>营养素进度</span>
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
              <span>🍽️ 记录饮食</span>
              <span class="muted">{{ selectedDate }}</span>
            </div>
          </template>
          <el-form label-width="76px" class="record-form">
            <el-row :gutter="12">
              <el-col :xs="24" :sm="12">
                <el-form-item label="餐次">
                  <el-radio-group v-model="recordForm.mealType">
                    <el-radio-button v-for="m in mealOptions" :key="m.value" :value="m.value">
                      {{ m.label }}
                    </el-radio-button>
                  </el-radio-group>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :sm="12">
                <el-form-item label="食物">
                  <el-select v-model="recordForm.foodId" filterable placeholder="搜索食物" style="width: 100%">
                    <el-option v-for="f in foods" :key="f.id" :value="f.id"
                               :label="`${f.name} · ${f.caloriesPer100g}kcal/100g`" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :sm="12">
                <el-form-item label="重量">
                  <el-input-number v-model="recordForm.amountGrams" :min="1" :max="5000"
                                   :precision="0" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :xs="24" :sm="12">
                <el-form-item label="预计摄入">
                  <span class="preview">{{ previewCalories }} kcal</span>
                  <el-button type="primary" :loading="adding" style="float: right" @click="addRecord">
                    添加记录
                  </el-button>
                </el-form-item>
              </el-col>
            </el-row>
          </el-form>

          <el-divider />
          <div v-if="groupedRecords.length" class="meal-groups">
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
          <el-empty v-else :image-size="60" description="这一天还没有饮食记录" />
        </el-card>
      </el-col>
    </el-row>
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
} from '../api'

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

async function loadFoods() {
  const res: any = await foodApi.list()
  foods.value = res.data ?? []
}

async function loadDaily() {
  const res: any = await nutritionApi.daily(selectedDate.value)
  daily.value = res.data
}

async function addRecord() {
  if (!recordForm.foodId) {
    ElMessage.warning('请选择食物')
    return
  }
  if (!recordForm.amountGrams || recordForm.amountGrams < 1) {
    ElMessage.warning('请输入有效重量')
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
    recordForm.amountGrams = 100
    await loadDaily()
  } finally {
    adding.value = false
  }
}

async function removeRecord(record: DietRecord) {
  await ElMessageBox.confirm(`删除「${record.foodName}」这条记录吗？`, '提示', { type: 'warning' })
  await dietApi.remove(record.id)
  ElMessage.success('已删除')
  await loadDaily()
}

onMounted(async () => {
  await Promise.all([loadFoods(), loadDaily()])
})
</script>

<style scoped>
.summary-row :deep(.el-col) { margin-bottom: 14px; }
.stat-card { padding: 2px 4px; }
.stat-label { color: #8a8f99; font-size: 13px; }
.stat-value { font-size: 25px; font-weight: 700; margin-top: 6px; color: #1f2329; }
.stat-value small { font-size: 12px; color: #999; font-weight: 400; }
.stat-value.over { color: #e56b6f; }
.macro-card { margin-bottom: 16px; }
.macro-head { display: flex; justify-content: space-between; gap: 10px; flex-wrap: wrap; font-weight: 600; }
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
.muted { color: #8a8f99; font-size: 12px; }
.record-form { margin-bottom: 0; }
.preview { font-weight: 700; color: #409eff; line-height: 32px; }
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
