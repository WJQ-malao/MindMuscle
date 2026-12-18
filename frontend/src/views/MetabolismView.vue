<template>
  <div class="metabolism-page">
    <div class="back-row">
      <BackButton @click="goBack" />
    </div>

    <div class="mm-page-header">
      <h2>代谢计算</h2>
      <div class="sub">完善身体资料，计算基础代谢、日常消耗与每日营养目标</div>
      <div class="effective-tip">修改营养目标从今天开始生效，历史日期仍使用当时的目标。</div>
    </div>

    <el-card shadow="hover" class="metabolism-card">
      <template #header>
        <div class="card-header">
          <span>🎯 身体资料与营养目标</span>
          <el-button type="primary" text :loading="calculating" @click="calculateBudget">
            计算建议目标
          </el-button>
        </div>
      </template>

      <el-form label-width="104px" size="default" class="metabolism-form">
        <div class="form-section-title">身体资料</div>
        <el-form-item label="体重 (kg)">
          <el-input-number v-model="profileForm.weightKg" :min="20" :max="300" :precision="1"
                           style="width: 100%" />
        </el-form-item>
        <el-form-item label="身高 (cm)">
          <el-input-number v-model="profileForm.heightCm" :min="50" :max="250" :precision="1"
                           style="width: 100%" />
        </el-form-item>
        <el-form-item label="性别">
          <el-radio-group v-model="profileForm.gender">
            <el-radio value="MALE">男</el-radio>
            <el-radio value="FEMALE">女</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="出生日期">
          <el-date-picker v-model="profileForm.birthDate" type="date" value-format="YYYY-MM-DD"
                          :disabled-date="disableFuture" style="width: 100%" />
        </el-form-item>
        <el-form-item label="活动量">
          <el-select v-model="profileForm.activityLevel" placeholder="选择日常活动量" style="width: 100%">
            <el-option v-for="a in activityOptions" :key="a.value" :label="a.label" :value="a.value" />
          </el-select>
        </el-form-item>

        <div class="form-section-title goal-title">营养目标</div>
        <el-form-item label="目标类型">
          <el-radio-group v-model="goalForm.goalType" class="goal-type-group">
            <el-radio-button value="LOSE_FAT">减脂</el-radio-button>
            <el-radio-button value="MAINTAIN">维持体重</el-radio-button>
            <el-radio-button value="MUSCLE_GAIN">增肌</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="热量目标">
          <el-input-number v-model="goalForm.calorieTarget" :min="1" :precision="1"
                           style="width: 100%" />
        </el-form-item>
        <el-form-item label="蛋白质 (g)">
          <el-input-number v-model="goalForm.proteinTarget" :min="0" :precision="1"
                           style="width: 100%" />
        </el-form-item>
        <el-form-item label="碳水 (g)">
          <el-input-number v-model="goalForm.carbsTarget" :min="0" :precision="1"
                           style="width: 100%" />
        </el-form-item>
        <el-form-item label="脂肪 (g)">
          <el-input-number v-model="goalForm.fatTarget" :min="0" :precision="1"
                           style="width: 100%" />
        </el-form-item>
      </el-form>

      <el-alert v-if="budgetInfo" type="success" :closable="false" class="budget-info">
        <div class="budget-numbers">
          <div>
            <span>基础代谢</span>
            <b>{{ budgetInfo.bmr }}</b>
            <small>kcal</small>
          </div>
          <div>
            <span>日常消耗</span>
            <b>{{ budgetInfo.tdee }}</b>
            <small>kcal</small>
          </div>
        </div>
        <div class="budget-note">{{ budgetInfo.note }}</div>
      </el-alert>

      <div class="actions">
        <el-button type="primary" :loading="savingGoal" @click="saveTargets">保存并返回饮食营养</el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import { nutritionApi, userApi, type CalorieBudget } from '../api'
import BackButton from './BackButton.vue'
import { isMobilePath } from '../utils/route'

const route = useRoute()
const router = useRouter()
const isMobile = computed(() => isMobilePath(route.path))
const returnPath = computed(() => (isMobile.value ? '/m/nutrition' : '/nutrition'))

const activityOptions = [
  { value: 'SEDENTARY', label: '久坐，几乎不运动' },
  { value: 'LIGHT', label: '轻度活动，每周 1-3 次' },
  { value: 'MODERATE', label: '中度活动，每周 3-5 次' },
  { value: 'HIGH', label: '高强度活动，每周 6-7 次' },
  { value: 'VERY_HIGH', label: '极高强度或体力劳动' },
]

const calculating = ref(false)
const savingGoal = ref(false)
const budgetInfo = ref<CalorieBudget | null>(null)
const profileForm = reactive({
  weightKg: undefined as number | undefined,
  heightCm: 170 as number | undefined,
  gender: 'MALE' as string | undefined,
  birthDate: undefined as string | undefined,
  activityLevel: undefined as string | undefined,
})
const goalForm = reactive({
  goalType: 'MAINTAIN',
  calorieTarget: 2000,
  proteinTarget: 100,
  carbsTarget: 250,
  fatTarget: 55,
})

function disableFuture(date: Date): boolean {
  return date.getTime() > Date.now()
}

function goBack() {
  router.push(returnPath.value)
}

async function loadProfileAndGoal() {
  const [profileRes, goalRes]: any[] = await Promise.all([userApi.profile(), nutritionApi.goal()])
  const p = profileRes.data ?? {}
  profileForm.weightKg = p.weightKg ?? undefined
  profileForm.heightCm = p.heightCm ?? 170
  profileForm.gender = p.gender ?? 'MALE'
  profileForm.birthDate = p.birthDate ?? undefined
  profileForm.activityLevel = p.activityLevel ?? undefined
  const g = goalRes.data
  if (g) {
    goalForm.goalType = g.goalType
    goalForm.calorieTarget = g.calorieTarget
    goalForm.proteinTarget = g.proteinTarget
    goalForm.carbsTarget = g.carbsTarget
    goalForm.fatTarget = g.fatTarget
  }
}

function validateProfile(): boolean {
  if (!profileForm.weightKg || !profileForm.heightCm || !profileForm.gender
      || !profileForm.birthDate || !profileForm.activityLevel) {
    ElMessage.warning('请完整填写体重、身高、性别、出生日期和活动量')
    return false
  }
  return true
}

async function calculateBudget() {
  if (!validateProfile()) return
  calculating.value = true
  try {
    await userApi.updateProfile(profileForm)
    const res: any = await nutritionApi.budget(goalForm.goalType)
    budgetInfo.value = res.data
    goalForm.calorieTarget = res.data.calorieTarget
    goalForm.proteinTarget = res.data.proteinTarget
    goalForm.carbsTarget = res.data.carbsTarget
    goalForm.fatTarget = res.data.fatTarget
    ElMessage.success('已生成建议目标，确认后保存')
  } finally {
    calculating.value = false
  }
}

async function saveTargets() {
  if (!validateProfile()) return
  if (!goalForm.calorieTarget || goalForm.calorieTarget <= 0) {
    ElMessage.warning('请填写有效的热量目标')
    return
  }
  savingGoal.value = true
  try {
    await userApi.updateProfile(profileForm)
    await nutritionApi.saveGoal(goalForm)
    ElMessage.success('身体资料与营养目标已保存')
    router.push(returnPath.value)
  } finally {
    savingGoal.value = false
  }
}

onMounted(loadProfileAndGoal)
</script>

<style scoped>
.metabolism-page { max-width: 960px; margin: 0 auto; }
.back-row { margin-bottom: 8px; }
.back-row :deep(.el-button) { padding-left: 0; }
.effective-tip { color: #9aa0aa; font-size: 12px; margin-top: 7px; }
.metabolism-card { margin-bottom: 20px; border-radius: 16px; overflow: hidden; }
.card-header { display: flex; justify-content: space-between; align-items: center; gap: 12px; }
.card-header :deep(.el-button) {
  border-radius: 999px; padding: 8px 13px; color: #fff;
  background: linear-gradient(135deg, #4f7cff, #8b5cf6);
}
.metabolism-form { max-width: 680px; }
.goal-type-group { display: flex; width: 100%; }
.goal-type-group :deep(.el-radio-button) { flex: 1; }
.goal-type-group :deep(.el-radio-button__inner) { width: 100%; padding: 10px 16px; }
.form-section-title {
  margin: 4px 0 18px; padding-bottom: 8px; border-bottom: 1px solid #f0f1f4;
  color: #1f2329; font-size: 15px; font-weight: 700;
}
.goal-title { margin-top: 26px; }
.budget-info { margin-top: 6px; line-height: 1.7; }
.budget-numbers { display: flex; gap: 42px; flex-wrap: wrap; }
.budget-numbers > div { display: flex; align-items: baseline; gap: 6px; }
.budget-numbers span { color: #5d7a62; }
.budget-numbers b { font-size: 24px; color: #2f7d3d; }
.budget-numbers small { color: #6b8a70; }
.budget-note { margin-top: 8px; font-size: 12px; }
.actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 16px; }
@media (max-width: 600px) {
  .metabolism-page { max-width: none; }
  .metabolism-page :deep(.mm-page-header h2) { font-size: 22px; margin-bottom: 8px; }
  .metabolism-page :deep(.mm-page-header .sub) { font-size: 12px; line-height: 1.6; }
  .effective-tip { line-height: 1.6; }
  .metabolism-card { border-radius: 14px; }
  .metabolism-card :deep(.el-card__header) { padding: 14px; }
  .metabolism-card :deep(.el-card__body) { padding: 16px 14px; }
  .card-header { align-items: flex-start; }
  .card-header > span { font-size: 14px; line-height: 1.6; }
  .card-header :deep(.el-button) { padding: 7px 10px; font-size: 12px; flex-shrink: 0; }
  .metabolism-form { max-width: none; }
  .metabolism-form :deep(.el-form-item) { display: block; margin-bottom: 15px; }
  .metabolism-form :deep(.el-form-item__label) {
    width: 100% !important; height: auto; margin-bottom: 6px;
    text-align: left; font-size: 13px; color: #606266; line-height: 1.4;
  }
  .metabolism-form :deep(.el-form-item__content) { margin-left: 0 !important; }
  .metabolism-form :deep(.el-input__inner) { font-size: 16px; }
  .form-section-title { margin-bottom: 12px; padding: 0 0 0 9px; border: 0; border-left: 3px solid #667eea; }
  .goal-title { margin-top: 22px; }
  .goal-type-group :deep(.el-radio-button__inner) { padding: 10px 6px; font-size: 12px; }
  .budget-numbers { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
  .budget-numbers > div { justify-content: center; }
  .actions { flex-direction: column-reverse; position: sticky; bottom: 8px; z-index: 10; }
  .actions .el-button { width: 100%; margin-left: 0; border-radius: 12px; box-shadow: 0 6px 18px rgba(79,124,255,.25); }
}
</style>
