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
                          :cell-class-name="cellClassName" @panel-change="onPanelChange"
                          @change="loadTodayRecords" />
        </div>
        <div class="setting-item">
          <span>餐次</span>
          <div class="meal-tabs">
            <button v-for="m in mealOptions" :key="m.value" type="button"
                    :class="{ active: mealType === m.value }" @pointerup="selectMeal(m.value)"
                    @keyup.enter="selectMeal(m.value)">
              {{ m.label }}
            </button>
          </div>
        </div>
      </div>
    </el-card>

    <el-card v-if="visibleTodayRecords.length" shadow="never" class="today-records-card">
      <div class="today-records-title">当日已记录 <span>{{ visibleTodayRecords.length }} 项</span></div>
      <div v-for="record in visibleTodayRecords" :key="record.id" class="today-record-item">
        <span>{{ mealLabel(record.mealType) }} · {{ record.foodName }} · {{ record.amountGrams }}g</span>
        <span>{{ record.calories }} kcal</span>
      </div>
    </el-card>
    <el-card v-else shadow="never" class="today-records-card">
      <div class="today-records-title">当日已记录 <span>0 项</span></div>
      <div class="today-records-empty">当前餐次暂无饮食记录</div>
    </el-card>

    <div class="picker-grid">
      <aside class="category-panel">
        <button class="custom-food-add" @click="customVisible = true">＋ 新增</button>
        <div v-for="c in categories" :key="c" class="category-item"
             :class="{ active: category === c }" @click="category = c">
          <span class="category-icon">{{ categoryIcon(c) }}</span>
          <span>{{ c }}</span>
        </div>
      </aside>

      <section class="food-panel">
        <div class="food-search-row">
          <el-input v-model="keyword" placeholder="搜索食物名称" clearable size="large">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-button type="primary" plain size="large" class="recognize-btn"
                     :loading="recognizing" @click="imageInput?.click()">
            拍照/上传识别
          </el-button>
          <input ref="imageInput" type="file" accept="image/jpeg,image/png,image/webp"
                 class="image-input" @change="onImageSelected" />
        </div>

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

    <el-dialog v-model="customVisible" title="新增个人自定义食物" width="480px"
               class="custom-food-dialog" append-to-body>
      <el-form label-width="110px">
        <el-form-item label="食物名称" required>
          <el-input v-model="customForm.name" maxlength="150" placeholder="例如：自制燕麦杯" />
        </el-form-item>
        <el-form-item label="热量(kcal/100g)" required>
          <el-input-number v-model="customForm.caloriesPer100g" :min="0" :max="2000" :precision="1" style="width:100%" />
        </el-form-item>
        <el-form-item label="蛋白质(g)" required>
          <el-input-number v-model="customForm.proteinPer100g" :min="0" :max="100" :precision="1" style="width:100%" />
        </el-form-item>
        <el-form-item label="碳水(g)" required>
          <el-input-number v-model="customForm.carbsPer100g" :min="0" :max="100" :precision="1" style="width:100%" />
        </el-form-item>
        <el-form-item label="脂肪(g)" required>
          <el-input-number v-model="customForm.fatPer100g" :min="0" :max="100" :precision="1" style="width:100%" />
        </el-form-item>
      </el-form>
      <div class="custom-tip">仅你自己可见，可在“自定义”分类中重复使用。</div>
      <template #footer>
        <el-button @click="customVisible = false">取消</el-button>
        <el-button type="primary" :loading="customSaving" @click="createCustomFood">保存到个人食物库</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="recognitionVisible" title="AI 食物识别" width="620px"
               class="recognition-dialog" append-to-body @close="clearRecognition">
      <img v-if="previewUrl" :src="previewUrl" class="recognition-preview" alt="待识别食物" />
      <div class="recognition-tip">识别与份量均为 AI 估算，请确认后再加入；未匹配食物只保存到本次饮食，不进入个人食物库。</div>
      <div v-for="(item, index) in recognitionFoods" :key="index" class="recognition-item">
        <div class="recognition-item-head">
          <div>
            <b>{{ item.recognizedName }}</b>
            <span class="confidence">置信度 {{ Math.round(item.confidence * 100) }}%</span>
          </div>
          <el-tag v-if="item.matchedFood" type="success">已匹配：{{ item.matchedFood.name }}</el-tag>
          <el-tag v-else type="warning">食物库暂无匹配</el-tag>
        </div>
        <div class="recognition-controls">
          <span>估计重量</span>
          <el-input-number v-model="item.estimatedGrams" :min="1" :max="2000" :precision="0" size="small" />
          <span>g</span>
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
        <el-button type="primary" size="small" @click="addRecognizedFood(item)">确认并加入已选</el-button>
      </div>
      <el-empty v-if="!recognitionFoods.length" :image-size="60" description="没有识别出食物，请换一张清晰图片" />
    </el-dialog>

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
import { dietApi, foodApi, type DietRecord, type FoodItem, type FoodRecognitionItem } from '../api'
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
  { value: 'ALL', label: '全部' },
  { value: 'BREAKFAST', label: '早餐' },
  { value: 'LUNCH', label: '午餐' },
  { value: 'DINNER', label: '晚餐' },
  { value: 'SNACK', label: '加餐' },
]

const categoryStyles: Record<string, { icon: string; color: string }> = {
  自定义: { icon: '✏️', color: '#8b7cf6' },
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
const mealType = ref('ALL')
const recordMealType = ref('BREAKFAST')
const todayRecords = ref<DietRecord[]>([])
const keyword = ref('')
const category = ref('全部')
const foods = ref<FoodItem[]>([])
const loading = ref(false)
const saving = ref(false)
const basket = ref<BasketFood[]>([])
const configVisible = ref(false)
const configFood = ref<FoodItem>()
const configGrams = ref(100)
const imageInput = ref<HTMLInputElement>()
const recognizing = ref(false)
const recognitionVisible = ref(false)
const recognitionFoods = ref<FoodRecognitionItem[]>([])
const previewUrl = ref('')
const customVisible = ref(false)
const customSaving = ref(false)
const customForm = ref({
  name: '',
  caloriesPer100g: 0,
  proteinPer100g: 0,
  carbsPer100g: 0,
  fatPer100g: 0,
})

const categories = computed(() => {
  const values = Array.from(new Set(foods.value.map((f) => f.category)))
  values.sort((a, b) => {
    const ai = categoryOrder.indexOf(a)
    const bi = categoryOrder.indexOf(b)
    return (ai < 0 ? 99 : ai) - (bi < 0 ? 99 : bi)
  })
  return ['全部', '自定义', ...values.filter((c) => c !== '自定义')]
})
const filteredFoods = computed(() =>
  foods.value.filter((f) =>
    (category.value === '全部' || f.category === category.value)
    && (!keyword.value || f.name.includes(keyword.value.trim()))),
)
const visibleTodayRecords = computed(() =>
  mealType.value === 'ALL'
    ? todayRecords.value
    : todayRecords.value.filter((record) => record.mealType === mealType.value),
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

function selectMeal(value: string) {
  mealType.value = value
  if (value !== 'ALL') recordMealType.value = value
}

function mealLabel(value: string): string {
  return mealOptions.find((item) => item.value === value)?.label ?? value
}

async function loadTodayRecords() {
  const res: any = await dietApi.list(recordDate.value)
  todayRecords.value = res.data ?? []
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

async function onImageSelected(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  if (file.size > 20 * 1024 * 1024) {
    ElMessage.warning('原始图片不能超过 20MB')
    input.value = ''
    return
  }
  recognizing.value = true
  try {
    const compressed = await compressImage(file)
    previewUrl.value = URL.createObjectURL(compressed)
    const res: any = await foodApi.recognize(compressed)
    recognitionFoods.value = res.data?.foods ?? []
    recognitionVisible.value = true
  } catch (e) {
    console.error(e)
  } finally {
    recognizing.value = false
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

function addRecognizedFood(item: FoodRecognitionItem) {
  const food: FoodItem = item.matchedFood ?? {
    id: 0,
    name: item.recognizedName,
    category: '自定义',
    icon: '🍽️',
    caloriesPer100g: item.caloriesPer100g ?? 0,
    proteinPer100g: item.proteinPer100g ?? 0,
    carbsPer100g: item.carbsPer100g ?? 0,
    fatPer100g: item.fatPer100g ?? 0,
    dataSource: 'AI 一次性估算',
    custom: true,
  }
  basket.value.push({
    uid: Date.now() + Math.random(),
    food,
    grams: Math.round(item.estimatedGrams),
  })
  recognitionVisible.value = false
  ElMessage.success('已加入已选食物，保存后才会写入饮食记录')
}

async function createCustomFood() {
  if (!customForm.value.name.trim()) {
    ElMessage.warning('请输入食物名称')
    return
  }
  customSaving.value = true
  try {
    const res: any = await foodApi.createCustom(customForm.value)
    foods.value.unshift(res.data)
    category.value = '自定义'
    customVisible.value = false
    customForm.value.name = ''
    ElMessage.success('已保存到个人食物库')
  } finally {
    customSaving.value = false
  }
}

function clearRecognition() {
  recognitionFoods.value = []
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  previewUrl.value = ''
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
        mealType: recordMealType.value,
        foodId: item.food.custom ? (item.food.id || null) : item.food.id,
        custom: item.food.custom === true,
        customFood: item.food.custom && !item.food.id ? {
          name: item.food.name,
          icon: item.food.icon,
          caloriesPer100g: item.food.caloriesPer100g,
          proteinPer100g: item.food.proteinPer100g,
          carbsPer100g: item.food.carbsPer100g,
          fatPer100g: item.food.fatPer100g,
        } : null,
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
  await Promise.all([loadFoods(), loadMarkedDates(recordDate.value), loadTodayRecords()])
})
</script>

<style scoped>
.diet-picker-page { max-width: 1380px; margin: 0 auto; }
.back-row { margin-bottom: 8px; }
.back-row :deep(.el-button) { padding-left: 0; }
.setting-card { margin-bottom: 14px; }
.today-records-card { margin-bottom: 14px; }
.today-records-title { font-weight: 700; margin-bottom: 6px; }
.today-records-title span { color: #409eff; font-size: 12px; font-weight: 400; }
.today-record-item {
  display: flex; justify-content: space-between; gap: 12px; padding: 8px 0;
  border-bottom: 1px solid #f1f3f7; color: #606266; font-size: 13px;
}
.today-record-item:last-child { border-bottom: 0; }
.today-records-empty { color: #9aa0aa; font-size: 12px; padding: 6px 0; }
.setting-row { display: flex; gap: 36px; align-items: center; flex-wrap: wrap; }
.setting-item { display: flex; align-items: center; gap: 10px; }
.setting-item > span { color: #606266; font-size: 13px; }
.meal-tabs { display: flex; border: 1px solid #dcdfe6; border-radius: 7px; overflow: hidden; }
.meal-tabs button {
  border: 0; border-right: 1px solid #dcdfe6; background: #fff; color: #606266;
  padding: 9px 18px; cursor: pointer; transition: background 0.2s, color 0.2s;
}
.meal-tabs button:last-child { border-right: 0; }
.meal-tabs button.active { background: #409eff; color: #fff; }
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
.custom-food-add {
  width: 100%; margin-bottom: 6px; padding: 8px 4px; border: 1px dashed #b8c7e6;
  border-radius: 8px; background: #f8faff; color: #409eff; cursor: pointer;
}
.custom-tip { color: #8a8f99; font-size: 12px; text-align: right; }
.food-panel {
  background: #fff; border-radius: 14px; padding: 16px;
  box-shadow: 0 1px 2px rgba(16, 24, 40, 0.05), 0 2px 10px rgba(16, 24, 40, 0.05);
}
.food-search-row { display: flex; gap: 10px; align-items: center; }
.food-search-row :deep(.el-input) { flex: 1; }
.recognize-btn { flex-shrink: 0; }
.image-input { display: none; }
.recognition-preview { display: block; max-width: 100%; max-height: 220px; margin: 0 auto 10px; border-radius: 10px; }
.recognition-tip { margin-bottom: 12px; color: #8a8f99; font-size: 12px; }
.recognition-item { padding: 14px 0; border-top: 1px solid #eef1f6; }
.recognition-item-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 10px; }
.confidence { margin-left: 10px; color: #9aa0aa; font-size: 12px; }
.recognition-controls { display: flex; align-items: center; gap: 8px; margin-top: 12px; font-size: 13px; }
.recognition-nutrition { margin: 10px 0; color: #606266; font-size: 13px; line-height: 1.7; }
.recognition-note { margin-bottom: 10px; color: #9aa0aa; font-size: 12px; }
:global(.recognition-dialog), :global(.custom-food-dialog) { max-width: 92vw; }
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
  .picker-grid {
    display: grid; grid-template-columns: 82px minmax(0, 1fr);
    gap: 10px; align-items: start;
  }
  .category-panel {
    display: block; margin: 0; padding: 6px; width: auto;
    grid-column: 1; grid-row: 2;
  }
  .category-item { padding: 9px 6px; font-size: 12px; gap: 5px; white-space: nowrap; }
  .category-icon { font-size: 15px; }
  .food-panel { padding: 10px; grid-column: 2; grid-row: 2; }
  .food-grid { grid-template-columns: 1fr; gap: 10px; }
  .food-card { padding: 10px; }
  .food-name { font-size: 14px; }
  .food-energy { font-size: 18px; }
  .basket-panel {
    margin: 0 0 2px; padding: 14px;
    grid-column: 1 / -1; grid-row: 1;
  }
  .setting-row { gap: 14px; }
  .setting-item { width: 100%; justify-content: space-between; }
  .setting-item .meal-tabs { flex: 1; overflow-x: auto; }
  .meal-tabs button { flex: 1; min-width: 56px; padding: 8px 10px; }
}
</style>
