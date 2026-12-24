import request from './request'

export interface BodyMetric {
  id: number
  userId: number
  weightKg: number
  bodyFat: number | null
  recordDate: string
}

export interface WorkoutPlan {
  id: number
  title: string
  goal: string
  status: string
  source: string
  /** 计划所属周的周一日期（YYYY-MM-DD），一天一计划 */
  weekStart?: string
  createTime: string
}

export interface WorkoutItem {
  id: number
  planId: number
  dayOfWeek: number
  exerciseName: string
  muscleGroup: string
  sets: number
  reps: number
  weightKg?: number | null
}

export interface KnowledgeFile {
  id: number
  fileName: string
  chunkCount: number
  createTime: string
}

export interface FoodItem {
  id: number
  name: string
  category: string
  icon?: string
  caloriesPer100g: number
  proteinPer100g: number
  carbsPer100g: number
  fatPer100g: number
  dataSource?: string
  custom?: boolean
}

export interface FoodRecognitionItem {
  recognizedName: string
  estimatedGrams: number
  confidence: number
  note: string
  matchedFood: FoodItem | null
  caloriesPer100g: number | null
  proteinPer100g: number | null
  carbsPer100g: number | null
  fatPer100g: number | null
}

export interface DietRecord {
  id: number
  recordDate: string
  mealType: string
  foodId: number
  foodName: string
  amountGrams: number
  calories: number
  proteinG: number
  carbsG: number
  fatG: number
}

export interface NutritionGoal {
  id: number
  goalType: string
  calorieTarget: number
  proteinTarget: number
  carbsTarget: number
  fatTarget: number
}

export interface NutritionSummary {
  calories: number
  protein: number
  carbs: number
  fat: number
}

export interface DailyNutrition {
  date: string
  records: DietRecord[]
  totals: NutritionSummary
  goal: NutritionGoal | null
  remaining: NutritionSummary | null
}

export interface CalorieBudget {
  bmr: number
  tdee: number
  goalType: string
  calorieTarget: number
  proteinTarget: number
  carbsTarget: number
  fatTarget: number
  weightKg: number
  heightCm: number
  age: number
  activityLevel: string
  formula: string
  note: string
}

export interface FatigueResult {
  fatigueScore: number
  level: 'LOW' | 'MEDIUM' | 'HIGH'
  plannedVolume: number
  baselineVolume: number
  ratio: number
  baselineSource: string
  alertCreated: boolean
}

export interface UserProfile {
  weightKg?: number | null
  heightCm?: number | null
  gender?: string | null
  birthDate?: string | null
  activityLevel?: string | null
}

export interface NoticeItem {
  noticeId: number
  title: string
  content: string
  type: string
  link?: string | null
  senderName: string
  createTime: string
  isRead: boolean
  readTime?: string | null
}

export interface AdminNotice {
  id: number
  title: string
  content: string
  type: string
  link?: string | null
  sendScope: string
  recipientCount: number
  readCount: number
  senderId: number
  senderName: string
  createTime: string
}

export interface CalendarMarks {
  trainingDates: string[]
  dietDates: string[]
}

export const authApi = {
  login: (data: { username: string; password: string }) => request.post('/auth/login', data),
  register: (data: { username: string; password: string; nickname?: string; heightCm?: number }) =>
    request.post('/auth/register', data),
}

export const dashboardApi = {
  overview: () => request.get('/dashboard/overview'),
}

export const adminApi = {
  overview: () => request.get('/admin/overview'),
  users: () => request.get('/admin/users'),
  updateRoles: (userId: number, roles: string[]) =>
    request.put(`/admin/users/${userId}/roles`, { roles }),
  /** 用户资料详情（基本信息+统计+最近体测） */
  userProfile: (userId: number) => request.get(`/admin/users/${userId}`),
  resetPassword: (userId: number, newPassword: string) =>
    request.put(`/admin/users/${userId}/reset-password`, { newPassword }),
  deleteUser: (userId: number) => request.delete(`/admin/users/${userId}`),
  /** 按类别重置用户数据：plan/archive/checkin/metric/diet/nutrition/customFood/notice */
  resetUserData: (userId: number, categories: string[]) =>
    request.post(`/admin/users/${userId}/reset-data`, { categories }),
  /** AI 教练开关：管理员在知识库管理页控制，关闭后用户发消息只收到提示 */
  aiCoachStatus: () => request.get('/admin/config/ai-coach'),
  setAiCoach: (enabled: boolean) => request.put('/admin/config/ai-coach', { enabled }),
  aiFeatures: () => request.get('/admin/config/ai-features'),
  setAiFeature: (feature: 'coach' | 'exercise' | 'food', enabled: boolean) =>
    request.put(`/admin/config/ai-features/${feature}`, { enabled }),
  notices: (): Promise<any> => request.get('/admin/notices'),
  sendNotice: (data: {
    title: string
    content: string
    type: string
    link?: string
    sendScope: 'ALL' | 'SPECIFIC'
    recipientIds?: number[]
  }) => request.post('/admin/notices', data),
}

export const metricApi = {
  list: (days?: number) => request.get('/metrics', { params: { days } }),
  add: (data: { weightKg: number; bodyFat?: number; recordDate?: string }) => request.post('/metrics', data),
  remove: (id: number) => request.delete(`/metrics/${id}`),
}

export interface ItemPayload {
  exerciseName: string
  muscleGroup: string
  dayOfWeek: number
  sets: number
  reps: number
  weightKg?: number | null
}

/** 创建计划时的动作项（训练日由后端按每周天数自动分摊） */
export interface PlanItemPayload {
  exerciseName: string
  muscleGroup: string
  sets: number
  reps: number
  weightKg?: number | null
  /** 指定训练日（1-7），空=轮流分配；从存档复用时带上原训练日 */
  dayOfWeek?: number
}

export interface PlanArchive {
  id: number
  name: string
  goal: string
  createTime: string
}

export interface PlanArchiveItem {
  id: number
  archiveId: number
  dayOfWeek: number
  exerciseName: string
  muscleGroup: string
  sets: number
  reps: number
  weightKg?: number | null
}

/** 存档内容项（创建/替换存档时的载荷） */
export interface ArchiveItemPayload {
  dayOfWeek: number
  exerciseName: string
  muscleGroup: string
  sets: number
  reps: number
  weightKg?: number | null
}

export const workoutApi = {
  plans: () => request.get('/plans'),
  createPlan: (data: {
    title: string
    goal: string
    daysPerWeek: number
    /** 计划所属周（任意一天，后端规范到周一），不传默认当前周 */
    weekStart?: string
    items: PlanItemPayload[]
  }) => request.post('/plans', data),
  updatePlan: (planId: number, data: { title: string; goal?: string }) =>
    request.put(`/plans/${planId}`, data),
  /** 计划按天名称：{ dayOfWeek: title } */
  dayTitles: (planId: number): Promise<any> => request.get(`/plans/${planId}/day-titles`),
  updateDayTitle: (planId: number, dayOfWeek: number, title: string): Promise<any> =>
    request.put(`/plans/${planId}/day-titles/${dayOfWeek}`, { title }),
  items: (planId: number) => request.get(`/plans/${planId}/items`),
  addItem: (planId: number, data: ItemPayload) => request.post(`/plans/${planId}/items`, data),
  updateItem: (itemId: number, data: ItemPayload) => request.put(`/items/${itemId}`, data),
  removeItem: (itemId: number) => request.delete(`/items/${itemId}`),
  checkin: (data: { itemId: number; setNo: number; repsDone: number; weightUsed?: number }) =>
    request.post('/checkins', data),
  recent: () => request.get('/checkins/recent'),
  /** 已打卡: {动作ID: [已打组号]}，默认今天，可传 date=YYYY-MM-DD 查历史日期 */
  todayChecked: (date?: string): Promise<any> =>
    request.get('/checkins/today', { params: date ? { date } : {} }),
  /** 撤销某动作某一组的打卡，可传 date 撤销历史记录 */
  undoSetCheckin: (itemId: number, setNo: number, date?: string) =>
    request.delete(`/checkins/today/${itemId}/${setNo}`, { params: date ? { date } : {} }),
  /** 系统自动计算当天训练疲劳指数，并在高负荷时生成站内提醒 */
  evaluateFatigue: (date?: string): Promise<any> =>
    request.post('/plans/fatigue/evaluate', null, { params: date ? { date } : {} }),
}

/** 计划存档（模板）：保存/管理/复用训练计划 */
export const archiveApi = {
  list: () => request.get('/plan-archives'),
  items: (archiveId: number) => request.get(`/plan-archives/${archiveId}/items`),
  /** 把训练计划快照保存为存档 */
  create: (data: { planId: number; name: string }) => request.post('/plan-archives', data),
  /** 从动作清单直接创建存档（选择器里"存为存档"） */
  createFromItems: (data: { name: string; goal?: string; items: ArchiveItemPayload[] }) =>
    request.post('/plan-archives/from-items', data),
  /** 整体替换存档内容（存档编辑） */
  replaceItems: (archiveId: number, data: { name?: string; goal?: string; items: ArchiveItemPayload[] }) =>
    request.put(`/plan-archives/${archiveId}/items`, data),
  rename: (archiveId: number, name: string) =>
    request.put(`/plan-archives/${archiveId}`, { name }),
  remove: (archiveId: number) => request.delete(`/plan-archives/${archiveId}`),
}

export interface Exercise {
  id: number
  name: string
  muscleGroup: string
  equipment?: string
  tips?: string
  imageUrl?: string
  sort: number
}

export const exerciseApi = {
  list: (): Promise<any> => request.get('/exercises'),
  /** AI 拍照识别健身动作或器械 */
  recognize: (file: File): Promise<any> => {
    const form = new FormData()
    form.append('file', file)
    return request.post('/exercises/recognize', form, {
      headers: { 'Content-Type': 'multipart/form-data' },
      timeout: 120000,
    })
  },
  create: (data: Omit<Exercise, 'id'>) => request.post('/exercises', data),
  update: (id: number, data: Omit<Exercise, 'id'>) => request.put(`/exercises/${id}`, data),
  remove: (id: number) => request.delete(`/exercises/${id}`),
  uploadImage: (file: File) => {
    const form = new FormData()
    form.append('file', file)
    return request.post('/exercises/upload-image', form)
  },
}

export interface SupportedExercise {
  exerciseId: number | null
  code: string
  name: string
  recommendedView?: string
  enabled?: boolean
  muscleGroup?: string
}

export interface AnalysisRule {
  metric: string
  operator: '>' | '>=' | '<' | '<='
  threshold: number
  message: string
  deduct: number
}

export interface ExerciseAnalysisConfig {
  id: number
  exerciseId: number | null
  exerciseCode: string
  exerciseName: string
  algorithm: 'JOINT_ANGLE_CYCLE' | 'OPEN_CLOSE_CYCLE' | 'HOLD_DURATION' | 'ROTATION_CYCLE' | 'ALTERNATING_CYCLE' | 'STEP_CYCLE' | 'DISPLACEMENT_CYCLE'
  paramsJson: string
  rulesJson: string
  status: 'ENABLED' | 'DISABLED'
  source: 'SYSTEM' | 'DEEPSEEK' | 'MANUAL'
  ruleVersion: number
  recommendedView?: string
  updateTime?: string
}

export interface AnalysisConfigPayload {
  algorithm: 'JOINT_ANGLE_CYCLE' | 'OPEN_CLOSE_CYCLE' | 'HOLD_DURATION' | 'ROTATION_CYCLE' | 'ALTERNATING_CYCLE' | 'STEP_CYCLE' | 'DISPLACEMENT_CYCLE'
  params: Record<string, string | number>
  rules: AnalysisRule[]
  status: 'ENABLED' | 'DISABLED'
  recommendedView: string
}

export const exerciseAnalysisApi = {
  analyze: (file: File, exercise: string): Promise<any> => {
    const form = new FormData()
    form.append('file', file)
    form.append('exercise', exercise)
    return request.post('/exercise-analysis', form, { timeout: 180000 })
  },
  list: (): Promise<any> => request.get('/exercise-analysis'),
  supported: (): Promise<any> => request.get('/exercise-analysis/supported'),
}

export const adminExerciseAnalysisApi = {
  list: (): Promise<any> => request.get('/admin/exercise-analysis-configs'),
  create: (exerciseId: number, data: AnalysisConfigPayload): Promise<any> =>
    request.post(`/admin/exercise-analysis-configs/exercises/${exerciseId}`, data),
  generate: (exerciseId: number): Promise<any> =>
    request.post(`/admin/exercise-analysis-configs/exercises/${exerciseId}/generate`, null, { timeout: 120000 }),
  update: (id: number, data: AnalysisConfigPayload): Promise<any> =>
    request.put(`/admin/exercise-analysis-configs/${id}`, data),
}

export const knowledgeApi = {
  upload: (file: File) => {
    const form = new FormData()
    form.append('file', file)
    return request.post('/knowledge/upload', form, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
  },
  files: () => request.get('/knowledge/files'),
  preview: (id: number) => request.get(`/knowledge/files/${id}/preview`),
  /** 下载原始文件：axios 携带 token 拿 blob，浏览器触发保存 */
  download: async (id: number, fileName: string) => {
    const resp = await fetch(`/api/knowledge/files/${id}/download`, {
      headers: { Authorization: `Bearer ${localStorage.getItem('token')}` },
    })
    if (!resp.ok) throw new Error('下载失败')
    const blob = await resp.blob()
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = fileName
    a.click()
    URL.revokeObjectURL(url)
  },
  remove: (id: number) => request.delete(`/knowledge/files/${id}`),
}

export const chatApi = {
  /** 流式对话：fetch + ReadableStream 读取 SSE */
  stream: async (
    message: string,
    conversationId: string,
    onChunk: (text: string) => void,
  ): Promise<void> => {
    const resp = await fetch('/api/chat/stream', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${localStorage.getItem('token')}`,
      },
      body: JSON.stringify({ message, conversationId }),
    })
    if (!resp.ok || !resp.body) {
      throw new Error(`请求失败: ${resp.status}`)
    }
    const reader = resp.body.getReader()
    const decoder = new TextDecoder()
    let buffer = ''
    for (;;) {
      const { done, value } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })
      // SSE 格式：以空行分隔的事件块，data: 开头为内容行
      const events = buffer.split('\n\n')
      buffer = events.pop() ?? ''
      for (const event of events) {
        for (const line of event.split('\n')) {
          if (line.startsWith('data:')) {
            onChunk(line.slice(5).trim())
          }
        }
      }
    }
  },
}

/** 个人资料：头像上传（裁剪后的 JPEG Blob）与热量预算资料 */
export const userApi = {
  uploadAvatar: (blob: Blob) => {
    const form = new FormData()
    form.append('file', blob, 'avatar.jpg')
    return request.post('/user/avatar', form, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
  },
  profile: (): Promise<any> => request.get('/user/profile'),
  updateProfile: (data: UserProfile): Promise<any> => request.put('/user/profile', data),
}

export const foodApi = {
  list: (keyword?: string): Promise<any> =>
    request.get('/foods', { params: keyword ? { keyword } : {} }),
  recognize: (file: File): Promise<any> => {
    const form = new FormData()
    form.append('file', file)
    return request.post('/foods/recognize', form, {
      headers: { 'Content-Type': 'multipart/form-data' },
      timeout: 120000,
    })
  },
  createCustom: (data: {
    name: string
    icon?: string
    caloriesPer100g: number
    proteinPer100g: number
    carbsPer100g: number
    fatPer100g: number
  }): Promise<any> => request.post('/foods/custom', data),
  removeCustom: (id: number): Promise<any> => request.delete(`/foods/custom/${id}`),
}

export const dietApi = {
  add: (data: {
    recordDate?: string
    mealType: string
    foodId: number | null
    custom?: boolean
    customFood?: {
      name: string
      icon?: string
      caloriesPer100g: number
      proteinPer100g: number
      carbsPer100g: number
      fatPer100g: number
    } | null
    amountGrams: number
  }) => request.post('/diets', data),
  list: (date?: string): Promise<any> =>
    request.get('/diets', { params: date ? { date } : {} }),
  remove: (id: number) => request.delete(`/diets/${id}`),
}

export const nutritionApi = {
  daily: (date?: string): Promise<any> =>
    request.get('/nutrition/daily', { params: date ? { date } : {} }),
  goal: (): Promise<any> => request.get('/nutrition/goal'),
  saveGoal: (data: {
    goalType: string
    calorieTarget: number
    proteinTarget: number
    carbsTarget: number
    fatTarget: number
  }) => request.put('/nutrition/goal', data),
  budget: (goalType?: string): Promise<any> =>
    request.get('/nutrition/budget', { params: goalType ? { goalType } : {} }),
}

export const noticeApi = {
  inbox: (onlyUnread = false): Promise<any> =>
    request.get('/notices', { params: { onlyUnread } }),
  unreadCount: (): Promise<any> => request.get('/notices/unread-count'),
  markRead: (noticeId: number) => request.put(`/notices/${noticeId}/read`),
  markAllRead: () => request.put('/notices/read-all'),
}

export const calendarApi = {
  marks: (start: string, end: string): Promise<any> =>
    request.get('/calendar/marks', { params: { start, end } }),
}
