<template>
  <el-card shadow="hover">
    <AdminPageHeader
      title="动作分析配置"
      description="算法由 Python 提供，这里只维护参数和错误规则。AI 生成的配置默认未启用，验证后再启用。"
      :back-to="isMobilePath($route.path) ? '/m/admin/ai/exercise' : '/admin/ai/exercise'"
    >
      <template #actions><el-button @click="load">刷新</el-button></template>
    </AdminPageHeader>

    <div class="toolbar">
      <el-select v-model="filterCategory" placeholder="全部分类" clearable @change="onFilterChange">
        <el-option value="无氧" label="无氧（力量）" />
        <el-option value="有氧" label="有氧" />
      </el-select>
      <el-select v-if="filterCategory !== '有氧'" v-model="filterGroup" placeholder="全部部位" clearable>
        <el-option v-for="group in muscleOptions" :key="group" :label="group" :value="group" />
      </el-select>
      <el-select v-model="filterStatus" placeholder="全部状态" clearable>
        <el-option value="ENABLED" label="已启用" />
        <el-option value="NOT_ENABLED" label="未启用（含未配置）" />
      </el-select>
      <el-button @click="resetFilters">重置</el-button>
      <span class="count-tip">共 {{ filteredRows.length }} 个动作</span>
    </div>

    <div v-for="section in sections" :key="section.title" class="group-section" v-loading="loading">
      <div class="group-title">
        <span class="group-badge" :class="section.title === '有氧' ? 'aerobic' : 'anaerobic'">
          {{ section.title === '有氧' ? '有氧' : section.title === '扩展' ? '扩展' : '无氧' }}
        </span>
        {{ section.title }}<span class="group-count">{{ section.items.length }} 个</span>
      </div>
      <el-table :data="section.items" row-key="key">
        <el-table-column prop="name" label="动作" min-width="150" fixed="left">
          <template #default="{ row }">
            <div>{{ row.name }}</div>
            <div class="action-tags">
              <el-tag size="small" :type="row.config ? 'primary' : 'info'">
                {{ row.config ? '已配置' : '未配置' }}
              </el-tag>
              <el-tag size="small" :type="statusType(row.config?.status)">
                {{ isExcluded(row.name) ? '不支持' : statusName(row.config?.status) }}
              </el-tag>
              <el-switch
                :model-value="row.config?.status === 'ENABLED'"
                :disabled="!row.config || isExcluded(row.name)"
                :loading="togglingId === row.config?.id"
                inline-prompt
                active-text="启用"
                inactive-text="关闭"
                @change="toggleEnabled(row, $event)"
              />
            </div>
          </template>
        </el-table-column>
        <el-table-column v-if="!isMobile" prop="muscleGroup" label="分类" width="90" />
        <el-table-column v-if="!isMobile" label="算法" min-width="170">
          <template #default="{ row }">{{ algorithmName(row.config?.algorithm) }}</template>
        </el-table-column>
        <el-table-column v-if="!isMobile" label="来源" width="100">
          <template #default="{ row }">{{ sourceName(row.config?.source) }}</template>
        </el-table-column>
        <el-table-column v-if="!isMobile" label="版本" width="75">
          <template #default="{ row }">{{ row.config?.ruleVersion ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" :width="isMobile ? 200 : 235" fixed="right">
          <template #default="{ row }">
            <el-tag v-if="isExcluded(row.name)" type="info">复杂动作暂不支持</el-tag>
            <template v-else>
              <el-button size="small" @click="openEditor(row)">
                {{ row.config ? '编辑配置' : '手动配置' }}
              </el-button>
              <el-button v-if="!row.config && row.exerciseId" size="small" type="primary" plain
                         :loading="generatingId === row.exerciseId" @click="generate(row)">
                AI 生成草稿
              </el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
    </div>
    <el-empty v-if="!sections.length && !loading" description="没有符合条件的动作" />

    <el-dialog v-model="editorVisible" :title="`动作分析配置 · ${currentRow?.name ?? ''}`"
               width="940px" class="analysis-config-dialog" destroy-on-close>
      <el-alert type="warning" :closable="false" show-icon
                title="启用前请使用真实训练视频验证计数、错误提示和评分；不建议直接启用未经验证的 AI 草稿。" />
      <el-form label-width="110px" class="config-form">
        <el-row :gutter="16">
          <el-col :md="12" :xs="24">
            <el-form-item label="主算法">
              <el-select v-model="form.algorithm" style="width: 100%" @change="onAlgorithmChange">
                <el-option label="关节屈伸周期" value="JOINT_ANGLE_CYCLE" />
                <el-option label="展开收回周期" value="OPEN_CLOSE_CYCLE" />
                <el-option label="保持时长" value="HOLD_DURATION" />
                <el-option label="旋转周期" value="ROTATION_CYCLE" />
                <el-option label="左右交替周期" value="ALTERNATING_CYCLE" />
                <el-option label="脚步／跳跃周期" value="STEP_CYCLE" />
                <el-option label="关键点位移周期" value="DISPLACEMENT_CYCLE" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :md="12" :xs="24">
            <el-form-item label="配置状态">
              <el-select v-model="form.status" style="width: 100%">
                <el-option label="未启用（不开放分析）" value="DISABLED" />
                <el-option label="启用（开放分析）" value="ENABLED" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <template v-if="['JOINT_ANGLE_CYCLE', 'ALTERNATING_CYCLE'].includes(form.algorithm)">
          <el-row :gutter="16">
            <el-col :md="12" :xs="24">
              <el-form-item label="检测关节">
                <el-select v-model="form.params.joint" style="width: 100%">
                  <el-option v-for="(label, code) in jointNames" :key="code" :label="label" :value="code" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :md="12" :xs="24">
              <el-form-item label="动作方向">
                <el-select v-model="form.params.direction" style="width: 100%">
                  <el-option label="角度减小后回升" value="DECREASE_INCREASE" />
                  <el-option label="角度增大后回落" value="INCREASE_DECREASE" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :md="8" :xs="12">
              <el-form-item label="进入阈值 °">
                <el-input-number v-model="form.params.enterThreshold" :min="0" :max="180" />
              </el-form-item>
            </el-col>
            <el-col :md="8" :xs="12">
              <el-form-item label="完成阈值 °">
                <el-input-number v-model="form.params.exitThreshold" :min="0" :max="180" />
              </el-form-item>
            </el-col>
            <el-col :md="8" :xs="12">
              <el-form-item label="最少帧数">
                <el-input-number v-model="form.params.minFrames" :min="1" :max="100" :precision="0" />
              </el-form-item>
            </el-col>
          </el-row>
        </template>
        <template v-else-if="form.algorithm === 'OPEN_CLOSE_CYCLE'">
          <el-row :gutter="16">
            <el-col :md="6" :xs="12">
              <el-form-item label="展开阈值">
                <el-input-number v-model="form.params.openThreshold" :min="0" :max="20" :step="0.05" />
              </el-form-item>
            </el-col>
            <el-col :md="6" :xs="12">
              <el-form-item label="收回阈值">
                <el-input-number v-model="form.params.closeThreshold" :min="0" :max="20" :step="0.05" />
              </el-form-item>
            </el-col>
            <el-col :md="6" :xs="12">
              <el-form-item label="手腕余量">
                <el-input-number v-model="form.params.wristAboveShoulderMargin" :min="0" :max="1" :step="0.01" />
              </el-form-item>
            </el-col>
            <el-col :md="6" :xs="12">
              <el-form-item label="最少帧数">
                <el-input-number v-model="form.params.minFrames" :min="1" :max="100" :precision="0" />
              </el-form-item>
            </el-col>
          </el-row>
        </template>
        <template v-else-if="form.algorithm === 'HOLD_DURATION'">
          <el-row :gutter="16">
            <el-col :md="8" :xs="12">
              <el-form-item label="目标最小角度 °"><el-input-number v-model="form.params.targetMin" :min="0" :max="180" /></el-form-item>
            </el-col>
            <el-col :md="8" :xs="12">
              <el-form-item label="目标最大角度 °"><el-input-number v-model="form.params.targetMax" :min="0" :max="180" /></el-form-item>
            </el-col>
            <el-col :md="8" :xs="12">
              <el-form-item label="最短保持秒数"><el-input-number v-model="form.params.minHoldSeconds" :min="0.1" :max="10" :step="0.1" /></el-form-item>
            </el-col>
          </el-row>
        </template>
        <template v-else-if="form.algorithm === 'ROTATION_CYCLE'">
          <el-row :gutter="16">
            <el-col :md="8" :xs="12">
              <el-form-item label="旋转进入阈值"><el-input-number v-model="form.params.enterThreshold" :min="0.001" :max="5" :step="0.01" /></el-form-item>
            </el-col>
            <el-col :md="8" :xs="12">
              <el-form-item label="回正阈值"><el-input-number v-model="form.params.exitThreshold" :min="0" :max="5" :step="0.01" /></el-form-item>
            </el-col>
            <el-col :md="8" :xs="12">
              <el-form-item label="最少帧数"><el-input-number v-model="form.params.minFrames" :min="1" :max="100" :precision="0" /></el-form-item>
            </el-col>
          </el-row>
        </template>
        <template v-else-if="form.algorithm === 'DISPLACEMENT_CYCLE'">
          <el-row :gutter="16">
            <el-col :md="12" :xs="24">
              <el-form-item label="跟踪部位">
                <el-select v-model="form.params.landmark" style="width: 100%">
                  <el-option label="手腕" value="WRIST" /><el-option label="髋部" value="HIP" />
                  <el-option label="膝盖" value="KNEE" /><el-option label="脚踝" value="ANKLE" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :md="12" :xs="24">
              <el-form-item label="位移方向">
                <el-select v-model="form.params.direction" style="width: 100%">
                  <el-option label="上移后复位" value="UP_DOWN" /><el-option label="下移后复位" value="DOWN_UP" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :md="8" :xs="12">
              <el-form-item label="位移进入阈值"><el-input-number v-model="form.params.enterDisplacement" :min="0.001" :max="1" :step="0.01" /></el-form-item>
            </el-col>
            <el-col :md="8" :xs="12">
              <el-form-item label="复位阈值"><el-input-number v-model="form.params.exitDisplacement" :min="0" :max="1" :step="0.01" /></el-form-item>
            </el-col>
            <el-col :md="8" :xs="12">
              <el-form-item label="最少帧数"><el-input-number v-model="form.params.minFrames" :min="1" :max="100" :precision="0" /></el-form-item>
            </el-col>
          </el-row>
        </template>
        <template v-else-if="form.algorithm === 'STEP_CYCLE'">
          <el-row :gutter="16">
            <el-col :md="12" :xs="24">
              <el-form-item label="脚步模式">
                <el-select v-model="form.params.mode" style="width: 100%">
                  <el-option label="左右交替（跑步）" value="ALTERNATING" /><el-option label="双脚同步（跳绳）" value="SIMULTANEOUS" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :md="12" :xs="24">
              <el-form-item label="最短动作间隔秒"><el-input-number v-model="form.params.minIntervalSeconds" :min="0" :max="10" :step="0.05" /></el-form-item>
            </el-col>
            <el-col :md="8" :xs="12">
              <el-form-item label="抬脚进入阈值"><el-input-number v-model="form.params.enterHeight" :min="0.001" :max="1" :step="0.01" /></el-form-item>
            </el-col>
            <el-col :md="8" :xs="12">
              <el-form-item label="落脚复位阈值"><el-input-number v-model="form.params.exitHeight" :min="0" :max="1" :step="0.01" /></el-form-item>
            </el-col>
            <el-col :md="8" :xs="12">
              <el-form-item label="最少帧数"><el-input-number v-model="form.params.minFrames" :min="1" :max="100" :precision="0" /></el-form-item>
            </el-col>
          </el-row>
        </template>

        <el-form-item label="推荐拍摄角度">
          <el-input v-model="form.recommendedView" maxlength="255" placeholder="例如：侧面全身，肩、肘和腕保持可见" />
        </el-form-item>

        <el-form-item label="错误规则">
          <div class="rules-wrap">
            <div class="rules-heading">
              <span>满足条件时触发提示并按每次动作扣分</span>
              <el-button size="small" @click="addRule">添加规则</el-button>
            </div>
            <el-empty v-if="!form.rules.length" description="暂无错误规则，仅进行动作计数" :image-size="60" />
            <div v-for="(rule, index) in form.rules" :key="index" class="rule-row">
              <el-select v-model="rule.metric" placeholder="指标">
                <el-option v-for="(label, code) in availableMetrics" :key="code" :label="label" :value="code" />
              </el-select>
              <el-select v-model="rule.operator">
                <el-option v-for="operator in ['>', '>=', '<', '<=']" :key="operator" :label="operator" :value="operator" />
              </el-select>
              <el-input-number v-model="rule.threshold" :min="-1000" :max="1000" controls-position="right" />
              <el-input v-model="rule.message" maxlength="100" placeholder="错误提示" />
              <el-input-number v-model="rule.deduct" :min="0" :max="100" controls-position="right" />
              <el-button type="danger" link @click="form.rules.splice(index, 1)">删除</el-button>
            </div>
            <div v-if="form.rules.length" class="rule-labels">
              <span>指标</span><span>比较</span><span>阈值</span><span>提示</span><span>扣分/次</span><span />
            </div>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editorVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存配置</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  adminExerciseAnalysisApi,
  exerciseApi,
  type AnalysisConfigPayload,
  type AnalysisRule,
  type Exercise,
  type ExerciseAnalysisConfig,
} from '../api'
import AdminPageHeader from './AdminPageHeader.vue'
import { isMobilePath } from '../utils/route'

interface ConfigRow {
  key: string
  exerciseId: number | null
  name: string
  muscleGroup: string
  config?: ExerciseAnalysisConfig
}

const loading = ref(false)
const saving = ref(false)
const generatingId = ref<number>()
const togglingId = ref<number>()
const exercises = ref<Exercise[]>([])
const configs = ref<ExerciseAnalysisConfig[]>([])
const editorVisible = ref(false)
const currentRow = ref<ConfigRow>()
const editingConfig = ref<ExerciseAnalysisConfig>()
const isMobile = window.innerWidth < 768
const muscleOptions = ['胸', '背', '腿', '肩', '手臂', '核心']
const excludedExercises = ['波比跳', 'HIIT循环', '游泳']
const filterCategory = ref('')
const filterGroup = ref('')
const filterStatus = ref('')

const jointNames = {
  ELBOW: '肘关节', SHOULDER: '肩关节', HIP: '髋关节', KNEE: '膝关节', ANKLE: '踝关节',
}
const jointMetricNames = {
  minAngle: '最小关节角度', maxAngle: '最大关节角度', angleRange: '角度变化幅度',
  bodyAngle: '身体直线角度', leftRightAngleDiff: '左右关节角度差', durationSeconds: '单次动作耗时（秒）',
}
const openMetricNames = {
  maxValue: '最大展开幅度', minValue: '最小展开幅度', valueRange: '展开变化幅度', durationSeconds: '单次动作耗时（秒）',
}
const alternatingMetricNames = { ...jointMetricNames, sequenceError: '同侧连续动作（1 为是）' }
const displacementMetricNames = {
  maxValue: '最大位置值', minValue: '最小位置值', valueRange: '位置变化幅度',
  maxDisplacement: '最大位移幅度', durationSeconds: '单次动作耗时（秒）',
}
const rotationMetricNames = {
  maxValue: '最大旋转值', minValue: '最小旋转值', valueRange: '旋转变化幅度',
  sequenceError: '同侧连续旋转（1 为是）', durationSeconds: '单次动作耗时（秒）',
}
const stepMetricNames = {
  maxValue: '最大抬脚高度', minValue: '最小抬脚高度', valueRange: '抬脚变化幅度',
  maxDisplacement: '最大抬脚高度', sequenceError: '同侧连续动作（1 为是）', durationSeconds: '单次动作耗时（秒）',
}

const form = reactive({
  algorithm: 'JOINT_ANGLE_CYCLE',
  status: 'DISABLED',
  recommendedView: '',
  params: {
    joint: 'ELBOW', direction: 'DECREASE_INCREASE', enterThreshold: 135,
    exitThreshold: 155, minFrames: 2, openThreshold: 1.05, closeThreshold: 0.8,
    wristAboveShoulderMargin: 0.04, targetMin: 160, targetMax: 180, minHoldSeconds: 1,
    landmark: 'HIP', enterDisplacement: 0.08, exitDisplacement: 0.03,
    mode: 'ALTERNATING', enterHeight: 0.08, exitHeight: 0.03, minIntervalSeconds: 0.2,
  },
  rules: [] as AnalysisRule[],
})

const availableMetrics = computed(() => {
  if (form.algorithm === 'JOINT_ANGLE_CYCLE') return jointMetricNames
  if (form.algorithm === 'ALTERNATING_CYCLE') return alternatingMetricNames
  if (form.algorithm === 'DISPLACEMENT_CYCLE') return displacementMetricNames
  if (form.algorithm === 'ROTATION_CYCLE') return rotationMetricNames
  if (form.algorithm === 'STEP_CYCLE') return stepMetricNames
  return openMetricNames
})

const rows = computed<ConfigRow[]>(() => {
  const result = exercises.value.map((exercise) => ({
    key: `exercise-${exercise.id}`,
    exerciseId: exercise.id,
    name: exercise.name,
    muscleGroup: exercise.muscleGroup,
    config: configs.value.find((config) => config.exerciseId === exercise.id),
  }))
  for (const config of configs.value.filter((item) => item.exerciseId === null)) {
    result.push({
      key: `config-${config.id}`, exerciseId: null, name: config.exerciseName,
      muscleGroup: '扩展', config,
    })
  }
  return result
})

const filteredRows = computed(() => rows.value.filter((row) => {
  if (filterCategory.value === '有氧' && row.muscleGroup !== '有氧') return false
  if (filterCategory.value === '无氧' && ['有氧', '扩展'].includes(row.muscleGroup)) return false
  if (filterGroup.value && row.muscleGroup !== filterGroup.value) return false
  if (filterStatus.value === 'ENABLED' && row.config?.status !== 'ENABLED') return false
  if (filterStatus.value === 'NOT_ENABLED' && row.config?.status === 'ENABLED') return false
  return true
}))

const sections = computed(() => {
  const result: { title: string; items: ConfigRow[] }[] = []
  const add = (title: string, group: string) => {
    const items = filteredRows.value.filter((row) => row.muscleGroup === group)
    if (items.length) result.push({ title, items })
  }
  add('有氧', '有氧')
  for (const group of muscleOptions) add(group, group)
  add('扩展', '扩展')
  return result
})

function onFilterChange() {
  filterGroup.value = ''
}

function resetFilters() {
  filterCategory.value = ''
  filterGroup.value = ''
  filterStatus.value = ''
}

function isExcluded(name: string) {
  return excludedExercises.includes(name)
}

function algorithmName(value?: string) {
  const names: Record<string, string> = {
    JOINT_ANGLE_CYCLE: '关节屈伸周期', OPEN_CLOSE_CYCLE: '展开收回周期',
    HOLD_DURATION: '保持时长', ROTATION_CYCLE: '旋转周期',
    ALTERNATING_CYCLE: '左右交替周期', STEP_CYCLE: '脚步／跳跃周期',
    DISPLACEMENT_CYCLE: '关键点位移周期',
  }
  return value ? names[value] ?? value : '未配置'
}

function statusName(value?: string) {
  return value === 'ENABLED' ? '已启用' : '未启用'
}

function statusType(value?: string) {
  return value === 'ENABLED' ? 'success' : 'info'
}

function sourceName(value?: string) {
  return value === 'DEEPSEEK' ? 'DeepSeek' : value === 'SYSTEM' ? '系统'
    : value === 'MANUAL' ? '手动' : '—'
}

async function load() {
  loading.value = true
  try {
    const [exerciseRes, configRes]: any[] = await Promise.all([
      exerciseApi.list(), adminExerciseAnalysisApi.list(),
    ])
    exercises.value = exerciseRes.data
    configs.value = configRes.data
  } finally {
    loading.value = false
  }
}

function openEditor(row: ConfigRow) {
  currentRow.value = row
  editingConfig.value = row.config
  form.status = row.config?.status ?? 'DISABLED'
  form.algorithm = row.config?.algorithm ?? 'JOINT_ANGLE_CYCLE'
  form.recommendedView = row.config?.recommendedView ?? ''
  Object.assign(form.params, {
    joint: 'ELBOW', direction: 'DECREASE_INCREASE', enterThreshold: 135,
    exitThreshold: 155, minFrames: 2, openThreshold: 1.05, closeThreshold: 0.8,
    wristAboveShoulderMargin: 0.04, targetMin: 160, targetMax: 180, minHoldSeconds: 1,
    landmark: 'HIP', enterDisplacement: 0.08, exitDisplacement: 0.03,
    mode: 'ALTERNATING', enterHeight: 0.08, exitHeight: 0.03, minIntervalSeconds: 0.2,
  })
  if (row.config) {
    Object.assign(form.params, JSON.parse(row.config.paramsJson))
    form.rules = JSON.parse(row.config.rulesJson)
  } else {
    form.rules = []
  }
  editorVisible.value = true
}

function onAlgorithmChange() {
  form.rules = []
}

function addRule() {
  form.rules.push({
    metric: Object.keys(availableMetrics.value)[0], operator: '>',
    threshold: 0, message: '', deduct: 10,
  })
}

async function save() {
  if (!currentRow.value) return
  if (form.rules.some((rule) => !rule.message.trim())) {
    ElMessage.warning('请填写每条错误规则的提示')
    return
  }
  const payload: AnalysisConfigPayload = {
    algorithm: form.algorithm as AnalysisConfigPayload['algorithm'],
    params: form.params,
    rules: form.rules,
    status: form.status as AnalysisConfigPayload['status'],
    recommendedView: form.recommendedView,
  }
  saving.value = true
  try {
    if (editingConfig.value) {
      await adminExerciseAnalysisApi.update(editingConfig.value.id, payload)
    } else if (currentRow.value.exerciseId) {
      await adminExerciseAnalysisApi.create(currentRow.value.exerciseId, payload)
    } else {
      throw new Error('动作库外配置只能编辑，不能手动新增')
    }
    ElMessage.success(form.status === 'ENABLED' ? '配置已启用，请继续进行真实视频验证' : '配置已保存')
    editorVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleEnabled(row: ConfigRow, enabled: boolean) {
  const config = row.config
  if (!config) return
  togglingId.value = config.id
  try {
    await adminExerciseAnalysisApi.update(config.id, {
      algorithm: config.algorithm,
      params: JSON.parse(config.paramsJson),
      rules: JSON.parse(config.rulesJson),
      status: enabled ? 'ENABLED' : 'DISABLED',
      recommendedView: config.recommendedView ?? '',
    })
    ElMessage.success(enabled ? `已启用「${row.name}」` : `已停用「${row.name}」`)
    await load()
  } finally {
    togglingId.value = undefined
  }
}

async function generate(row: ConfigRow) {
  if (!row.exerciseId) return
  generatingId.value = row.exerciseId
  try {
    const res: any = await adminExerciseAnalysisApi.generate(row.exerciseId)
    ElMessage.success('DeepSeek 草稿已生成，请检查参数并完成真实视频验证')
    await load()
    const updated = rows.value.find((item) => item.exerciseId === row.exerciseId)
    if (updated) openEditor(updated)
  } finally {
    generatingId.value = undefined
  }
}

onMounted(load)
</script>

<style scoped>
.header-row { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 18px; }
.header-row h3 { margin: 0 0 6px; }
.header-row p { margin: 0; color: #909399; font-size: 13px; }
.toolbar { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; margin-bottom: 18px; }
.toolbar .el-select { width: 150px; }
.count-tip { color: #909399; font-size: 13px; }
.group-section { margin-bottom: 20px; }
.group-title { display: flex; align-items: center; gap: 8px; margin-bottom: 10px; font-weight: 600; }
.group-badge { padding: 3px 10px; border-radius: 12px; color: #fff; font-size: 12px; }
.group-badge.aerobic { background: #67c23a; }
.group-badge.anaerobic { background: #e6a23c; }
.group-count { color: #909399; font-size: 12px; font-weight: 400; }
.action-tags { display: flex; flex-wrap: wrap; gap: 4px; margin-top: 5px; }
.config-form { margin-top: 18px; }
.rules-wrap { width: 100%; border: 1px solid #e4e7ed; border-radius: 8px; padding: 12px; }
.rules-heading { display: flex; justify-content: space-between; align-items: center; color: #909399; font-size: 13px; }
.rule-row, .rule-labels {
  display: grid; grid-template-columns: 165px 65px 125px minmax(160px, 1fr) 115px 42px;
  gap: 8px; align-items: center; min-width: 730px;
}
.rule-row { margin-top: 10px; }
.rule-labels { color: #909399; font-size: 12px; margin-top: 4px; }
.rule-row :deep(.el-input-number) { width: 100%; }
:global(.analysis-config-dialog) {
  max-width: calc(100vw - 24px);
  max-height: 90vh;
  display: flex;
  flex-direction: column;
}
:global(.analysis-config-dialog .el-dialog__body) { overflow-y: auto; min-height: 0; }
@media (max-width: 768px) {
  .header-row { gap: 10px; }
  .header-row p { max-width: none; }
  .toolbar .el-select { flex: 1; min-width: 120px; }
  :global(.analysis-config-dialog) {
    width: calc(100vw - 16px) !important;
    margin: 5vh auto 16px;
  }
  :global(.analysis-config-dialog .el-dialog__header) { padding: 16px 16px 8px; }
  :global(.analysis-config-dialog .el-dialog__body) { padding: 12px 16px; }
  :global(.analysis-config-dialog .el-dialog__footer) { padding: 8px 16px 16px; }
  .config-form :deep(.el-form-item) { display: block; margin-bottom: 14px; }
  .config-form :deep(.el-form-item__label) {
    width: auto !important;
    height: auto;
    display: block;
    text-align: left;
    line-height: 24px;
    margin-bottom: 4px;
  }
  .config-form :deep(.el-form-item__content) { margin-left: 0 !important; display: block; }
  .config-form :deep(.el-input-number) { width: 100%; }
  .rules-heading { flex-wrap: wrap; gap: 8px; }
  .rules-wrap { padding: 10px; }
  .rule-row {
    grid-template-columns: 1fr 1fr;
    min-width: 0;
    gap: 10px;
    padding: 12px;
    border: 1px solid #e4e7ed;
    border-radius: 8px;
  }
  .rule-row > :first-child, .rule-row > :nth-child(4) { grid-column: 1 / -1; }
  .rule-row > :last-child { grid-column: 1 / -1; justify-self: end; }
  .rule-row :deep(.el-select) { width: 100%; }
  .rule-labels { display: none; }
}
</style>
