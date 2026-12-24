<template>
  <div class="chat-page">
    <div class="coach-hero">
      <div class="hero-welcome">Welcome to MindMuscle</div>
      <div class="hero-title">🤖 你的专属 AI 健身教练</div>
      <div class="hero-sub">懂训练，也懂你的饮食与每一次坚持</div>
      <div class="quick-list">
        <button type="button" @click="useQuick('帮我制定本周增肌训练计划')">制定训练计划</button>
        <button type="button" @click="useQuick('分析我今天的饮食摄入')">分析今日饮食</button>
        <button type="button" @click="useQuick('今天应该练什么？')">今日训练</button>
      </div>
    </div>
    <div class="messages" ref="msgRef">
      <div v-for="(m, i) in messages" :key="i" class="row" :class="m.role">
        <div class="bubble" :class="{ thinking: m.thinking, 'media-bubble': m.attachment }">
          <span v-if="m.content">{{ m.content }}</span>
          <div v-if="m.action" class="action-confirmation">
            <el-select v-model="m.action.exercise" :disabled="m.action.busy" filterable placeholder="搜索或选择动作" @change="onExerciseChange(m.action)">
              <el-option v-for="item in exerciseOptions" :key="item.code" :label="item.enabled === false ? `${item.name}（暂不可分析）` : item.name" :value="item.code" :disabled="item.enabled === false" />
            </el-select>
            <el-button type="primary" :loading="m.action.busy" :disabled="!m.action.exercise" @click="analyzeVideo(m)">确认并开始分析</el-button>
          </div>
          <div v-if="m.attachment" class="sent-attachment">
            <img v-if="m.attachment.kind === 'image'" :src="m.attachment.url" class="sent-image" alt="发送的动作图片" />
            <video v-else :src="m.attachment.url" :poster="m.attachment.poster" class="sent-video" controls preload="metadata" />
            <div class="sent-file">
              <span>{{ m.attachment.kind === 'image' ? '动作图片' : '训练视频' }}</span>
              <small v-if="m.attachment.duration">{{ m.attachment.duration.toFixed(1) }} 秒</small>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div v-if="pendingAttachment" class="attachment-preview">
      <div class="preview-media">
        <img v-if="pendingAttachment.kind === 'image'" :src="pendingAttachment.url" alt="待发送的动作图片" />
        <video v-else :src="pendingAttachment.url" :poster="pendingAttachment.poster" controls preload="metadata" />
      </div>
      <div class="preview-info">
        <b>{{ pendingAttachment.kind === 'image' ? '动作图片' : '训练视频' }}</b>
        <span>{{ pendingAttachment.name }}</span>
        <small v-if="pendingAttachment.duration">时长 {{ pendingAttachment.duration.toFixed(1) }} 秒</small>
      </div>
      <div class="preview-actions">
        <el-button text @click="clearPendingAttachment">取消</el-button>
        <el-button type="primary" round @click="sendAttachment">发送</el-button>
      </div>
    </div>

    <div ref="composerBar" class="input-bar">
      <el-input v-model="input" size="large" placeholder="问问 AI 教练…"
                @focus="onComposerFocus" @keyup.enter="send" />
      <el-button type="primary" size="large" :loading="streaming" @click="send">
        <el-icon v-if="!streaming"><Promotion /></el-icon>
        <span>发送</span>
      </el-button>
      <button type="button" class="attachment-toggle" :class="{ active: attachmentPanelVisible }"
              aria-label="打开附件操作面板" @click="attachmentPanelVisible = !attachmentPanelVisible">
        <el-icon><Plus /></el-icon>
      </button>
    </div>

    <Transition name="attachment-panel">
      <div v-if="attachmentPanelVisible" class="attachment-panel">
        <div class="attachment-options">
          <button type="button" @click="openAttachmentPicker('album')">
            <span class="option-icon"><el-icon><Picture /></el-icon></span>
            <span>相册</span>
          </button>
          <button type="button" @click="openAttachmentPicker('photo')">
            <span class="option-icon"><el-icon><Camera /></el-icon></span>
            <span>拍照</span>
          </button>
          <button type="button" @click="openAttachmentPicker('video')">
            <span class="option-icon"><el-icon><VideoCamera /></el-icon></span>
            <span>录制视频</span>
          </button>
        </div>
        <div class="attachment-hint">可让 AI 教练分析动作，视频时长不超过 10 秒</div>
      </div>
    </Transition>

    <el-dialog v-model="actionDialogVisible" title="确认分析动作" width="90%" style="max-width: 420px"
               :show-close="actionDialogMode !== 'loading'" :close-on-click-modal="false" :close-on-press-escape="false" @close="onActionDialogClose">
      <div v-if="actionDialogMode === 'loading'" class="action-loading">
        <el-icon class="is-loading"><Loading /></el-icon>
        <p>正在读取视频画面并识别动作，请稍候…</p>
      </div>
      <div v-else-if="actionDialogMode === 'confirm'" class="action-candidate">
        <img v-if="actionCoverUrl" :src="actionCoverUrl" class="action-cover" alt="视频识别封面" />
        <p>从视频画面看，可能是</p>
        <h3>{{ actionCandidateName }}</h3>
        <p>这是你要分析的动作吗？</p>
      </div>
      <div v-else-if="actionDialogMode === 'unsupported'" class="action-manual">
        <p>当前暂不支持「{{ actionCandidateName }}」的视频计数与规范评分。</p>
        <p class="action-default-note">当前支持：{{ supportedExerciseNames }}。你可以改选其中一种，或重新上传对应视频。</p>
      </div>
      <div v-else class="action-manual">
        <p>支持多种健身动作的视频分析。</p>
        <p class="action-default-note">如果未能识别动作，或识别结果不准确，请搜索并选择视频中的实际动作。</p>
        <el-select v-if="actionMessage?.action" v-model="actionMessage.action.exercise" style="width: 100%" filterable placeholder="请选择或搜索动作" @change="onExerciseChange(actionMessage.action)">
          <el-option v-for="item in exerciseOptions" :key="item.code" :label="item.enabled === false ? `${item.name}（暂不可分析）` : item.name" :value="item.code" :disabled="item.enabled === false" />
        </el-select>
        <p class="action-default-note">可搜索完整动作库；仅已启用视频分析的动作可以确认。</p>
        <div class="action-manual-actions">
          <el-button @click="cancelActionSelection">取消</el-button>
          <el-button type="primary" :disabled="!actionMessage?.action?.exercise" @click="confirmAction">开始分析</el-button>
        </div>
      </div>
      <template #footer>
        <template v-if="actionDialogMode === 'confirm'">
          <el-button @click="chooseActionManually">不确定，手动选择</el-button>
          <el-button type="primary" @click="confirmAction">是，开始分析</el-button>
        </template>
        <el-button v-else-if="actionDialogMode === 'unsupported'" type="primary" @click="chooseActionManually">手动选择动作</el-button>
      </template>
    </el-dialog>

    <input ref="albumInput" type="file" accept="image/*,video/*" class="attachment-input" @change="onAttachmentSelected" />
    <input ref="photoInput" type="file" accept="image/*" capture="environment" class="attachment-input" @change="onAttachmentSelected" />
    <input ref="videoInput" type="file" accept="video/*" capture="environment" class="attachment-input" @change="onAttachmentSelected" />
  </div>
</template>

<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Camera, Loading, Picture, Plus, Promotion, VideoCamera } from '@element-plus/icons-vue'
import { chatApi, exerciseAnalysisApi, exerciseApi } from '../../api'
import { useSupportedExercises } from '../../utils/useSupportedExercises'

interface ChatAttachment {
  kind: 'image' | 'video'
  url: string
  name: string
  file: File
  poster?: string
  coverFile?: File
  duration?: number
}
interface ActionConfirmation {
  exercise: string
  exerciseName: string
  attachment: ChatAttachment
  busy: boolean
}
interface Message {
  role: 'user' | 'assistant'
  content: string
  thinking?: boolean
  attachment?: ChatAttachment
  action?: ActionConfirmation
}

const messages = ref<Message[]>([
  { role: 'assistant', content: '我是你的 AI 教练，可以帮你制定计划、解答训练问题、记录打卡。' },
])
const input = ref('')
const streaming = ref(false)
const msgRef = ref<HTMLElement>()
const composerBar = ref<HTMLElement>()
let composerFocusTimer: number | undefined
const conversationId = 'mobile-' + Date.now()
const attachmentPanelVisible = ref(false)
const pendingAttachment = ref<ChatAttachment>()
const actionDialogVisible = ref(false)
const actionDialogMode = ref<'loading' | 'confirm' | 'manual' | 'unsupported'>('loading')
const actionCandidateName = ref('')
const actionCoverUrl = ref('')
const actionMessage = ref<Message>()
const albumInput = ref<HTMLInputElement>()
const photoInput = ref<HTMLInputElement>()
const videoInput = ref<HTMLInputElement>()
const attachmentUrls: string[] = []

async function scrollBottom() {
  await nextTick()
  msgRef.value!.scrollTop = msgRef.value!.scrollHeight
}

function useQuick(text: string) {
  input.value = text
}

function openAttachmentPicker(kind: 'album' | 'photo' | 'video') {
  attachmentPanelVisible.value = false
  if (kind === 'album') albumInput.value?.click()
  if (kind === 'photo') photoInput.value?.click()
  if (kind === 'video') videoInput.value?.click()
}

function readVideoDuration(url: string): Promise<number> {
  return withTimeout(new Promise<number>((resolve, reject) => {
    const video = document.createElement('video')
    video.preload = 'metadata'
    video.onloadedmetadata = () => {
      const duration = video.duration
      video.removeAttribute('src')
      video.load()
      if (Number.isFinite(duration)) resolve(duration)
      else reject(new Error('无法读取视频时长'))
    }
    video.onerror = () => reject(new Error('无法读取该视频，请更换格式'))
    video.src = url
  }), 10000, '视频时长读取超时')
}

async function onAttachmentSelected(event: Event) {
  const inputElement = event.target as HTMLInputElement
  const file = inputElement.files?.[0]
  inputElement.value = ''
  if (!file) return
  const extension = file.name.split('.').pop()?.toLowerCase() ?? ''
  const isImage = file.type.startsWith('image/') || ['jpg', 'jpeg', 'png', 'webp'].includes(extension)
  const isVideo = file.type.startsWith('video/') || ['mp4', 'mov', 'm4v', 'webm'].includes(extension)
  if (!isImage && !isVideo) {
    ElMessage.warning('请选择图片或视频文件')
    return
  }
  const maxSize = isVideo ? 50 : 20
  if (file.size > maxSize * 1024 * 1024) {
    ElMessage.warning(`${isVideo ? '视频' : '图片'}不能超过 ${maxSize}MB`)
    return
  }
  if (pendingAttachment.value) clearPendingAttachment()
  const url = URL.createObjectURL(file)
  try {
    const duration = isVideo ? await readVideoDuration(url) : undefined
    if (duration !== undefined && duration > 10) {
      URL.revokeObjectURL(url)
      ElMessage.warning('视频不能超过 10 秒，请重新录制或选择其他视频')
      return
    }
    attachmentUrls.push(url)
    pendingAttachment.value = {
      kind: isVideo ? 'video' : 'image', url, name: file.name, file, duration,
    }
    if (isVideo) void ensureVideoPoster(pendingAttachment.value).catch(() => {})
  } catch (error: any) {
    URL.revokeObjectURL(url)
    ElMessage.warning(error?.message || '文件读取失败')
  }
}

function clearPendingAttachment() {
  const attachment = pendingAttachment.value
  if (!attachment) return
  URL.revokeObjectURL(attachment.url)
  const index = attachmentUrls.indexOf(attachment.url)
  if (index >= 0) attachmentUrls.splice(index, 1)
  pendingAttachment.value = undefined
}

const {
  exerciseOptions, supportedExerciseNames, exerciseName,
  recognizedExerciseCode, loadSupportedExercises,
} = useSupportedExercises()

function onExerciseChange(action: ActionConfirmation) {
  action.exerciseName = exerciseName(action.exercise)
}

function chooseActionManually() {
  if (actionMessage.value?.action) {
    actionMessage.value.action.exercise = ''
    actionMessage.value.action.exerciseName = ''
  }
  actionDialogMode.value = 'manual'
}

function cancelActionSelection() {
  actionDialogVisible.value = false
  if (actionMessage.value) {
    actionMessage.value.action = undefined
    actionMessage.value.thinking = false
    actionMessage.value.content = '已取消本次视频分析。'
  }
  actionMessage.value = undefined
}

function onActionDialogClose() {
  if (actionDialogMode.value !== 'loading') cancelActionSelection()
}

function imageResultText(result: any): string {
  if (!result?.name) return '没有识别出明确的健身动作或器械，请换一张清晰图片重试。'
  const lines = [`识别结果：${result.matchedExercise?.name || result.name}`]
  if (result.muscleGroup || result.matchedExercise?.muscleGroup) lines.push(`目标肌群：${result.matchedExercise?.muscleGroup || result.muscleGroup}`)
  if (result.equipment || result.matchedExercise?.equipment) lines.push(`所需器械：${result.matchedExercise?.equipment || result.equipment}`)
  lines.push(`置信度：${Math.round((result.confidence || 0) * 100)}%`)
  if (result.note) lines.push(`说明：${result.note}`)
  if (result.alternatives?.length) lines.push(`相近动作：${result.alternatives.join('、')}`)
  return lines.join('\n')
}

async function compressChatImage(file: File): Promise<File> {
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

async function analyzeImage(reply: Message, attachment: ChatAttachment) {
  reply.content = '正在识别图片中的动作或器械…'
  reply.thinking = true
  await scrollBottom()
  try {
    const res: any = await exerciseApi.recognize(await compressChatImage(attachment.file))
    reply.content = imageResultText(res.data)
  } catch (error: any) {
    reply.content = '图片识别失败，请换一张清晰图片重试。'
  } finally {
    reply.thinking = false
    await scrollBottom()
  }
}

function withTimeout<T>(promise: Promise<T>, milliseconds: number, message: string): Promise<T> {
  return new Promise((resolve, reject) => {
    const timer = window.setTimeout(() => reject(new Error(message)), milliseconds)
    promise.then(
      (value) => { window.clearTimeout(timer); resolve(value) },
      (error) => { window.clearTimeout(timer); reject(error) },
    )
  })
}

async function captureVideoCover(attachment: ChatAttachment): Promise<File> {
  const video = document.createElement('video')
  video.muted = true
  video.playsInline = true
  video.preload = 'auto'
  await withTimeout(new Promise<void>((resolve, reject) => {
    video.onloadeddata = () => resolve()
    video.onerror = () => reject(new Error('无法读取视频画面'))
    video.src = attachment.url
    video.load()
  }), 10000, '视频封面读取超时')
  if (!video.videoWidth || !video.videoHeight) throw new Error('视频中没有可用画面')
  const scale = Math.min(1, 1280 / Math.max(video.videoWidth, video.videoHeight))
  const canvas = document.createElement('canvas')
  canvas.width = Math.round(video.videoWidth * scale)
  canvas.height = Math.round(video.videoHeight * scale)
  const context = canvas.getContext('2d')
  if (!context) throw new Error('当前浏览器不支持视频画面提取')
  context.drawImage(video, 0, 0, canvas.width, canvas.height)
  const blob = await withTimeout(new Promise<Blob | null>((resolve) => {
    canvas.toBlob(resolve, 'image/jpeg', 0.85)
  }), 5000, '视频封面生成超时')
  if (!blob) throw new Error('视频封面提取失败')
  video.removeAttribute('src')
  video.load()
  return new File([blob], 'exercise-cover.jpg', { type: 'image/jpeg' })
}

async function ensureVideoPoster(attachment: ChatAttachment): Promise<File> {
  if (attachment.coverFile) return attachment.coverFile
  const cover = await captureVideoCover(attachment)
  const url = URL.createObjectURL(cover)
  attachmentUrls.push(url)
  attachment.poster = url
  attachment.coverFile = cover
  return cover
}

async function prepareVideoAnalysis(reply: Message, attachment: ChatAttachment) {
  actionMessage.value = reply
  actionDialogMode.value = 'loading'
  actionDialogVisible.value = true
  reply.content = '正在读取视频画面并识别动作…'
  reply.thinking = true
  await scrollBottom()
  try {
    const cover = await ensureVideoPoster(attachment)
    actionCoverUrl.value = attachment.poster ?? ''
    const res: any = await withTimeout(exerciseApi.recognize(cover), 45000, '动作初步识别超时')
    const code = recognizedExerciseCode(res.data)
    const recognizedName = res.data?.matchedExercise?.name || res.data?.name
    if (!code) {
      actionCandidateName.value = recognizedName || '其他动作'
      reply.content = recognizedName
        ? `当前暂不支持「${recognizedName}」的视频计数与规范评分，可以选择其他已启用动作。`
        : '暂时无法自动判断动作，请手动选择本次要分析的动作。'
      reply.action = { exercise: '', exerciseName: '', attachment, busy: false }
      actionDialogMode.value = 'unsupported'
      return
    }
    actionCandidateName.value = recognizedName || exerciseName(code)
    reply.action = { exercise: code, exerciseName: exerciseName(code), attachment, busy: false }
    reply.content = recognizedName
      ? `从视频画面看，可能是「${recognizedName}」，请确认是否按该动作分析。`
      : '暂时无法自动判断动作，请手动选择本次要分析的动作。'
    actionDialogMode.value = recognizedName ? 'confirm' : 'manual'
  } catch {
    reply.action = { exercise: '', exerciseName: '', attachment, busy: false }
    reply.content = '动作自动识别暂时不可用，请从动作库中手动选择实际动作。'
    actionDialogMode.value = 'manual'
  } finally {
    reply.thinking = false
    await scrollBottom()
  }
}

function analysisResultText(result: any): string {
  const errors = (result.errors ?? []).map((item: any) => `${item.type}${item.count ? `（${item.count} 次）` : ''}`)
  const lines = [`分析动作：${result.exerciseName}`]
  if (result.metrics?.totalHoldSeconds !== null && result.metrics?.totalHoldSeconds !== undefined) {
    lines.push(`有效保持：${result.validReps} 段，累计 ${result.metrics.totalHoldSeconds} 秒`)
  } else {
    lines.push(`完成次数：${result.totalReps} 次，有效 ${result.validReps} 次`)
  }
  lines.push(`规范评分：${result.score} 分`)
  if (errors.length) lines.push(`需要注意：${errors.join('、')}`)
  else lines.push('本次未发现已配置规则中的明显问题。')
  if (result.advice) lines.push(`AI 教练建议：\n${result.advice}`)
  lines.push('本回答由 AI 生成，仅供参考，请结合自身情况谨慎训练。')
  return lines.join('\n')
}

async function confirmAction() {
  if (!actionMessage.value) return
  if (!actionMessage.value.action?.exercise) {
    ElMessage.warning('请先选择视频中的实际动作')
    return
  }
  actionDialogMode.value = 'loading'
  actionDialogVisible.value = false
  await analyzeVideo(actionMessage.value)
}

async function analyzeVideo(message: Message) {
  const action = message.action
  if (!action || action.busy) return
  action.busy = true
  message.content = `正在按「${action.exerciseName}」分析视频，计算动作次数和规范评分…`
  message.thinking = true
  await scrollBottom()
  try {
    const res: any = await exerciseAnalysisApi.analyze(action.attachment.file, action.exercise)
    message.content = analysisResultText(res.data)
    message.action = undefined
  } catch (error: any) {
    const reason = error?.response?.data?.msg || error?.message || '视频分析失败，请稍后重试'
    message.content = `${reason}\n建议使用 3～10 秒的视频，保持单人全身入镜、光线充足，并按动作要求选择正面或侧面拍摄。`
  } finally {
    message.thinking = false
    if (message.action) message.action.busy = false
    await scrollBottom()
  }
}

async function sendAttachment() {
  const attachment = pendingAttachment.value
  if (!attachment) return
  const note = input.value.trim()
  input.value = ''
  pendingAttachment.value = undefined
  attachmentPanelVisible.value = false
  messages.value.push({ role: 'user', content: note, attachment })
  const reply: Message = { role: 'assistant', content: '', thinking: true }
  messages.value.push(reply)
  if (attachment.kind === 'image') await analyzeImage(reply, attachment)
  else await prepareVideoAnalysis(reply, attachment)
}

function scrollComposerIntoView() {
  composerBar.value?.scrollIntoView({ block: 'end', behavior: 'auto' })
}

async function onComposerFocus() {
  attachmentPanelVisible.value = false
  await nextTick()
  scrollComposerIntoView()
  if (composerFocusTimer !== undefined) window.clearTimeout(composerFocusTimer)
  composerFocusTimer = window.setTimeout(scrollComposerIntoView, 350)
}

function onViewportResize() {
  const inputElement = composerBar.value?.querySelector('input')
  if (document.activeElement === inputElement) scrollComposerIntoView()
}

onMounted(() => {
  window.visualViewport?.addEventListener('resize', onViewportResize)
  void loadSupportedExercises().catch(() => {})
})

onBeforeUnmount(() => {
  window.visualViewport?.removeEventListener('resize', onViewportResize)
  if (composerFocusTimer !== undefined) window.clearTimeout(composerFocusTimer)
  attachmentUrls.forEach((url) => URL.revokeObjectURL(url))
})

async function send() {
  const text = input.value.trim()
  if (!text || streaming.value) return
  attachmentPanelVisible.value = false
  input.value = ''
  messages.value.push({ role: 'user', content: text })
  const reply: Message = { role: 'assistant', content: '', thinking: true }
  messages.value.push(reply)
  streaming.value = true
  await scrollBottom()
  try {
    await chatApi.stream(text, conversationId, (chunk) => {
      reply.thinking = false
      reply.content += chunk
      scrollBottom()
    })
  } catch (e: any) {
    reply.thinking = false
    reply.content = '请求失败：' + (e.message || e)
    ElMessage.error('对话请求失败')
  } finally {
    streaming.value = false
  }
}
</script>

<style scoped>
.chat-page {
  display: flex; flex-direction: column;
  height: calc(100vh - 76px); height: calc(100dvh - 76px);
  min-height: 460px;
}
.coach-hero {
  flex-shrink: 0; margin-bottom: 14px; padding: 16px;
  border-radius: 16px; color: #fff;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  box-shadow: 0 10px 24px rgba(102, 126, 234, 0.2);
}
.hero-welcome { font-size: 11px; opacity: 0.75; letter-spacing: 0.7px; }
.hero-title { margin-top: 5px; font-size: 19px; font-weight: 700; }
.hero-sub { margin-top: 5px; font-size: 12px; opacity: 0.85; }
.quick-list { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 12px; }
.quick-list button {
  border: 1px solid rgba(255,255,255,0.35); border-radius: 999px;
  background: rgba(255,255,255,0.14); color: #fff; padding: 5px 9px; font-size: 11px;
  cursor: pointer;
}
.messages { flex: 1; min-height: 0; overflow-y: auto; padding: 4px; }
.row { display: flex; margin-bottom: 12px; }
.row.user { justify-content: flex-end; }
.bubble { max-width: 80%; padding: 10px 13px; border-radius: 12px; line-height: 1.7;
  white-space: pre-wrap; word-break: break-word; font-size: 15px; }
.row.user .bubble { background: #409eff; color: #fff; }
.row.assistant .bubble { background: #fff; border: 1px solid #eee; }
.thinking { color: #999; }
.thinking::after { content: '▍'; animation: blink 1s infinite; }
@keyframes blink { 50% { opacity: 0; } }
.input-bar {
  display: flex; gap: 8px; padding: 6px; margin-top: 10px; flex-shrink: 0;
  background: #fff; border: 1px solid #e8ebf3; border-radius: 15px;
  box-shadow: 0 8px 24px rgba(31, 35, 41, 0.08); align-items: center;
  scroll-margin-bottom: 54px;
}
.input-bar :deep(.el-input__wrapper) { box-shadow: none; background: transparent; }
.input-bar :deep(.el-button) {
  border-radius: 11px; padding: 0 16px;
  background: linear-gradient(135deg, #409eff, #667eea); border: 0;
}
.input-bar :deep(.el-icon) { margin-right: 4px; }
.input-bar :deep(.el-input) { min-width: 0; }
.input-bar :deep(.el-button) { flex-shrink: 0; }
.attachment-toggle {
  width: 38px; height: 38px; flex: 0 0 38px; display: grid; place-items: center;
  padding: 0; border: 1.5px solid #8b93a3; border-radius: 50%; background: #fff;
  color: #606b7c; cursor: pointer; transition: transform .18s,color .18s,border-color .18s;
}
.attachment-toggle .el-icon { margin: 0; font-size: 23px; }
.attachment-toggle.active { transform: rotate(45deg); color: #667eea; border-color: #667eea; }
.attachment-panel {
  flex-shrink: 0; margin-top: 8px; padding: 18px 12px 12px; border: 1px solid #ececf2;
  border-radius: 18px; background: #f8f8fa; box-shadow: 0 -4px 20px rgba(31,35,41,.04);
}
.attachment-options { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
.attachment-options button {
  display: flex; flex-direction: column; align-items: center; gap: 8px; padding: 0;
  border: 0; background: transparent; color: #4b5563; font-size: 12px; cursor: pointer;
}
.option-icon {
  width: 62px; height: 62px; display: grid; place-items: center; border-radius: 15px;
  background: #fff; color: #303645; box-shadow: 0 2px 5px rgba(31,35,41,.04);
  transition: transform .15s,background .15s;
}
.option-icon .el-icon { font-size: 30px; }
.attachment-options button:active .option-icon { transform: scale(.94); background: #ececf1; }
.attachment-hint { margin-top: 14px; color: #a0a5b0; font-size: 11px; text-align: center; }
.attachment-panel-enter-active,.attachment-panel-leave-active { transition: opacity .18s,transform .18s; }
.attachment-panel-enter-from,.attachment-panel-leave-to { opacity: 0; transform: translateY(16px); }
.attachment-input { display: none; }
.attachment-preview {
  display: flex; align-items: center; gap: 11px; flex-wrap: wrap; flex-shrink: 0;
  margin-top: 10px; padding: 10px; border: 1px solid #e7eaf3; border-radius: 14px;
  background: #fff; box-shadow: 0 6px 18px rgba(31,35,41,.06);
}
.preview-media { width: 72px; height: 72px; flex: 0 0 72px; overflow: hidden; border-radius: 10px; background: #111827; }
.preview-media img,.preview-media video { width: 100%; height: 100%; object-fit: cover; }
.preview-info { flex: 1; min-width: 120px; display: flex; flex-direction: column; gap: 3px; }
.preview-info b { color: #303645; font-size: 14px; }
.preview-info span { overflow: hidden; color: #7b8495; font-size: 12px; text-overflow: ellipsis; white-space: nowrap; }
.preview-info small { color: #409eff; font-size: 11px; }
.preview-actions { width: 100%; display: flex; justify-content: flex-end; }
.action-loading { padding: 18px 0; color: #7b8495; text-align: center; }
.action-loading .el-icon { font-size: 28px; color: #667eea; }
.action-loading p { margin-top: 12px; font-size: 13px; line-height: 1.7; }
.action-cover { display: block; width: 100%; max-height: 180px; margin-bottom: 12px; border-radius: 12px; object-fit: contain; background: #111827; }
.action-default-note { margin-top: 8px; color: #b77a20; font-size: 12px; line-height: 1.6; }
.action-candidate { text-align: center; color: #7b8495; }
.action-candidate h3 { margin: 10px 0; color: #303645; font-size: 24px; }
.action-candidate p { margin: 6px 0; font-size: 13px; }
.action-manual p { margin-bottom: 12px; color: #606266; font-size: 13px; }
.action-manual-actions { display: flex; justify-content: flex-end; gap: 10px; margin-top: 18px; }
.action-manual-actions :deep(.el-button) { margin: 0; }
.action-confirmation { display: flex; flex-direction: column; gap: 10px; margin-top: 12px; padding-top: 10px; border-top: 1px solid #edf0f5; }
.action-confirmation :deep(.el-select) { width: 100%; }
.action-confirmation :deep(.el-button) { width: 100%; margin: 0; }
.media-bubble { padding: 6px; max-width: 82%; }
.sent-attachment { overflow: hidden; border-radius: 9px; }
.sent-image,.sent-video { display: block; width: 210px; max-width: 100%; max-height: 260px; object-fit: cover; border-radius: 8px; background: rgba(0,0,0,.12); }
.sent-file { display: flex; justify-content: space-between; gap: 12px; padding: 7px 5px 2px; font-size: 12px; }
.sent-file small { opacity: .8; }
</style>
