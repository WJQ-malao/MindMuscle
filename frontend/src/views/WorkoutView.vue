<template>
  <div>
    <div class="workout-hero">
      <div class="hero-overline">TRAINING OVERVIEW</div>
      <div class="hero-main">
        <div>
          <h2>{{ currentPlan ? (currentDayTitle || currentDayText) : '本周训练计划' }}</h2>
          <p>{{ currentPlan ? (currentPlan.goal || '科学训练') : '制定每周训练安排，完成一组点亮一格' }}</p>
          <button v-if="currentPlan" type="button" class="plan-info-btn" @click="openPlanInfo">编辑计划信息</button>
        </div>
        <div class="hero-stats">
          <div><b>{{ trainingDays }}</b><span>本周训练日</span></div>
          <div><b>{{ currentDayItems.length }}</b><span>今日动作</span></div>
          <div><b>{{ fatigue.fatigueScore }}</b><span>疲劳指数</span></div>
        </div>
      </div>
    </div>
    <el-card shadow="hover" class="workout-card">
      <!-- 一天一计划：计划始终为当前 ACTIVE 计划；上方日期选择器可切换查看任意一周，停留于选中的那天（历史周打卡只读） -->
      <div class="toolbar">
        <div class="plan-head">
          <el-date-picker v-model="pickedDate" type="date" value-format="YYYY-MM-DD" :clearable="false"
                          :editable="false" placeholder="选择日期" style="width: 150px"
                          :cell-class-name="cellClassName" @panel-change="onPanelChange"
                          @change="onDatePicked" />
          <span class="plan-week">{{ isCurrentWeek ? '本周 ' : '' }}{{ currentWeekRange }}</span>
        </div>
        <div class="toolbar-right">
          <el-tooltip :content="fatigueTooltip" placement="bottom">
            <div class="fatigue-pill" :class="fatigue.level.toLowerCase()">
              <span>疲劳值</span>
              <b>{{ fatigue.fatigueScore }}</b>
            </div>
          </el-tooltip>
          <el-button v-if="currentPlan" plain :loading="recognizing" @click="recognizeInput?.click()">
            <el-icon><Camera /></el-icon><span>拍照识别</span>
          </el-button>
          <input ref="recognizeInput" type="file" accept="image/jpeg,image/png,image/webp"
                 class="recognize-input" @change="onRecognize" />
          <el-button v-if="currentPlan" plain @click="openArchiveDialog">存为模板</el-button>
          <!-- 按天维度: 当天有内容→编辑; 当天为空→添加动作(往现有计划补这一天); 无计划→创建计划容器 -->
          <el-button v-if="!currentPlan" type="primary" @click="openNewPlanPicker">创建计划</el-button>
          <el-button v-else-if="currentDayItems.length" type="primary" plain @click="openDayPicker">编辑计划</el-button>
          <el-button v-else type="primary" @click="openDayPicker">添加动作</el-button>
        </div>
      </div>

      <el-tabs v-model="day" @tab-change="onTabChange">
        <el-tab-pane v-for="(d, idx) in days" :key="d.value" :name="String(d.value)">
          <template #label>
            <span class="tab-label" :class="{ today: isTabToday(idx) }">
              {{ d.label }} {{ fmtMD(weekDates[idx]) }}
              <span v-if="!itemsByDay(d.value).length" class="day-dot" title="未安排"></span>
            </span>
          </template>
          <el-table v-if="itemsByDay(d.value).length" :data="itemsByDay(d.value)" stripe>
            <el-table-column prop="exerciseName" label="动作" min-width="160" />
            <el-table-column label="肌群" width="100">
              <template #default="{ row }"><span class="muscle-tag">{{ row.muscleGroup }}</span></template>
            </el-table-column>
            <el-table-column label="安排" width="190">
              <template #default="{ row }">
                {{ row.weightKg ? row.weightKg + 'kg · ' : '' }}{{ row.sets }} 组 x {{ row.reps }}{{ row.muscleGroup === '有氧' ? ' 分钟' : ' 次' }}
              </template>
            </el-table-column>
            <el-table-column label="打卡" min-width="230">
              <template #default="{ row }">
                <!-- 所有动作统一按组打卡，组号格子逐个点亮；查看历史日期时只读 -->
                <div class="set-chips">
                  <span v-for="i in row.sets" :key="i"
                        class="set-chip" :class="{ done: isSetDone(row.id, i), readonly: !isViewingToday }"
                        :title="chipTitle(row, i)"
                        @click="isViewingToday && onSetChip(row, i)">
                    {{ isSetDone(row.id, i) ? '✓' : i }}
                  </span>
                  <span class="set-progress">{{ doneCount(row.id) }}/{{ row.sets }}</span>
                </div>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-else :image-size="60"
                    :description="currentPlan ? '这天还没有训练安排' : '这天还没有训练计划'">
            <div class="empty-actions">
              <el-button v-if="currentPlan" type="primary" plain @click="openDayPicker">
                为这天添加动作
              </el-button>
              <template v-else>
                <el-button type="primary" @click="openNewPlanPicker">为这天创建计划</el-button>
                <el-button @click="$router.push('/chat')">让 AI 帮你生成</el-button>
              </template>
            </div>
          </el-empty>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 动作选择器：创建计划(周维度) / 按天编辑 双模式 -->
    <ExercisePicker :visible="pickerVisible" :mode="pickerMode" :plan-id="currentPlanId"
                    :day-of-week="Number(day)"
                    @close="pickerVisible = false" @finish="onPickerFinish" @apply="onPickerApply" />

    <el-dialog v-model="recognitionProgressVisible" title="AI 正在分析" width="420px"
               :show-close="false" :close-on-click-modal="false" :close-on-press-escape="false">
      <img v-if="recognitionPreview" :src="recognitionPreview" class="progress-preview" alt="正在识别的动作或器械" />
      <div v-for="(step, index) in recognitionSteps" :key="step" class="progress-step"
           :class="{ active: index === recognitionStep, done: index < recognitionStep }">
        <span class="step-dot">{{ index < recognitionStep ? '✓' : index + 1 }}</span><span>{{ step }}</span>
      </div>
      <div class="progress-note">分析需要一些时间，完成后会自动展示识别结果。</div>
    </el-dialog>

    <el-dialog v-model="recognitionVisible" title="AI 动作/器械识别" width="520px" @close="clearRecognition">
      <div class="recognition-result">
        <img v-if="recognitionPreview" :src="recognitionPreview" class="recognition-preview" alt="待识别动作或器械" />
        <div v-if="recognitionResult">
          <div class="recognized-name">{{ recognitionResult.matchedExercise?.name || recognitionResult.name }}</div>
          <div class="recognized-meta">
            <el-tag>{{ recognitionResult.matchedExercise?.muscleGroup || recognitionResult.muscleGroup || '未识别肌群' }}</el-tag>
            <el-tag type="info">{{ recognitionResult.matchedExercise?.equipment || recognitionResult.equipment || '未识别器械' }}</el-tag>
            <span>置信度 {{ Math.round((recognitionResult.confidence || 0) * 100) }}%</span>
          </div>
          <div v-if="recognitionResult.note" class="recognition-note">{{ recognitionResult.note }}</div>
          <div v-if="recognitionResult.alternatives?.length" class="recognition-note">相近动作：{{ recognitionResult.alternatives.join('、') }}</div>
          <div class="recognition-tip">将添加到 {{ dayNames[Number(day)] }}，添加后可在当天计划中调整。</div>
        </div>
        <el-empty v-else description="未识别到健身动作或器械，请换一张清晰图片" :image-size="60" />
      </div>
      <template #footer>
        <el-button @click="recognitionVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!recognitionResult?.name" :loading="addingRecognized" @click="confirmRecognized">加入当天动作</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="planInfoVisible" title="编辑计划信息" width="440px">
      <el-form label-width="90px">
        <el-form-item label="计划名称"><el-input v-model="planInfoForm.dayTitle" maxlength="100" placeholder="留空则显示当天日期" clearable /></el-form-item>
        <el-form-item label="训练目标">
          <el-select v-model="planInfoForm.goal" style="width:100%" clearable placeholder="默认：保持">
            <el-option v-for="g in ['增肌','减脂','塑形','力量','耐力','保持']" :key="g" :value="g" :label="g" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="planInfoVisible = false">取消</el-button>
        <el-button type="primary" :loading="planInfoSaving" @click="savePlanInfo">保存</el-button>
      </template>
    </el-dialog>

    <!-- 新建计划：填信息创建 -->
    <el-dialog v-model="newPlanVisible" title="创建训练计划" width="440px">
      <el-alert type="info" :closable="false" style="margin-bottom: 14px"
                :title="`已选 ${basket.length} 个动作，将按顺序轮流分配到每周各训练日，创建后可微调`" />
      <el-form label-width="110px">
        <el-form-item label="计划名称">
          <el-input v-model="newPlanForm.title" placeholder="如：上肢力量强化" maxlength="200" />
        </el-form-item>
        <el-form-item label="目标">
          <el-select v-model="newPlanForm.goal" style="width: 100%">
            <el-option v-for="g in ['增肌', '减脂', '塑形', '力量', '耐力', '保持']" :key="g" :value="g" :label="g" />
          </el-select>
        </el-form-item>
        <el-form-item label="每周训练天数">
          <el-input-number v-model="newPlanForm.daysPerWeek" :min="1" :max="7" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="newPlanVisible = false">取消</el-button>
        <el-button type="primary" :loading="planSaving" :disabled="!basket.length" @click="savePlan">创建计划</el-button>
      </template>
    </el-dialog>

    <!-- 存为模板：把当前计划快照保存为存档 -->
    <el-dialog v-model="archiveVisible" title="存为计划模板" width="420px">
      <el-form label-width="90px">
        <el-form-item label="存档名称">
          <el-input v-model="archiveName" placeholder="如：增肌三分化模板" maxlength="100" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="archiveVisible = false">取消</el-button>
        <el-button type="primary" :loading="archiveSaving" @click="saveArchive">保存存档</el-button>
      </template>
    </el-dialog>

    <!-- 打卡（某一组） -->
    <el-dialog v-model="checkinVisible" title="组打卡" width="420px">
      <el-form label-width="90px">
        <el-form-item label="动作">
          <span>{{ currentItem?.exerciseName }} · 第 {{ checkinForm.setNo }} 组</span>
        </el-form-item>
        <el-form-item :label="currentItem?.muscleGroup === '有氧' ? '完成时长(分钟)' : '完成次数'">
          <el-input-number v-model="checkinForm.repsDone" :min="1" :max="100" />
        </el-form-item>
        <el-form-item v-if="currentItem?.muscleGroup !== '有氧'" label="重量 (kg)">
          <el-input-number v-model="checkinForm.weightUsed" :min="0" :max="500" :precision="1" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="checkinVisible = false">取消</el-button>
        <el-button type="success" :loading="checkinSaving" @click="doCheckin">确认打卡</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Camera } from '@element-plus/icons-vue'
import { workoutApi, archiveApi, exerciseApi, type FatigueResult, type WorkoutItem, type WorkoutPlan } from '../api'
import ExercisePicker, { type ApplyDiff, type BasketItem } from './ExercisePicker.vue'
import { useDateMarks } from '../utils/useDateMarks'

const dayNames = ['', '周一', '周二', '周三', '周四', '周五', '周六', '周日']
const days = [1, 2, 3, 4, 5, 6, 7].map((v) => ({ value: v, label: dayNames[v] }))
const day = ref(String(new Date().getDay() || 7))

/** 选中日期（决定展示哪一周，默认今天）；计划始终是当前 ACTIVE 计划，切周只是查看该周的打卡记录（历史周只读） */
const pad = (n: number) => String(n).padStart(2, '0')
const fmtISO = (d: Date) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
const fmtMD = (d: Date) => `${pad(d.getMonth() + 1)}/${pad(d.getDate())}`
const todayISO = fmtISO(new Date())
const pickedDate = ref(todayISO)
const { loadMonth: loadMarkedDates, cellClassName, onPanelChange } = useDateMarks('training')

function mondayOf(d: Date) {
  const mon = new Date(d)
  mon.setDate(d.getDate() - ((d.getDay() + 6) % 7))
  return mon
}

/** 页签锚定选中日期所在周的 7 个日期（周一起），看历史打卡点对应页签（只读） */
const weekDates = computed(() => {
  const mon = mondayOf(new Date(`${pickedDate.value}T00:00:00`))
  return Array.from({ length: 7 }, (_, i) => {
    const d = new Date(mon)
    d.setDate(mon.getDate() + i)
    return d
  })
})
/** 展示周的区间文本及"本周"前缀 */
const currentWeekRange = computed(() => weekRangeText(fmtISO(weekDates.value[0])))
const isCurrentWeek = computed(() => fmtISO(weekDates.value[0]) === fmtISO(mondayOf(new Date())))
const currentTabDate = computed(() => weekDates.value[Number(day.value) - 1])
const currentDayText = computed(() => `${fmtMD(currentTabDate.value)} ${dayNames[Number(day.value)]}`)
const dayTitles = ref<Record<string, string>>({})
const currentDayTitle = computed(() => dayTitles.value[String(day.value)] || '')
/** 是否正在查看今天（只有今天可以打卡/撤销） */
const isViewingToday = computed(() => fmtISO(currentTabDate.value) === todayISO)
const isTabToday = (idx: number) => fmtISO(weekDates.value[idx]) === todayISO

/** 计划的周区间文本，如 11/16-11/22 */
function weekRangeText(ws: string) {
  const mon = new Date(`${ws}T00:00:00`)
  const sun = new Date(mon)
  sun.setDate(mon.getDate() + 6)
  return `${fmtMD(mon)}-${fmtMD(sun)}`
}

function chipTitle(row: WorkoutItem, setNo: number) {
  if (!isViewingToday.value) return `${fmtMD(currentTabDate.value)} 的记录（仅今天可打卡）`
  return isSetDone(row.id, setNo) ? `第${setNo}组已完成，点击撤销` : `打卡第${setNo}组`
}

const plans = ref<WorkoutPlan[]>([])
const items = ref<WorkoutItem[]>([])
const loading = ref(false)
const currentPlanId = ref<number>()

const newPlanVisible = ref(false)
const planSaving = ref(false)
const pickerVisible = ref(false)
const pickerMode = ref<'new-plan' | 'edit-day'>('new-plan')
const basket = ref<BasketItem[]>([])
const newPlanForm = reactive({ title: '', goal: '增肌', daysPerWeek: 4 })
const planInfoVisible = ref(false)
const planInfoSaving = ref(false)
const planInfoForm = reactive({ dayTitle: '', goal: '增肌' })
const recognizeInput = ref<HTMLInputElement>()
const recognizing = ref(false)
const addingRecognized = ref(false)
const recognitionVisible = ref(false)
const recognitionProgressVisible = ref(false)
const recognitionPreview = ref('')
const recognitionResult = ref<any>(null)
const recognitionStep = ref(0)
const recognitionSteps = ['正在读取并优化画面', '正在识别器械和动作', '正在匹配动作库', '正在整理识别结果']
let recognitionProgressTimer: number | undefined
const muscleGroups = ['胸', '背', '腿', '肩', '手臂', '核心', '有氧']

const checkinVisible = ref(false)
const checkinSaving = ref(false)
const currentItem = ref<WorkoutItem>()
const checkinForm = reactive({ setNo: 1, repsDone: 10, weightUsed: 0 })
const fatigue = ref<FatigueResult>({
  fatigueScore: 0, level: 'LOW', plannedVolume: 0, baselineVolume: 0,
  ratio: 0, baselineSource: '暂无训练安排', alertCreated: false,
})
const fatigueTooltip = computed(() => {
  if (!currentPlan.value) return '当前没有训练计划'
  return `系统估算：计划容量 ${fatigue.value.plannedVolume}，${fatigue.value.baselineSource} ${fatigue.value.baselineVolume}`
})

const currentPlan = computed(() => plans.value.find((p) => p.id === currentPlanId.value))
const itemsByDay = (d: number) => items.value.filter((i) => i.dayOfWeek === d)
/** 当前选中那一天的训练项（编辑/创建按天维度） */
const currentDayItems = computed(() => itemsByDay(Number(day.value)))
const trainingDays = computed(() => new Set(items.value.map((item) => item.dayOfWeek)).size)

async function load() {
  loading.value = true
  try {
    const res: any = await workoutApi.plans()
    plans.value = res.data
    // 按查看周匹配计划（优先 ACTIVE），其他周的计划不串到当前周
    const weekStart = fmtISO(weekDates.value[0])
    const weekPlans = res.data.filter((p: WorkoutPlan) => p.weekStart === weekStart)
    const target = weekPlans.find((p: WorkoutPlan) => p.status === 'ACTIVE') ?? weekPlans[0]
    currentPlanId.value = target?.id
    if (target) await loadItems()
    else {
      items.value = []
      dayTitles.value = {}
      checkedToday.value = {}
    }
    await loadFatigue()
  } finally {
    loading.value = false
  }
}

async function loadItems() {
  if (!currentPlanId.value) {
    items.value = []
    return
  }
  const res: any = await workoutApi.items(currentPlanId.value)
  items.value = res.data
  const titles: any = await workoutApi.dayTitles(currentPlanId.value)
  dayTitles.value = titles.data ?? {}
  await loadChecked()
}

async function loadFatigue() {
  try {
    const res: any = await workoutApi.evaluateFatigue(fmtISO(currentTabDate.value))
    fatigue.value = res.data
  } catch {
    // 疲劳指数失败不影响训练计划
  }
}

/** 查看日期已打卡的"动作ID→已打组号列表"（按组打卡状态） */
const checkedToday = ref<Record<number, number[]>>({})

function isSetDone(itemId: number, setNo: number) {
  return (checkedToday.value[itemId] ?? []).includes(setNo)
}

function doneCount(itemId: number) {
  return (checkedToday.value[itemId] ?? []).length
}

async function loadChecked() {
  const res: any = await workoutApi.todayChecked(fmtISO(currentTabDate.value))
  checkedToday.value = res.data ?? {}
}

/** 选择日期：展示该日期所在的一周，并加载该周对应的计划 */
async function onDatePicked(val: string) {
  if (!val) return
  const d = new Date(`${val}T00:00:00`)
  day.value = String(d.getDay() || 7)
  await load()
  loadMarkedDates(val)
}

function onTabChange() {
  loadChecked()
  loadFatigue()
}

/** 组格子点击：已完成→确认撤销；未完成→打卡弹窗 */
function onSetChip(row: WorkoutItem, setNo: number) {
  if (isSetDone(row.id, setNo)) {
    undoSet(row, setNo)
  } else {
    openCheckin(row, setNo)
  }
}

// ---- 动作选择器：两种模式统一收口 ----

function openNewPlanPicker() {
  pickerMode.value = 'new-plan'
  pickerVisible.value = true
}

/** 按天编辑/创建：编辑的是当前选中那一天的内容 */
function openDayPicker() {
  pickerMode.value = 'edit-day'
  pickerVisible.value = true
}

async function onPickerFinish(selected: BasketItem[]) {
  basket.value = selected
  pickerVisible.value = false
  newPlanForm.title = ''
  newPlanVisible.value = true
}

/** 编辑计划：按差异一次性提交 新增/修改/删除 */
async function onPickerApply(diff: ApplyDiff) {
  if (!currentPlanId.value) return
  let addOk = 0
  let updateOk = 0
  let removeOk = 0
  for (const r of diff.removed) {
    try {
      await workoutApi.removeItem(r.itemId)
      removeOk++
    } catch { /* 拦截器已提示 */ }
  }
  for (const b of diff.updated) {
    try {
      await workoutApi.updateItem(b.itemId!, {
        exerciseName: b.name, muscleGroup: b.muscleGroup,
        dayOfWeek: b.dayOfWeek ?? 1, sets: b.sets, reps: b.reps, weightKg: b.weightKg ?? null,
      })
      updateOk++
    } catch { /* 拦截器已提示 */ }
  }
  for (const b of diff.added) {
    try {
      await workoutApi.addItem(currentPlanId.value, {
        exerciseName: b.name, muscleGroup: b.muscleGroup,
        dayOfWeek: b.dayOfWeek ?? Number(day.value), sets: b.sets, reps: b.reps, weightKg: b.weightKg ?? null,
      })
      addOk++
    } catch { /* 拦截器已提示 */ }
  }
  const parts: string[] = []
  if (addOk) parts.push(`新增${addOk}`)
  if (updateOk) parts.push(`修改${updateOk}`)
  if (removeOk) parts.push(`删除${removeOk}`)
  ElMessage.success(parts.length ? `已保存：${parts.join('，')}` : '没有需要保存的修改')
  pickerVisible.value = false
  loadItems()
  loadFatigue()
  loadMarkedDates(pickedDate.value)
}

function openPlanInfo() {
  if (!currentPlan.value) return
  planInfoForm.dayTitle = dayTitles.value[String(day.value)] || ''
  planInfoForm.goal = currentPlan.value.goal || ''
  planInfoVisible.value = true
}

async function savePlanInfo() {
  planInfoSaving.value = true
  try {
    await Promise.all([
      workoutApi.updatePlan(currentPlanId.value!, { title: currentPlan.value!.title, goal: planInfoForm.goal }),
      workoutApi.updateDayTitle(currentPlanId.value!, Number(day.value), planInfoForm.dayTitle),
    ])
    planInfoVisible.value = false
    ElMessage.success('计划信息已更新')
    await load()
  } finally {
    planInfoSaving.value = false
  }
}

async function savePlan() {
  if (!newPlanForm.title.trim()) {
    ElMessage.warning('请填写计划名称')
    return
  }
  planSaving.value = true
  try {
    await workoutApi.createPlan({
      title: newPlanForm.title,
      goal: newPlanForm.goal,
      daysPerWeek: newPlanForm.daysPerWeek,
      weekStart: fmtISO(weekDates.value[0]),
      items: basket.value.map((b) => ({
        exerciseName: b.name, muscleGroup: b.muscleGroup,
        sets: b.sets, reps: b.reps, weightKg: b.weightKg ?? null,
        dayOfWeek: b.dayOfWeek,
      })),
    })
    ElMessage.success('计划已创建，动作已分配到各训练日，可进入编辑模式微调')
    newPlanVisible.value = false
    await load()
    loadMarkedDates(pickedDate.value)
  } finally {
    planSaving.value = false
  }
}

async function onRecognize(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  if (file.size > 20 * 1024 * 1024) {
    ElMessage.warning('原始图片不能超过 20MB')
    return
  }
  recognizing.value = true
  recognitionStep.value = 0
  recognitionProgressVisible.value = true
  recognitionProgressTimer = window.setInterval(() => {
    if (recognitionStep.value < recognitionSteps.length - 2) recognitionStep.value++
  }, 1800)
  try {
    const compressed = await compressRecognitionImage(file)
    if (recognitionPreview.value) URL.revokeObjectURL(recognitionPreview.value)
    recognitionPreview.value = URL.createObjectURL(compressed)
    recognitionStep.value = Math.max(recognitionStep.value, 1)
    const res: any = await exerciseApi.recognize(compressed)
    recognitionResult.value = res.data ?? null
    recognitionStep.value = recognitionSteps.length - 1
    await new Promise((resolve) => window.setTimeout(resolve, 250))
    recognitionProgressVisible.value = false
    recognitionVisible.value = true
  } catch (error) {
    console.error(error)
  } finally {
    if (recognitionProgressTimer !== undefined) window.clearInterval(recognitionProgressTimer)
    recognitionProgressTimer = undefined
    recognitionProgressVisible.value = false
    recognizing.value = false
  }
}

async function compressRecognitionImage(file: File): Promise<File> {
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
    return new File([blob], 'exercise.jpg', { type: 'image/jpeg' })
  } finally {
    URL.revokeObjectURL(source)
  }
}

async function confirmRecognized() {
  const result = recognitionResult.value
  if (!currentPlanId.value || !result?.name) return
  const matched = result.matchedExercise
  const rawGroup = matched?.muscleGroup || result.muscleGroup
  const muscleGroup = muscleGroups.includes(rawGroup) ? rawGroup : '核心'
  const isAerobic = muscleGroup === '有氧'
  addingRecognized.value = true
  try {
    await workoutApi.addItem(currentPlanId.value, {
      exerciseName: matched?.name || String(result.name).trim(),
      muscleGroup,
      dayOfWeek: Number(day.value),
      sets: isAerobic ? 1 : 4,
      reps: isAerobic ? 30 : 10,
      weightKg: null,
    })
    ElMessage.success('已加入当天动作')
    recognitionVisible.value = false
    await loadItems()
    await loadFatigue()
    loadMarkedDates(pickedDate.value)
  } finally {
    addingRecognized.value = false
  }
}

function clearRecognition() {
  recognitionResult.value = null
  if (recognitionPreview.value) URL.revokeObjectURL(recognitionPreview.value)
  recognitionPreview.value = ''
}

// ---- 存为模板（计划存档） ----

const archiveVisible = ref(false)
const archiveName = ref('')
const archiveSaving = ref(false)

function openArchiveDialog() {
  if (!currentPlan.value) return
  archiveName.value = currentPlan.value.title.replace(/（.*?）/g, '').trim() || currentPlan.value.title
  archiveVisible.value = true
}

async function saveArchive() {
  if (!archiveName.value.trim()) {
    ElMessage.warning('请填写存档名称')
    return
  }
  archiveSaving.value = true
  try {
    await archiveApi.create({ planId: currentPlanId.value!, name: archiveName.value.trim() })
    ElMessage.success('已保存为模板，可在「我的 → 计划存档」管理，或在编辑训练时一键复用')
    archiveVisible.value = false
  } finally {
    archiveSaving.value = false
  }
}

// ---- 打卡（按组） ----

function openCheckin(item: WorkoutItem, setNo: number) {
  currentItem.value = item
  checkinForm.setNo = setNo
  checkinForm.repsDone = item.reps
  checkinForm.weightUsed = item.weightKg ?? 0
  checkinVisible.value = true
}

async function doCheckin() {
  checkinSaving.value = true
  try {
    await workoutApi.checkin({ itemId: currentItem.value!.id, ...checkinForm })
    ElMessage.success(`第 ${checkinForm.setNo} 组打卡成功`)
    checkinVisible.value = false
    await loadChecked()
    await loadFatigue()
  } finally {
    checkinSaving.value = false
  }
}

/** 撤销某一组的打卡 */
async function undoSet(row: WorkoutItem, setNo: number) {
  await ElMessageBox.confirm(
    `撤销「${row.exerciseName}」第 ${setNo} 组的打卡记录？`,
    '撤销组打卡',
    { type: 'warning', confirmButtonText: '撤销', cancelButtonText: '取消' },
  )
  await workoutApi.undoSetCheckin(row.id, setNo, fmtISO(currentTabDate.value))
  ElMessage.success('已撤销该组')
  await loadChecked()
}

onBeforeUnmount(() => {
  if (recognitionProgressTimer !== undefined) window.clearInterval(recognitionProgressTimer)
  if (recognitionPreview.value) URL.revokeObjectURL(recognitionPreview.value)
})

onMounted(async () => {
  await Promise.all([load(), loadMarkedDates(pickedDate.value)])
})
</script>

<style scoped>
.workout-hero {
  margin-bottom: 16px; padding: 20px 24px; border-radius: 18px; color: #fff;
  background: linear-gradient(135deg, #172554 0%, #4f46e5 58%, #7c3aed 100%);
  box-shadow: 0 12px 30px rgba(79, 70, 229, 0.24);
}
.hero-overline { font-size: 10px; letter-spacing: 2px; opacity: 0.55; margin-bottom: 6px; }
.hero-main { display: flex; justify-content: space-between; align-items: center; gap: 24px; }
.workout-hero h2 { margin: 0; font-size: 24px; }
.workout-hero p { margin: 7px 0 0; font-size: 13px; opacity: 0.76; }
.plan-info-btn { margin-top: 10px; padding: 5px 10px; border: 1px solid rgba(255,255,255,.3); border-radius: 999px; background: rgba(255,255,255,.12); color: #fff; font-size: 11px; cursor: pointer; }
.hero-stats { display: flex; gap: 12px; }
.hero-stats > div {
  min-width: 92px; padding: 10px 14px; border-radius: 12px; text-align: center;
  background: rgba(255,255,255,0.12); border: 1px solid rgba(255,255,255,0.13);
}
.hero-stats b { display: block; font-size: 22px; }
.hero-stats span { display: block; margin-top: 2px; font-size: 11px; opacity: 0.72; }
.workout-card { border-radius: 16px; }
.workout-card :deep(.el-table__header th) { background: #f6f7fb; color: #606266; font-weight: 600; }
.workout-card :deep(.el-table__row) { transition: background 0.2s; }
.muscle-tag {
  display: inline-flex; padding: 4px 9px; border-radius: 999px;
  background: #eef2ff; color: #5b5fcf; font-size: 12px;
}
@media (max-width: 800px) {
  .hero-main { align-items: flex-start; flex-direction: column; }
  .hero-stats { width: 100%; }
  .hero-stats > div { flex: 1; min-width: 0; }
}
.toolbar { display: flex; gap: 12px; align-items: center; margin-bottom: 14px; flex-wrap: wrap; }
.toolbar > * { flex-shrink: 0; }
.plan-head { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; min-width: 0; }
.plan-week { color: #909399; font-size: 13px; }
.toolbar-right { display: flex; gap: 10px; }
.empty-actions { display: flex; justify-content: center; gap: 10px; flex-wrap: wrap; }
.tab-label { display: inline-flex; align-items: center; gap: 5px; }
.tab-label.today { color: #409eff; font-weight: 600; }
.day-badge {
  min-width: 18px; height: 18px; padding: 0 5px; border-radius: 9px;
  background: #409eff; color: #fff; font-size: 11px; line-height: 18px;
}
.day-dot { width: 6px; height: 6px; border-radius: 50%; background: #dcdfe6; display: inline-block; }
/* 按组打卡格子 */
.set-chips { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; }
.set-chip {
  display: inline-flex; align-items: center; justify-content: center;
  width: 30px; height: 30px; border-radius: 9px;
  border: 1px solid #dfe3ec; color: #7b8495; font-size: 12px; cursor: pointer;
  background: #f8f9fc; transition: transform 0.15s, border-color 0.15s, color 0.15s;
  user-select: none;
}
.set-chip:hover { border-color: #67c23a; color: #67c23a; transform: translateY(-2px); }
.set-chip.done { background: linear-gradient(135deg,#67c23a,#4ea72c); border-color: transparent; color: #fff; box-shadow: 0 4px 10px rgba(103,194,58,.22); }
.set-chip.done:hover { background: #f56c6c; border-color: #f56c6c; }
/* 查看历史日期：打卡格子只读 */
.set-chip.readonly { cursor: default; }
.set-chip.readonly:hover { border-color: #dcdfe6; color: #909399; }
.set-chip.readonly.done { background: #67c23a; border-color: #67c23a; color: #fff; }
.set-chip.readonly.done:hover { background: #67c23a; border-color: #67c23a; color: #fff; }
.set-progress { color: #c0c4cc; font-size: 12px; margin-left: 4px; }
.fatigue-pill {
  display: flex; align-items: baseline; gap: 6px; padding: 5px 11px; border-radius: 999px;
  background: #f1f3f7; color: #8a8f99; font-size: 12px; white-space: nowrap; cursor: default;
}
.fatigue-pill b { font-size: 17px; color: #606266; }
.fatigue-pill.medium { background: #fff6e8; color: #b77a20; }
.fatigue-pill.medium b { color: #e6a23c; }
.fatigue-pill.high { background: #fef0f0; color: #b34a4f; }
.fatigue-pill.high b { color: #f56c6c; }
.toolbar-right { flex-wrap: wrap; align-items: center; }
.toolbar-right :deep(.el-button) { margin-left: 0; }
.toolbar-right :deep(.el-icon) { margin-right: 4px; }
.recognize-input { display: none; }
.progress-preview { display: block; max-width: 100%; max-height: 180px; margin: 0 auto 14px; border-radius: 12px; object-fit: contain; }
.progress-step { display: flex; align-items: center; gap: 10px; padding: 8px 0; color: #b0b5bf; font-size: 13px; }
.progress-step.active { color: #409eff; font-weight: 600; }
.progress-step.done { color: #67c23a; }
.step-dot { width: 24px; height: 24px; flex: 0 0 24px; display: flex; align-items: center; justify-content: center; border-radius: 50%; background: #f0f2f5; font-size: 12px; }
.progress-step.active .step-dot { background: #409eff; color: #fff; box-shadow: 0 0 0 4px rgba(64,158,255,.12); }
.progress-step.done .step-dot { background: #67c23a; color: #fff; }
.progress-note { margin-top: 12px; color: #9aa0aa; font-size: 12px; text-align: center; }
.recognition-result { text-align: center; }
.recognition-preview { display: block; max-width: 100%; max-height: 260px; margin: 0 auto 14px; border-radius: 12px; object-fit: contain; }
.recognized-name { color: #303645; font-size: 20px; font-weight: 700; }
.recognized-meta { display: flex; align-items: center; justify-content: center; gap: 10px; margin-top: 12px; flex-wrap: wrap; }
.recognized-meta > span { color: #909399; font-size: 12px; }
.recognition-note { margin-top: 10px; color: #606266; font-size: 13px; line-height: 1.7; text-align: left; }
.recognition-tip { margin-top: 12px; color: #909399; font-size: 12px; }
</style>
