<template>
  <div class="diet-picker-page">
    <div class="back-row">
      <el-button text @click="goBack">
        <el-icon><ArrowLeft /></el-icon>
        返回饮食营养
      </el-button>
    </div>

    <div class="mm-page-header">
      <h2>记录饮食</h2>
      <div class="sub">按食物类型选择，填写份量后统一保存到当天饮食</div>
    </div>

    <el-card shadow="never" class="setting-card">
      <div class="setting-row">
        <div class="setting-item">
          <span>记录日期</span>
          <el-date-picker v-model="recordDate" type="date" value-format="YYYY-MM-DD"
                          :clearable="false" :disabled-date="disableFuture" style="width: 160px"
                          :cell-class-name="cellClassName" @panel-change="onPanelChange" />
        </div>
        <div class="setting-item">
          <span>餐次</span>
          <el-radio-group v-model="mealType">
            <el-radio-button v-for="m in mealOptions" :key="m.value" :value="m.value">
              {{ m.label }}
            </el-radio-button>
          </el-radio-group>
        </div>
      </div>
    </el-card>

    <div class="picker-grid">
      <aside class="category-panel">
        <div v-for="c in categories" :key="c" class="category-item"
             :class="{ active: category === c }" @click="category = c">
          <span class="category-icon">{{ categoryIcon(c) }}</span>
          <span>{{ c }}</span>
        </div>
      </aside>

      <section class="food-panel">
        <el-input v-model="keyword" placeholder="搜索食物名称" clearable size="large">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>

        <div v-loading="loading" class="food-grid">
          <div v-for="f in filteredFoods" :key="f.id" class="food-card">
            <div class="food-card-head">
              <span class="food-badge" :style="{ background: categoryColor(f.category) }">
                {{ f.icon || categoryIcon(f.category) }}
              </span>
              <div class="food-title">
                <div class="food-name">{{ f.name }}</div>
                <div class="food-category">{{ f.category }}</div>
              </div>
              <el-button type="primary" circle class="add-btn" @click="openConfig(f)">＋</el-button>
            </div>
            <div class="food-energy">{{ f.caloriesPer100g }} <small>kcal / 100g</small></div>
            <div class="food-macros">
              <span>蛋白 {{ f.proteinPer100g }}g</span>
              <span>碳水 {{ f.carbsPer100g }}g</span>
              <span>脂肪 {{ f.fatPer100g }}g</span>
            </div>
          </div>
          <el-empty v-if="!loading && !filteredFoods.length" :image-size="60"
                    description="没有找到匹配的食物" />
        </div>
      </section>

      <aside class="basket-panel">
        <div class="basket-header">
          <span>已选食物</span>
          <span class="basket-count">{{ basket.length }} 项</span>
        </div>

        <div v-if="basket.length" class="basket-list">
          <div v-for="item in basket" :key="item.uid" class="basket-item">
            <div class="basket-item-head">
              <div>
                <div class="basket-name">{{ item.food.name }}</div>
                <div class="basket-sub">{{ item.food.caloriesPer100g }} kcal / 100g</div>
              </div>
              <el-button text type="danger" size="small" @click="removeItem(item.uid)">移除</el-button>
            </div>
            <div class="basket-controls">
              <span>份量</span>
              <el-input-number v-model="item.grams" :min="1" :max="5000" :precision="0"
                               size="small" style="width: 120px" />
              <span>g</span>
            </div>
            <div class="basket-nutrition">
              {{ itemCalories(item) }} kcal · 蛋白 {{ itemMacro(item, 'protein') }}g
              · 碳水 {{ itemMacro(item, 'carbs') }}g · 脂肪 {{ itemMacro(item, 'fat') }}g
            </div>
          </div>
        </div>
        <el-empty v-else :image-size="54" description="从左侧选择食物" />

        <div class="basket-summary">
          <div class="summary-line">
            <span>总热量</span>
            <b>{{ totals.calories }} kcal</b>
          </div>
          <div class="summary-macros">
            蛋白 {{ totals.protein }}g · 碳水 {{ totals.carbs }}g · 脂肪 {{ totals.fat }}g
          </div>
        </div>

        <el-button type="primary" size="large" :loading="saving" class="save-btn"
                   :disabled="!basket.length" @click="saveAll">
          保存 {{ basket.length ? `${basket.length} 项` : '' }} 饮食记录
        </el-button>
      </aside>
    </div>

    <el-dialog v-model="configVisible" :title="`添加「${configFood?.name ?? ''}」`"
               width="380px" append-to-body>
      <div v-if="configFood" class="config-body">
        <div class="config-energy">
          {{ configFood.caloriesPer100g }} <small>kcal / 100g</small>
        </div>
        <el-form label-width="80px">
          <el-form-item label="食用重量">
            <el-input-number v-model="configGrams" :min="1" :max="5000" :precision="0"
                             size="large" style="width: 100%" />
          </el-form-item>
          <el-form-item label="预计摄入">
            <span class="config-preview">{{ configCalories }} kcal</span>
          </el-form-item>
        </el-form>
        <div class="config-macros">
          蛋白 {{ configMacros.protein }}g · 碳水 {{ configMacros.carbs }}g · 脂肪 {{ configMacros.fat }}g
        </div>
      </div>
      <template #footer>
        <el-button @click="configVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmAdd">加入已选</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import { dietApi, foodApi, type FoodItem } from '../api'
import { useDateMarks } from '../utils/useDateMarks'

interface BasketFood {
  uid: number
  food: FoodItem
  grams: number
}

const route = useRoute()
const router = useRouter()
const isMobile = route.path.startsWith('/m')
const returnPath = isMobile ? '/m/nutrition' : '/nutrition'

const mealOptions = [
  { value: 'BREAKFAST', label: '早餐' },
  { value: 'LUNCH', label: '午餐' },
  { value: 'DINNER', label: '晚餐' },
  { value: 'SNACK', label: '加餐' },
]

const categoryStyles: Record<string, { icon: string; color: string }> = {
  主食: { icon: '🍚', color: '#f0a020' },
  蛋白质: { icon: '🍗', color: '#e56b6f' },
  蔬菜: { icon: '🥦', color: '#49a96b' },
  水果: { icon: '🍎', color: '#ef8b3e' },
  乳制品: { icon: '🥛', color: '#6aa7e8' },
  豆制品: { icon: '🫘', color: '#b58a5f' },
  坚果: { icon: '🥜', color: '#b07b4f' },
  调味: { icon: '🧂', color: '#a18a6b' },
  饮品: { icon: '🥤', color: '#4fb7c2' },
  零食: { icon: '🍪', color: '#d18b56' },
  油脂: { icon: '🫒', color: '#8a9b43' },
}
const categoryOrder = ['主食', '蛋白质', '蔬菜', '水果', '乳制品', '豆制品', '坚果', '调味', '饮品', '零食', '油脂']

function localDate(): string {
  const d = new Date()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${m}-${day}`
}

const today = localDate()
const recordDate = ref(typeof route.query.date === 'string' ? route.query.date : today)
const { loadMonth: loadMarkedDates, cellClassName, onPanelChange } = useDateMarks('diet')
const mealType = ref('BREAKFAST')
const keyword = ref('')
const category = ref('全部')
const foods = ref<FoodItem[]>([])
const loading = ref(false)
const saving = ref(false)
const basket = ref<BasketFood[]>([])
const configVisible = ref(false)
const configFood = ref<FoodItem>()
const configGrams = ref(100)

const categories = computed(() => {
  const values = Array.from(new Set(foods.value.map((f) => f.category)))
  values.sort((a, b) => {
    const ai = categoryOrder.indexOf(a)
    const bi = categoryOrder.indexOf(b)
    return (ai < 0 ? 99 : ai) - (bi < 0 ? 99 : bi)
  })
  return ['全部', ...values]
})
const filteredFoods = computed(() =>
  foods.value.filter((f) =>
    (category.value === '全部' || f.category === category.value)
    && (!keyword.value || f.name.includes(keyword.value.trim()))),
)
const configCalories = computed(() =>
  configFood.value ? round1(configFood.value.caloriesPer100g * configGrams.value / 100) : 0,
)
const configMacros = computed(() => configFood.value ? macrosOf(configFood.value, configGrams.value) : {
  protein: 0, carbs: 0, fat: 0,
})
const totals = computed(() => {
  let calories = 0
  let protein = 0
  let carbs = 0
  let fat = 0
  for (const item of basket.value) {
    calories += item.food.caloriesPer100g * item.grams / 100
    const macros = macrosOf(item.food, item.grams)
    protein += macros.protein
    carbs += macros.carbs
    fat += macros.fat
  }
  return {
    calories: round1(calories),
    protein: round1(protein),
    carbs: round1(carbs),
    fat: round1(fat),
  }
})

function categoryIcon(c: string): string {
  return categoryStyles[c]?.icon ?? '🍽️'
}

function categoryColor(c: string): string {
  return categoryStyles[c]?.color ?? '#7b8ca8'
}

function round1(value: number): number {
  return Math.round(value * 10) / 10
}

function macrosOf(food: FoodItem, grams: number) {
  return {
    protein: round1(food.proteinPer100g * grams / 100),
    carbs: round1(food.carbsPer100g * grams / 100),
    fat: round1(food.fatPer100g * grams / 100),
  }
}

function itemCalories(item: BasketFood): number {
  return round1(item.food.caloriesPer100g * item.grams / 100)
}

function itemMacro(item: BasketFood, key: 'protein' | 'carbs' | 'fat'): number {
  return macrosOf(item.food, item.grams)[key]
}

function disableFuture(date: Date): boolean {
  return date.getTime() > Date.now()
}

function openConfig(food: FoodItem) {
  configFood.value = food
  configGrams.value = 100
  configVisible.value = true
}

function confirmAdd() {
  if (!configFood.value) return
  basket.value.push({
    uid: Date.now() + Math.random(),
    food: configFood.value,
    grams: configGrams.value,
  })
  configVisible.value = false
}

function removeItem(uid: number) {
  basket.value = basket.value.filter((item) => item.uid !== uid)
}

function goBack() {
  router.push({ path: returnPath, query: { date: recordDate.value } })
}

async function loadFoods() {
  loading.value = true
  try {
    const res: any = await foodApi.list()
    foods.value = res.data ?? []
  } finally {
    loading.value = false
  }
}

async function saveAll() {
  if (!basket.value.length) {
    ElMessage.warning('请先选择食物')
    return
  }
  saving.value = true
  try {
    for (const item of basket.value) {
      await dietApi.add({
        recordDate: recordDate.value,
        mealType: mealType.value,
        foodId: item.food.id,
        amountGrams: item.grams,
      })
    }
    ElMessage.success(`已记录 ${basket.value.length} 项饮食`)
    router.push({ path: returnPath, query: { date: recordDate.value } })
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadFoods(), loadMarkedDates(recordDate.value)])
})
</script>

<style scoped>
.diet-picker-page { max-width: 1380px; margin: 0 auto; }
.back-row { margin-bottom: 8px; }
.back-row :deep(.el-button) { padding-left: 0; }
.setting-card { margin-bottom: 14px; }
.setting-row { display: flex; gap: 36px; align-items: center; flex-wrap: wrap; }
.setting-item { display: flex; align-items: center; gap: 10px; }
.setting-item > span { color: #606266; font-size: 13px; }
.picker-grid {
  display: grid; grid-template-columns: 120px minmax(0, 1fr) 330px;
  gap: 16px; align-items: start;
}
.category-panel {
  background: #fff; border-radius: 14px; padding: 8px;
  box-shadow: 0 1px 2px rgba(16, 24, 40, 0.05), 0 2px 10px rgba(16, 24, 40, 0.05);
}
.category-item {
  display: flex; align-items: center; gap: 8px; padding: 11px 12px;
  border-radius: 9px; color: #606266; font-size: 14px; cursor: pointer;
  transition: background 0.2s, color 0.2s;
}
.category-item:hover { background: #f5f7fb; }
.category-item.active { background: #ecf5ff; color: #409eff; font-weight: 600; }
.category-icon { font-size: 17px; }
.food-panel {
  background: #fff; border-radius: 14px; padding: 16px;
  box-shadow: 0 1px 2px rgba(16, 24, 40, 0.05), 0 2px 10px rgba(16, 24, 40, 0.05);
}
.food-grid {
  display: grid; grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px; margin-top: 16px; min-height: 220px;
}
.food-card {
  border: 1px solid #eef1f6; border-radius: 12px; padding: 14px;
  background: linear-gradient(180deg, #ffffff 0%, #fbfcff 100%);
  transition: border-color 0.2s, box-shadow 0.2s, transform 0.2s;
}
.food-card:hover {
  border-color: #c9dcff; box-shadow: 0 8px 22px rgba(64, 158, 255, 0.1);
  transform: translateY(-2px);
}
.food-card-head { display: flex; align-items: center; gap: 10px; }
.food-badge {
  width: 38px; height: 38px; border-radius: 10px; flex-shrink: 0;
  display: inline-flex; align-items: center; justify-content: center; font-size: 19px;
}
.food-title { flex: 1; min-width: 0; }
.food-name { font-size: 15px; font-weight: 600; color: #1f2329; }
.food-category { color: #9aa0aa; font-size: 12px; margin-top: 2px; }
.add-btn { flex-shrink: 0; }
.food-energy { margin-top: 12px; font-size: 21px; font-weight: 700; color: #409eff; }
.food-energy small { color: #999; font-size: 11px; font-weight: 400; }
.food-macros { display: flex; gap: 10px; flex-wrap: wrap; color: #8a8f99; font-size: 11px; margin-top: 4px; }
.basket-panel {
  position: sticky; top: 16px; background: #fff; border-radius: 14px; padding: 16px;
  box-shadow: 0 1px 2px rgba(16, 24, 40, 0.05), 0 8px 24px rgba(16, 24, 40, 0.06);
}
.basket-header { display: flex; justify-content: space-between; font-weight: 700; margin-bottom: 12px; }
.basket-count { color: #409eff; font-size: 13px; }
.basket-list { max-height: 390px; overflow-y: auto; }
.basket-item { padding: 11px 0; border-bottom: 1px solid #f1f3f7; }
.basket-item-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 8px; }
.basket-name { font-weight: 600; color: #1f2329; }
.basket-sub { color: #9aa0aa; font-size: 11px; margin-top: 2px; }
.basket-controls { display: flex; align-items: center; gap: 8px; margin-top: 9px; color: #777; font-size: 12px; }
.basket-nutrition { margin-top: 6px; color: #8a8f99; font-size: 11px; }
.basket-summary {
  margin-top: 14px; padding: 12px; background: #f7f9fd; border-radius: 10px;
}
.summary-line { display: flex; justify-content: space-between; color: #555; }
.summary-line b { color: #409eff; font-size: 19px; }
.summary-macros { margin-top: 5px; color: #8a8f99; font-size: 11px; }
.save-btn { width: 100%; margin-top: 14px; }
.config-energy { font-size: 26px; font-weight: 700; color: #409eff; margin-bottom: 14px; }
.config-energy small { font-size: 12px; color: #999; font-weight: 400; }
.config-preview { color: #409eff; font-weight: 700; font-size: 18px; }
.config-macros { color: #8a8f99; font-size: 12px; text-align: right; }
@media (max-width: 1100px) {
  .picker-grid { grid-template-columns: 100px minmax(0, 1fr); }
  .basket-panel { grid-column: 1 / -1; position: static; }
  .basket-list { max-height: none; }
}
@media (max-width: 700px) {
  .picker-grid { display: block; }
  .category-panel {
    display: flex; overflow-x: auto; gap: 4px; margin-bottom: 12px; padding: 6px;
  }
  .category-item { flex-shrink: 0; padding: 8px 12px; }
  .food-panel { padding: 12px; }
  .food-grid { grid-template-columns: 1fr; gap: 10px; }
  .basket-panel { margin-top: 12px; padding: 14px; }
  .setting-row { gap: 14px; }
  .setting-item { width: 100%; justify-content: space-between; }
  .setting-item :deep(.el-radio-group) { display: flex; }
}
</style>
