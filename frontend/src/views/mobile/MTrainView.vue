<template>
  <div>
    <div class="training-hero">
      <div class="hero-main">
        <div class="hero-copy">
          <div class="hero-overline">TRAINING OVERVIEW</div>
          <h3>{{ activePlan ? (currentDayTitle || currentDayText) : '本周训练计划' }}</h3>
          <p>{{ activePlan ? (activePlan.goal || '科学训练') : '从一个动作开始，完成每一次训练' }}</p>
          <button v-if="activePlan" type="button" class="plan-info-btn" @click="openPlanInfo">编辑计划信息</button>
        </div>
        <button v-if="activePlan" type="button" class="hero-recognize-btn"
                :class="{ 'is-loading': recognizing || videoRecording }" :disabled="recognizing"
                aria-label="短按拍照识别器械和动作，长按录制五秒视频"
                @pointerdown="startRecognitionPress" @pointerup="endRecognitionPress"
                @pointercancel="endRecognitionPress" @pointerleave="cancelRecognitionPress"
                @contextmenu.prevent @click="onRecognitionClick">
          <svg class="camera-icon" viewBox="0 0 64 48" fill="none" aria-hidden="true">
            <defs>
              <linearGradient id="camera-body" x1="12" y1="9" x2="50" y2="43" gradientUnits="userSpaceOnUse">
                <stop stop-color="#FFFFFF" />
                <stop offset=".48" stop-color="#E7EDF7" />
                <stop offset="1" stop-color="#A9B8D0" />
              </linearGradient>
              <linearGradient id="camera-top" x1="23" y1="6" x2="40" y2="17" gradientUnits="userSpaceOnUse">
                <stop stop-color="#FFFFFF" />
                <stop offset="1" stop-color="#B8C5D9" />
              </linearGradient>
              <radialGradient id="camera-lens" cx="0" cy="0" r="1" gradientTransform="translate(28 24) rotate(48) scale(15)">
                <stop stop-color="#8BE9FF" />
                <stop offset=".28" stop-color="#397DCB" />
                <stop offset=".65" stop-color="#1B315E" />
                <stop offset="1" stop-color="#080D22" />
              </radialGradient>
            </defs>
            <path d="M9 14h10l4-7h18l4 7h10a5 5 0 0 1 5 5v19a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5V19a5 5 0 0 1 5-5Z" fill="url(#camera-body)" stroke="rgba(255,255,255,.85)" stroke-width="1.2" />
            <path d="m19 14 4-7h18l4 7H19Z" fill="url(#camera-top)" />
            <path d="M7 18c0-1.7 1.3-3 3-3h9l2-4h22l2 4h9c1.7 0 3 1.3 3 3v4H7v-4Z" fill="#FFFFFF" opacity=".38" />
            <rect x="42" y="9" width="10" height="4" rx="2" fill="#7D8DA7" />
            <rect x="43" y="9" width="8" height="2" rx="1" fill="#E9F0FA" />
            <rect x="10" y="19" width="10" height="7" rx="2" fill="#7789A5" />
            <rect x="11.5" y="20.5" width="7" height="3.5" rx="1" fill="#E8F5FF" />
            <circle cx="50" cy="20" r="2" fill="#8C9AB0" />
            <circle cx="32" cy="29" r="14" fill="#73849F" stroke="#F8FAFD" stroke-width="2" />
            <circle cx="32" cy="29" r="11" fill="#202E4B" stroke="#A7B6CC" stroke-width="1.4" />
            <circle cx="32" cy="29" r="8.5" fill="url(#camera-lens)" />
            <path d="M26 27a7 7 0 0 1 7-5" stroke="#C4F4FF" stroke-width="2" stroke-linecap="round" opacity=".9" />
            <circle cx="27" cy="24" r="1.7" fill="#FFFFFF" opacity=".9" />
            <path d="M53 29v7a3 3 0 0 1-3 3h-3" stroke="#8292AA" stroke-width="2" stroke-linecap="round" opacity=".65" />
          </svg>
          <span class="recognition-label">
            <b>{{ recognizing ? '正在识别…' : '拍照识别器械和动作' }}</b>
          </span>
        </button>
        <input ref="recognizeInput" type="file" accept="image/jpeg,image/png,image/webp"
               class="recognize-file" @change="onRecognizeFromToolbar" />
        <input ref="videoInput" type="file" accept="video/*" capture="environment"
               class="recognize-file" @change="onVideoPicked" />
      </div>
      <div class="hero-stats">
        <div><b>{{ trainingDays }}</b><span>本周训练日</span></div>
        <div><b>{{ currentDayHasItems ? itemsByDay(Number(day)).length : 0 }}</b><span>当日动作</span></div>
        <div><b>{{ fatigue.fatigueScore }}</b><span>疲劳指数</span></div>
      </div>
    </div>

    <section class="training-board">
      <div class="plan-week m-week-row">
        <el-date-picker v-model="pickedDate" type="date" value-format="YYYY-MM-DD" :clearable="false"
                        :editable="false" placeholder="选择日期" size="small" style="width: 150px"
                        :cell-class-name="cellClassName" @panel-change="onPanelChange"
                        @change="onDatePicked" />
        <span>{{ isCurrentWeek ? '本周 ' : '' }}{{ currentWeekRange }}</span>
        <div class="m-actions">
          <el-button v-if="!activePlan" size="small" @click="openNewPlanPicker">创建计划</el-button>
          <template v-else>
            <el-button size="small" plain @click="openArchiveDialog">存为模板</el-button>
            <el-button size="small" plain type="primary" @click="openDayPicker">
              {{ currentDayHasItems ? '编辑计划' : '添加动作' }}
            </el-button>
          </template>
        </div>
      </div>
      <div class="week-strip">
        <button v-for="(d, idx) in days" :key="d.value" type="button" class="day-card"
                :class="{ active: day === String(d.value), today: isTabToday(idx), planned: itemsByDay(d.value).length }"
                @pointerup="selectDay(d.value)" @keyup.enter="selectDay(d.value)">
          <span>{{ d.label }}</span><b>{{ fmtMD(weekDates[idx]) }}</b>
        </button>
      </div>
      <div v-if="itemsByDay(Number(day)).length" class="item-list">
        <div v-for="it in itemsByDay(Number(day))" :key="it.id" class="train-item">
          <div>
            <div class="exercise">{{ it.exerciseName }}</div>
            <div class="detail">{{ it.muscleGroup }} · {{ it.weightKg ? it.weightKg + 'kg · ' : '' }}{{ it.sets }}组x{{ it.reps }}{{ it.muscleGroup === '有氧' ? '分钟' : '次' }}</div>
          </div>
          <div class="set-chips">
            <span v-for="i in it.sets" :key="i"
                  class="set-chip" :class="{ done: isSetDone(it.id, i), readonly: !isViewingToday }"
                  @click="isViewingToday && onSetChip(it, i)">
              {{ isSetDone(it.id, i) ? '✓' : i }}
            </span>
          </div>
        </div>
      </div>
      <div v-else class="empty-workout">
        <div class="empty-workout-icon">🏋️</div>
        <h4>{{ activePlan ? '今天让肌肉休息一下' : '从第一份训练计划开始' }}</h4>
        <p>{{ activePlan ? '这天没有安排动作，也可以添加一次轻量训练' : '选择动作自由创建，或让 AI 根据目标生成计划' }}</p>
        <div class="empty-actions">
          <el-button v-if="activePlan" size="small" type="primary" round plain @click="openDayPicker">为这天添加动作</el-button>
          <template v-else>
            <el-button size="small" type="primary" round @click="openNewPlanPicker">为这天创建计划</el-button>
            <el-button size="small" round plain @click="$router.push('/m/chat')">让 AI 帮你生成</el-button>
          </template>
        </div>
      </div>
    </section>

    <!-- 动作选择器：新建计划 / 按天编辑 双模式（与 PC 端一致，头部按钮直接打开） -->
    <ExercisePicker :visible="pickerVisible" :mode="pickerMode" :plan-id="activePlan?.id"
                    :day-of-week="Number(day)"
                    @close="pickerVisible = false" @finish="onBasketFinish" @apply="onPickerApply" />

    <el-dialog v-model="recognitionProgressVisible" title="AI 正在分析" width="90%" style="max-width: 380px"
               append-to-body :show-close="false" :close-on-click-modal="false" :close-on-press-escape="false">
      <div class="exercise-progress-body">
        <div v-if="recognitionPreview" class="progress-image-wrap">
          <img :src="recognitionPreview" class="progress-image" alt="正在识别的动作或器械" />
          <span class="scan-line" />
        </div>
        <div v-else class="progress-ai-icon">AI</div>
        <div v-for="(step, index) in recognitionSteps" :key="step" class="progress-step"
             :class="{ active: index === recognitionStep, done: index < recognitionStep }">
          <span class="step-dot">{{ index < recognitionStep ? '✓' : index + 1 }}</span>
          <span>{{ step }}</span>
        </div>
        <div class="progress-note">分析需要一些时间，请稍候，完成后会自动展示识别结果。</div>
      </div>
    </el-dialog>

    <!-- 拍照识别动作/器械，直接加入当天 -->
    <el-dialog v-model="recognitionVisible" title="AI 动作/器械识别" width="90%" style="max-width: 420px" append-to-body>
      <div class="recognition-body">
        <img v-if="recognitionPreview" :src="recognitionPreview" class="recognition-preview" alt="待识别动作或器械" />
        <div v-if="recognitionResult">
          <div class="recognized-name">
            {{ recognitionResult.matchedExercise?.name || recognitionResult.name }}
          </div>
          <div class="recognized-meta">
            <el-tag size="small">{{ recognitionResult.matchedExercise?.muscleGroup || recognitionResult.muscleGroup || '未识别肌群' }}</el-tag>
            <el-tag size="small" type="info">
              {{ recognitionResult.matchedExercise?.equipment || recognitionResult.equipment || '未识别器械' }}
            </el-tag>
            <span class="confidence">置信度 {{ Math.round((recognitionResult.confidence || 0) * 100) }}%</span>
          </div>
          <div v-if="recognitionResult.note" class="recognition-note">{{ recognitionResult.note }}</div>
          <div v-if="recognitionResult.alternatives?.length" class="recognition-note">
            相近动作：{{ recognitionResult.alternatives.join('、') }}
          </div>
          <div class="recognition-tip">将添加到 {{ dayNames[Number(day)] }}：默认 4 组 × 10 次，添加后可编辑调整。</div>
        </div>
        <el-empty v-else description="未识别到健身动作或器械，请换一张清晰图片" :image-size="60" />
      </div>
      <template #footer>
        <el-button @click="recognitionVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!recognitionResult?.name" :loading="addingRecognized" @click="confirmRecognized">
          加入当天动作
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="videoDialogVisible" title="录制识别视频" width="90%" style="max-width: 420px"
               append-to-body :show-close="false" :close-on-click-modal="false" :close-on-press-escape="false">
      <div class="video-recorder">
        <video ref="videoElement" class="video-preview" muted playsinline autoplay />
        <div class="recording-status">
          <span class="recording-dot" :class="{ active: videoRecording }" />
          {{ videoStarting ? '正在启动相机…' : `录制中 ${recordingSeconds.toFixed(1)} / 5.0 秒` }}
        </div>
        <el-progress :percentage="recordingProgress" :show-text="false" :stroke-width="6" />
        <p>将器械或动作保持在画面中央，最长录制 5 秒，松开按钮可提前结束。</p>
      </div>
      <template #footer>
        <el-button @click="cancelVideoRecording">取消</el-button>
        <el-button type="primary" :disabled="!videoRecording" @click="finishVideoRecording">完成并识别</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="planInfoVisible" title="编辑计划信息" width="90%" style="max-width: 420px">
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
    <el-dialog v-model="newPlanVisible" title="创建训练计划" width="90%" style="max-width: 420px">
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

    <el-dialog v-model="archiveVisible" title="存为计划模板" width="90%" style="max-width: 400px">
      <el-input v-model="archiveName" placeholder="如：增肌三分化模板" maxlength="100" />
      <template #footer>
        <el-button size="large" style="width: 100%" type="primary" :loading="archiveSaving" @click="saveArchive">
          保存存档
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="checkinVisible" title="组打卡" width="90%" style="max-width: 400px">
      <div class="checkin-form">
        <div class="checkin-exercise">{{ currentItem?.exerciseName }} · 第 {{ form.setNo }} 组</div>
        <div class="field">
          <span>{{ currentItem?.muscleGroup === '有氧' ? '完成时长(分钟)' : '完成次数' }}</span>
          <el-input-number v-model="form.repsDone" :min="1" :max="100" size="large" />
        </div>
        <div v-if="currentItem?.muscleGroup !== '有氧'" class="field">
          <span>重量(kg)</span>
          <el-input-number v-model="form.weightUsed" :min="0" :max="500" :precision="1" size="large" />
        </div>
      </div>
      <template #footer>
        <el-button size="large" style="width: 100%" type="success" :loading="saving" @click="doCheckin">
          确认打卡
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { workoutApi, archiveApi, exerciseApi, type FatigueResult, type WorkoutItem, type WorkoutPlan } from '../../api'
import ExercisePicker, { type ApplyDiff, type BasketItem } from '../ExercisePicker.vue'
import { useDateMarks } from '../../utils/useDateMarks'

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

/** 切换训练日：刷新该日期的打卡状态与疲劳值 */
function selectDay(value: number) {
  day.value = String(value)
  loadChecked()
  loadFatigue()
}

/** 选择日期：展示该日期所在的一周，并加载该周对应的计划 */
async function onDatePicked(val: string) {
  if (!val) return
  const d = new Date(`${val}T00:00:00`)
  day.value = String(d.getDay() || 7)
  await load()
  loadMarkedDates(val)
}

const activePlan = ref<WorkoutPlan>()
const items = ref<WorkoutItem[]>([])

const pickerVisible = ref(false)
const pickerMode = ref<'new-plan' | 'edit-day'>('new-plan')
const basket = ref<BasketItem[]>([])
const newPlanVisible = ref(false)
const planSaving = ref(false)
const newPlanForm = reactive({ title: '', goal: '增肌', daysPerWeek: 4 })
const planInfoVisible = ref(false)
const planInfoSaving = ref(false)
const planInfoForm = reactive({ dayTitle: '', goal: '增肌' })

// ---- 拍照识别动作/器械（训练页入口，直接加入当天） ----
const recognizeInput = ref<HTMLInputElement>()
const recognizing = ref(false)
const addingRecognized = ref(false)
const recognitionVisible = ref(false)
const recognitionPreview = ref('')
const recognitionResult = ref<any>(null)
const recognitionProgressVisible = ref(false)
const recognitionStep = ref(0)
const recognitionSteps = ['正在读取并优化画面', '正在识别器械和动作', '正在匹配动作库', '正在整理识别结果']
let recognitionProgressTimer: number | undefined
const muscleGroups = ['胸', '背', '腿', '肩', '手臂', '核心', '有氧']
const videoInput = ref<HTMLInputElement>()
const videoElement = ref<HTMLVideoElement>()
const videoDialogVisible = ref(false)
const videoStarting = ref(false)
const videoRecording = ref(false)
const recordingSeconds = ref(0)
const recordingProgress = computed(() => Math.min(100, recordingSeconds.value / 5 * 100))
let pressTimer: number | undefined
let autoStopTimer: number | undefined
let progressTimer: number | undefined
let longPressTriggered = false
let suppressRecognitionClick = false
let stopRequested = false
let videoCancelled = false
let mediaRecorder: MediaRecorder | null = null
let mediaStream: MediaStream | null = null
let recordedFrame: Promise<File> | null = null

const checkinVisible = ref(false)
const saving = ref(false)
const currentItem = ref<WorkoutItem>()
const form = reactive({ setNo: 1, repsDone: 10, weightUsed: 0 })
const fatigue = ref<FatigueResult>({
  fatigueScore: 0, level: 'LOW', plannedVolume: 0, baselineVolume: 0,
  ratio: 0, baselineSource: '暂无训练安排', alertCreated: false,
})

const itemsByDay = (d: number) => items.value.filter((i) => i.dayOfWeek === d)

/** 计划周区间文本，如 11/16-11/22 */
function weekRangeText(ws: string) {
  const mon = new Date(`${ws}T00:00:00`)
  const sun = new Date(mon)
  sun.setDate(mon.getDate() + 6)
  return `${fmtMD(mon)}-${fmtMD(sun)}`
}
/** 当前查看那天是否有训练动作（决定头部按钮显示 编辑计划 还是 添加动作） */
const currentDayHasItems = computed(() => itemsByDay(Number(day.value)).length > 0)
const trainingDays = computed(() => new Set(items.value.map((item) => item.dayOfWeek)).size)

async function load() {
  const p: any = await workoutApi.plans()
  const weekStart = fmtISO(weekDates.value[0])
  const weekPlans = p.data.filter((x: WorkoutPlan) => x.weekStart === weekStart)
  activePlan.value = weekPlans.find((x: WorkoutPlan) => x.status === 'ACTIVE') ?? weekPlans[0]
  if (activePlan.value) {
    const it: any = await workoutApi.items(activePlan.value.id)
    items.value = it.data
    const titles: any = await workoutApi.dayTitles(activePlan.value.id)
    dayTitles.value = titles.data ?? {}
  } else {
    items.value = []
    dayTitles.value = {}
  }
  await loadChecked()
  await loadFatigue()
}

async function loadFatigue() {
  try {
    const res: any = await workoutApi.evaluateFatigue(fmtISO(currentTabDate.value))
    fatigue.value = res.data
  } catch {
    // 疲劳指数失败不影响训练计划
  }
}

// ---- 新建计划（Keep式：先选动作进篮子，再创建计划） ----

function openNewPlanPicker() {
  pickerMode.value = 'new-plan'
  pickerVisible.value = true
}

/** 按天添加/编辑：打开与 PC 端一致的动作选择器，编辑当前选中那一天 */
function openDayPicker() {
  if (!activePlan.value) return
  pickerMode.value = 'edit-day'
  pickerVisible.value = true
}

/** 编辑计划：按差异一次性提交 新增/修改/删除（与 PC 端同一套逻辑） */
async function onPickerApply(diff: ApplyDiff) {
  if (!activePlan.value) return
  for (const r of diff.removed) {
    try { await workoutApi.removeItem(r.itemId) } catch { /* 拦截器已提示 */ }
  }
  for (const b of diff.updated) {
    try {
      await workoutApi.updateItem(b.itemId!, {
        exerciseName: b.name, muscleGroup: b.muscleGroup,
        dayOfWeek: b.dayOfWeek ?? 1, sets: b.sets, reps: b.reps, weightKg: b.weightKg ?? null,
      })
    } catch { /* 拦截器已提示 */ }
  }
  for (const b of diff.added) {
    try {
      await workoutApi.addItem(activePlan.value.id, {
        exerciseName: b.name, muscleGroup: b.muscleGroup,
        dayOfWeek: b.dayOfWeek ?? Number(day.value), sets: b.sets, reps: b.reps, weightKg: b.weightKg ?? null,
      })
    } catch { /* 拦截器已提示 */ }
  }
  ElMessage.success('已保存')
  pickerVisible.value = false
  const it: any = await workoutApi.items(activePlan.value.id)
  items.value = it.data
  await loadFatigue()
  loadMarkedDates(pickedDate.value)
}

function onBasketFinish(selected: BasketItem[]) {
  basket.value = selected
  pickerVisible.value = false
  newPlanForm.title = ''
  newPlanVisible.value = true
}

function openPlanInfo() {
  if (!activePlan.value) return
  planInfoForm.dayTitle = dayTitles.value[String(day.value)] || ''
  planInfoForm.goal = activePlan.value.goal || ''
  planInfoVisible.value = true
}

async function savePlanInfo() {
  planInfoSaving.value = true
  try {
    const [res, titleRes]: any[] = await Promise.all([
      workoutApi.updatePlan(activePlan.value!.id, { title: activePlan.value!.title, goal: planInfoForm.goal }),
      workoutApi.updateDayTitle(activePlan.value!.id, Number(day.value), planInfoForm.dayTitle),
    ])
    activePlan.value = res.data
    dayTitles.value = titleRes.data ?? {}
    planInfoVisible.value = false
    ElMessage.success('计划信息已更新')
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
    ElMessage.success('计划已创建，动作已分配到各训练日，点「编辑」可微调')
    newPlanVisible.value = false
    await load()
    loadMarkedDates(pickedDate.value)
  } finally {
    planSaving.value = false
  }
}

function clearPressTimer() {
  if (pressTimer !== undefined) window.clearTimeout(pressTimer)
  pressTimer = undefined
}

function startRecognitionPress(event: PointerEvent) {
  if (recognizing.value || event.button !== 0) return
  clearPressTimer()
  suppressRecognitionClick = false
  longPressTriggered = false
  stopRequested = false
  videoCancelled = false
  pressTimer = window.setTimeout(() => {
    longPressTriggered = true
    suppressRecognitionClick = true
    void startVideoRecording()
  }, 500)
}

function endRecognitionPress() {
  clearPressTimer()
  if (!longPressTriggered) return
  stopRequested = true
  finishVideoRecording()
}

function cancelRecognitionPress() {
  if (!longPressTriggered) clearPressTimer()
}

function onRecognitionClick() {
  if (suppressRecognitionClick) {
    suppressRecognitionClick = false
    return
  }
  if (!recognizing.value) recognizeInput.value?.click()
}

function recorderOptions(): MediaRecorderOptions | undefined {
  const mimeType = ['video/mp4', 'video/webm;codecs=vp8', 'video/webm']
    .find((type) => MediaRecorder.isTypeSupported(type))
  return mimeType ? { mimeType } : undefined
}

async function startVideoRecording() {
  if (!window.isSecureContext || !navigator.mediaDevices?.getUserMedia || typeof MediaRecorder === 'undefined') {
    ElMessage.info('当前浏览器将调起系统录像，请选择不超过 5 秒的视频')
    videoInput.value?.click()
    return
  }
  videoDialogVisible.value = true
  videoStarting.value = true
  recordingSeconds.value = 0
  await nextTick()
  try {
    mediaStream = await navigator.mediaDevices.getUserMedia({
      video: { facingMode: { ideal: 'environment' }, width: { ideal: 1280 }, height: { ideal: 720 } },
      audio: false,
    })
    if (stopRequested || videoCancelled) {
      cleanupVideoRecorder()
      return
    }
    if (!videoElement.value) throw new Error('视频预览初始化失败')
    videoElement.value.srcObject = mediaStream
    await videoElement.value.play()
    mediaRecorder = new MediaRecorder(mediaStream, recorderOptions())
    mediaRecorder.onstop = async () => {
      const shouldRecognize = !videoCancelled
      const frame = recordedFrame
      cleanupVideoRecorder()
      if (!shouldRecognize || !frame) return
      try {
        await recognizeImage(await frame)
      } catch (error) {
        console.error(error)
        ElMessage.error('视频画面提取失败，请重新录制')
      }
    }
    mediaRecorder.onerror = () => {
      ElMessage.error('录像失败，请重试')
      cancelVideoRecording()
    }
    mediaRecorder.start()
    videoStarting.value = false
    videoRecording.value = true
    const startedAt = performance.now()
    progressTimer = window.setInterval(() => {
      recordingSeconds.value = Math.min(5, (performance.now() - startedAt) / 1000)
    }, 100)
    autoStopTimer = window.setTimeout(finishVideoRecording, 5000)
    if (stopRequested) finishVideoRecording()
  } catch (error: any) {
    if (!videoCancelled) {
      ElMessage.warning(error?.name === 'NotAllowedError' ? '请允许使用相机后再长按录像' : '无法启动相机，请检查相机权限')
    }
    cleanupVideoRecorder()
  }
}

function finishVideoRecording() {
  if (!mediaRecorder || mediaRecorder.state === 'inactive') return
  stopRequested = true
  videoRecording.value = false
  if (autoStopTimer !== undefined) window.clearTimeout(autoStopTimer)
  if (progressTimer !== undefined) window.clearInterval(progressTimer)
  try {
    recordedFrame = captureCurrentVideoFrame()
  } catch (error) {
    console.error(error)
    ElMessage.error('无法获取视频画面，请重新录制')
  }
  mediaRecorder.stop()
}

function captureCurrentVideoFrame(): Promise<File> {
  const video = videoElement.value
  if (!video?.videoWidth || !video.videoHeight) throw new Error('相机画面尚未准备好')
  const scale = Math.min(1, 1280 / Math.max(video.videoWidth, video.videoHeight))
  const canvas = document.createElement('canvas')
  canvas.width = Math.round(video.videoWidth * scale)
  canvas.height = Math.round(video.videoHeight * scale)
  const context = canvas.getContext('2d')
  if (!context) throw new Error('当前浏览器不支持视频画面提取')
  context.drawImage(video, 0, 0, canvas.width, canvas.height)
  return new Promise((resolve, reject) => {
    canvas.toBlob((blob) => {
      if (blob) resolve(new File([blob], 'exercise-video.jpg', { type: 'image/jpeg' }))
      else reject(new Error('视频画面提取失败'))
    }, 'image/jpeg', 0.85)
  })
}

function cancelVideoRecording() {
  videoCancelled = true
  stopRequested = true
  recordedFrame = null
  if (mediaRecorder && mediaRecorder.state !== 'inactive') mediaRecorder.stop()
  else cleanupVideoRecorder()
}

function cleanupVideoRecorder() {
  if (autoStopTimer !== undefined) window.clearTimeout(autoStopTimer)
  if (progressTimer !== undefined) window.clearInterval(progressTimer)
  autoStopTimer = undefined
  progressTimer = undefined
  mediaStream?.getTracks().forEach((track) => track.stop())
  mediaStream = null
  mediaRecorder = null
  if (videoElement.value) videoElement.value.srcObject = null
  videoDialogVisible.value = false
  videoStarting.value = false
  videoRecording.value = false
  recordedFrame = null
}

async function onVideoPicked(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  try {
    if (file.size > 50 * 1024 * 1024) throw new Error('视频不能超过 50MB')
    await recognizeImage(await extractVideoFrame(file))
  } catch (error: any) {
    console.error(error)
    ElMessage.warning(error?.message || '视频读取失败，请重新录制')
  } finally {
    input.value = ''
  }
}

async function extractVideoFrame(file: File): Promise<File> {
  const source = URL.createObjectURL(file)
  const video = document.createElement('video')
  video.muted = true
  video.playsInline = true
  video.preload = 'auto'
  try {
    const loadedData = new Promise<void>((resolve, reject) => {
      video.onloadeddata = () => resolve()
      video.onerror = () => reject(new Error('当前浏览器无法读取该视频'))
    })
    const metadata = new Promise<void>((resolve, reject) => {
      video.onloadedmetadata = () => resolve()
      video.onerror = () => reject(new Error('当前浏览器无法读取该视频'))
    })
    video.src = source
    await metadata
    if (Number.isFinite(video.duration) && video.duration > 5.2) {
      throw new Error('请选择不超过 5 秒的视频')
    }
    const seekTo = Math.min(2.5, Math.max(0, video.duration / 2))
    if (seekTo > 0 && Number.isFinite(seekTo)) {
      const seeked = new Promise<void>((resolve, reject) => {
        video.onseeked = () => resolve()
        video.onerror = () => reject(new Error('视频画面提取失败'))
      })
      video.currentTime = seekTo
      await seeked
    } else {
      await loadedData
    }
    if (!video.videoWidth || !video.videoHeight) throw new Error('视频中没有可用画面')
    const scale = Math.min(1, 1280 / Math.max(video.videoWidth, video.videoHeight))
    const canvas = document.createElement('canvas')
    canvas.width = Math.round(video.videoWidth * scale)
    canvas.height = Math.round(video.videoHeight * scale)
    const context = canvas.getContext('2d')
    if (!context) throw new Error('当前浏览器不支持视频画面提取')
    context.drawImage(video, 0, 0, canvas.width, canvas.height)
    return await new Promise<File>((resolve, reject) => {
      canvas.toBlob((blob) => {
        if (blob) resolve(new File([blob], 'exercise-video.jpg', { type: 'image/jpeg' }))
        else reject(new Error('视频画面提取失败'))
      }, 'image/jpeg', 0.85)
    })
  } finally {
    video.removeAttribute('src')
    video.load()
    URL.revokeObjectURL(source)
  }
}

async function onRecognizeFromToolbar(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  try {
    if (file.size > 20 * 1024 * 1024) throw new Error('原始图片不能超过 20MB')
    await recognizeImage(file)
  } catch (error: any) {
    console.error(error)
    if (error?.message) ElMessage.warning(error.message)
  } finally {
    input.value = ''
  }
}

async function recognizeImage(file: File) {
  recognizing.value = true
  recognitionStep.value = 0
  recognitionProgressVisible.value = true
  if (recognitionPreview.value) URL.revokeObjectURL(recognitionPreview.value)
  recognitionPreview.value = URL.createObjectURL(file)
  recognitionProgressTimer = window.setInterval(() => {
    if (recognitionStep.value < recognitionSteps.length - 2) recognitionStep.value++
  }, 1800)
  try {
    const compressed = await compressImage(file)
    const originalPreview = recognitionPreview.value
    recognitionPreview.value = URL.createObjectURL(compressed)
    if (originalPreview) URL.revokeObjectURL(originalPreview)
    recognitionStep.value = Math.max(recognitionStep.value, 1)
    const res: any = await exerciseApi.recognize(compressed)
    recognitionStep.value = recognitionSteps.length - 1
    recognitionResult.value = res.data ?? null
    await new Promise((resolve) => window.setTimeout(resolve, 250))
    recognitionProgressVisible.value = false
    recognitionVisible.value = true
  } finally {
    if (recognitionProgressTimer !== undefined) window.clearInterval(recognitionProgressTimer)
    recognitionProgressTimer = undefined
    recognitionProgressVisible.value = false
    recognizing.value = false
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
    return new File([blob], 'exercise.jpg', { type: 'image/jpeg' })
  } finally {
    URL.revokeObjectURL(source)
  }
}

async function confirmRecognized() {
  const r = recognitionResult.value
  if (!activePlan.value || (!r?.name && !r?.matchedExercise?.name)) return
  const matched = r.matchedExercise
  const name = matched?.name || String(r.name).trim()
  const rawGroup = matched?.muscleGroup || r.muscleGroup
  const muscleGroup = muscleGroups.includes(rawGroup) ? rawGroup : '核心'
  const isAerobic = muscleGroup === '有氧'
  addingRecognized.value = true
  try {
    await workoutApi.addItem(activePlan.value.id, {
      exerciseName: name,
      muscleGroup,
      dayOfWeek: Number(day.value),
      sets: isAerobic ? 1 : 4,
      reps: isAerobic ? 30 : 10,
      weightKg: null,
    })
    ElMessage.success(`已添加到${dayNames[Number(day.value)]}：${name}`)
    recognitionVisible.value = false
    const it: any = await workoutApi.items(activePlan.value.id)
    items.value = it.data
    await loadFatigue()
    loadMarkedDates(pickedDate.value)
  } finally {
    addingRecognized.value = false
  }
}

// ---- 存为模板（计划存档，与 PC 端一致） ----

const archiveVisible = ref(false)
const archiveName = ref('')
const archiveSaving = ref(false)

function openArchiveDialog() {
  if (!activePlan.value) return
  archiveName.value = activePlan.value.title.replace(/（.*?）/g, '').trim() || activePlan.value.title
  archiveVisible.value = true
}

async function saveArchive() {
  if (!archiveName.value.trim()) {
    ElMessage.warning('请填写存档名称')
    return
  }
  archiveSaving.value = true
  try {
    await archiveApi.create({ planId: activePlan.value!.id, name: archiveName.value.trim() })
    ElMessage.success('已保存为模板，可在「我的 → 计划存档」管理')
    archiveVisible.value = false
  } finally {
    archiveSaving.value = false
  }
}

// ---- 打卡（按组） ----

const checkedToday = ref<Record<number, number[]>>({})

function isSetDone(itemId: number, setNo: number) {
  return (checkedToday.value[itemId] ?? []).includes(setNo)
}

async function loadChecked() {
  const res: any = await workoutApi.todayChecked(fmtISO(currentTabDate.value))
  checkedToday.value = res.data ?? {}
}

function onSetChip(item: WorkoutItem, setNo: number) {
  if (isSetDone(item.id, setNo)) {
    undoSet(item, setNo)
  } else {
    openCheckin(item, setNo)
  }
}

function openCheckin(item: WorkoutItem, setNo: number) {
  currentItem.value = item
  form.setNo = setNo
  form.repsDone = item.reps
  form.weightUsed = item.weightKg ?? 0
  checkinVisible.value = true
}

async function doCheckin() {
  saving.value = true
  try {
    await workoutApi.checkin({ itemId: currentItem.value!.id, ...form })
    ElMessage.success(`第 ${form.setNo} 组打卡成功`)
    checkinVisible.value = false
    await loadChecked()
    await loadFatigue()
  } finally {
    saving.value = false
  }
}

async function undoSet(item: WorkoutItem, setNo: number) {
  await ElMessageBox.confirm(
    `撤销「${item.exerciseName}」第 ${setNo} 组的打卡记录？`,
    '撤销组打卡',
    { type: 'warning', confirmButtonText: '撤销', cancelButtonText: '取消' },
  )
  await workoutApi.undoSetCheckin(item.id, setNo, fmtISO(currentTabDate.value))
  ElMessage.success('已撤销该组')
  await loadChecked()
}

onBeforeUnmount(() => {
  clearPressTimer()
  if (recognitionProgressTimer !== undefined) window.clearInterval(recognitionProgressTimer)
  videoCancelled = true
  if (mediaRecorder && mediaRecorder.state !== 'inactive') mediaRecorder.stop()
  else cleanupVideoRecorder()
  if (recognitionPreview.value) URL.revokeObjectURL(recognitionPreview.value)
})

onMounted(async () => {
  load()
  loadChecked()
  loadMarkedDates(pickedDate.value)
})
</script>

<style scoped>
.training-hero {
  padding: 17px; border-radius: 16px; color: #fff;
  background: linear-gradient(135deg, #172554 0%, #4f46e5 58%, #7c3aed 100%);
  box-shadow: 0 10px 24px rgba(79, 70, 229, 0.23);
}
.hero-main { display: grid; grid-template-columns: minmax(0, 1fr) minmax(104px, 34%); align-items: center; gap: 12px; }
.hero-copy { min-width: 0; }
.hero-recognize-btn {
  min-height: 86px; padding: 12px 8px; display: flex; flex-direction: column;
  align-items: center; justify-content: center; gap: 7px; border-radius: 16px;
  border: 1px solid rgba(255,255,255,.32); color: #fff; cursor: pointer; white-space: nowrap;
  background: linear-gradient(145deg,rgba(255,255,255,.2),rgba(255,255,255,.09));
  box-shadow: inset 0 1px 0 rgba(255,255,255,.16),0 7px 18px rgba(23,20,75,.14);
  backdrop-filter: blur(8px); transition: transform .18s,background .18s,border-color .18s;
}
.hero-recognize-btn:hover { transform: translateY(-2px); border-color: rgba(255,255,255,.55); background: rgba(255,255,255,.22); }
.hero-recognize-btn:active { transform: scale(.97); }
.hero-recognize-btn:focus-visible { outline: 2px solid #fff; outline-offset: 3px; }
.hero-recognize-btn:disabled { opacity: .72; cursor: wait; transform: none; }
.camera-icon { width: 44px; height: 34px; filter: drop-shadow(0 4px 4px rgba(15,23,42,.25)); }
.hero-recognize-btn.is-loading .camera-icon { animation: camera-pulse 1s ease-in-out infinite alternate; }
.recognition-label { display: flex; flex-direction: column; align-items: center; }
.recognition-label b { font-size: 11px; font-weight: 600; line-height: 1.45; white-space: nowrap; }
@keyframes camera-pulse { from { opacity: .45; transform: scale(.92); } to { opacity: 1; transform: scale(1); } }
.hero-overline { font-size: 9px; letter-spacing: 1.6px; opacity: 0.55; }
.training-hero h3 { margin: 7px 0 0; font-size: 20px; }
.training-hero p { margin: 6px 0 0; font-size: 12px; opacity: 0.75; }
.plan-info-btn { margin-top: 10px; padding: 5px 10px; border: 1px solid rgba(255,255,255,.3); border-radius: 999px; background: rgba(255,255,255,.12); color: #fff; font-size: 11px; cursor: pointer; }
.hero-stats { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-top: 14px; }
.hero-stats > div { padding: 8px 4px; border-radius: 10px; text-align: center; background: rgba(255,255,255,.12); }
.hero-stats b { display: block; font-size: 20px; }
.hero-stats span { display: block; margin-top: 2px; font-size: 10px; opacity: .72; }
.m-actions { display: flex; gap: 6px; align-items: center; justify-content: flex-end; margin: 0; flex-shrink: 0; flex-wrap: wrap; }
.recognize-file { display: none; }
.hero-recognize-btn { touch-action: manipulation; user-select: none; -webkit-user-select: none; -webkit-touch-callout: none; }
.video-recorder { text-align: center; }
.video-preview { display: block; width: 100%; aspect-ratio: 4 / 3; object-fit: cover; border-radius: 14px; background: #111827; }
.recording-status { display: flex; justify-content: center; align-items: center; gap: 7px; margin: 12px 0 8px; color: #4b5563; font-size: 13px; }
.recording-dot { width: 9px; height: 9px; border-radius: 50%; background: #a8b0bd; }
.recording-dot.active { background: #f56c6c; box-shadow: 0 0 0 4px rgba(245,108,108,.14); animation: recording-pulse 1s ease-in-out infinite alternate; }
.video-recorder p { margin: 10px 0 0; color: #909399; font-size: 12px; line-height: 1.6; }
@keyframes recording-pulse { from { opacity: .45; } to { opacity: 1; } }
.exercise-progress-body { padding: 0 4px; }
.progress-image-wrap { position: relative; width: fit-content; max-width: 100%; margin: 0 auto 16px; overflow: hidden; border-radius: 14px; background: #f0f2f7; }
.progress-image { display: block; max-width: 100%; max-height: 180px; object-fit: contain; }
.scan-line { position: absolute; left: 4%; right: 4%; top: 8%; height: 2px; border-radius: 999px; background: #79b8ff; box-shadow: 0 0 10px 2px rgba(64,158,255,.55); animation: scan-image 2s ease-in-out infinite alternate; }
.progress-ai-icon { width: 58px; height: 58px; margin: 4px auto 18px; display: grid; place-items: center; border-radius: 18px; color: #fff; font-size: 21px; font-weight: 700; background: linear-gradient(135deg,#409eff,#7468f2); box-shadow: 0 8px 20px rgba(79,70,229,.2); animation: progress-pulse 1.2s infinite; }
.progress-step { display: flex; align-items: center; gap: 10px; padding: 8px 0; color: #b0b5bf; font-size: 13px; transition: color .2s; }
.progress-step.active { color: #409eff; font-weight: 600; }
.progress-step.done { color: #67c23a; }
.step-dot { width: 24px; height: 24px; flex: 0 0 24px; border-radius: 50%; background: #f0f2f5; display: flex; align-items: center; justify-content: center; font-size: 12px; }
.progress-step.active .step-dot { background: #409eff; color: #fff; box-shadow: 0 0 0 4px rgba(64,158,255,.12); }
.progress-step.done .step-dot { background: #67c23a; color: #fff; }
.progress-note { margin-top: 12px; color: #9aa0aa; font-size: 12px; line-height: 1.6; text-align: center; }
@keyframes scan-image { from { top: 8%; } to { top: 90%; } }
@keyframes progress-pulse { 50% { transform: scale(1.07); } }
.recognition-body { text-align: center; }
.recognition-preview { display: block; max-width: 100%; max-height: 220px; margin: 0 auto 12px; border-radius: 10px; }
.recognized-name { font-size: 18px; font-weight: 700; color: #303645; }
.recognized-meta { display: flex; justify-content: center; align-items: center; gap: 8px; margin-top: 10px; flex-wrap: wrap; }
.confidence { color: #9aa0aa; font-size: 12px; }
.recognition-note { margin-top: 8px; color: #606266; font-size: 13px; line-height: 1.6; text-align: left; }
.recognition-tip { margin-top: 12px; color: #9aa0aa; font-size: 12px; }
.m-actions :deep(.el-button) { margin-left: 0; padding: 7px 10px; }
.training-board { margin-top: 18px; }
.week-strip {
  display: flex; gap: 8px; overflow-x: auto; padding: 4px 2px 12px;
  scroll-snap-type: x proximity; -webkit-overflow-scrolling: touch;
}
.day-card {
  flex: 0 0 67px; padding: 10px 5px; border: 1px solid #e9ebf3; border-radius: 13px;
  background: #fff; color: #7b8495; cursor: pointer; scroll-snap-align: start;
  transition: transform .18s, background .18s, box-shadow .18s;
}
.day-card span { display: block; font-size: 11px; }
.day-card b { display: block; margin-top: 4px; font-size: 13px; }
.day-card.planned { border-color: #d9dcff; color: #5b5fcf; }
.day-card.today { box-shadow: inset 0 0 0 1px #8b9cff; }
.day-card.active {
  border-color: transparent; color: #fff; transform: translateY(-2px);
  background: linear-gradient(135deg,#667eea,#7c4dff);
  box-shadow: 0 7px 16px rgba(102,126,234,.25);
}
.empty-workout {
  padding: 24px 18px; border-radius: 18px; text-align: center;
  background: linear-gradient(145deg,#fff,#f3f1ff); border: 1px solid #ece9ff;
}
.empty-workout-icon { font-size: 34px; margin-bottom: 8px; }
.empty-workout h4 { margin: 0; color: #303645; font-size: 17px; }
.empty-workout p { margin: 8px auto 16px; max-width: 270px; color: #8a8f99; font-size: 12px; line-height: 1.7; }
.empty-actions { display: flex; justify-content: center; gap: 8px; flex-wrap: wrap; }
.plan-week { color: #909399; font-size: 12px; margin-bottom: 8px; }
.m-week-row { display: flex; align-items: center; justify-content: space-between; gap: 8px; flex-wrap: wrap; }
.item-list { display: flex; flex-direction: column; gap: 10px; }
.train-item {
  position: relative; display: flex; justify-content: space-between; align-items: center;
  padding: 13px 12px 13px 15px; background: #fff; border-radius: 12px; gap: 10px; flex-wrap: wrap;
  border: 1px solid #eef0f6; box-shadow: 0 4px 12px rgba(31,35,41,.04);
}
.train-item::before {
  content: ''; position: absolute; left: 0; top: 14px; bottom: 14px; width: 3px;
  border-radius: 3px; background: linear-gradient(#667eea,#8b5cf6);
}
.exercise { font-weight: 600; font-size: 16px; }
.detail { color: #999; font-size: 12px; margin-top: 2px; }
.checkin-form { display: flex; flex-direction: column; gap: 14px; }
.checkin-exercise { font-weight: 700; font-size: 18px; text-align: center; }
.field { display: flex; justify-content: space-between; align-items: center; }
.field > span { color: #666; }
</style>

<style scoped>
.set-chips { display: flex; gap: 6px; flex-wrap: wrap; }
.set-chip {
  display: inline-flex; align-items: center; justify-content: center;
  width: 32px; height: 32px; border-radius: 10px;
  border: 1px solid #e1e5ef; color: #7b8495; font-size: 13px;
  background: #f8f9fc; cursor: pointer; transition: transform .15s, background .15s;
}
.set-chip:active { transform: scale(0.94); }
.set-chip.done { background: linear-gradient(135deg,#67c23a,#4ea72c); border-color: transparent; color: #fff; box-shadow: 0 4px 10px rgba(103,194,58,.22); }
/* 查看历史日期：打卡格子只读 */
.set-chip.readonly { cursor: default; opacity: 0.85; }
</style>
