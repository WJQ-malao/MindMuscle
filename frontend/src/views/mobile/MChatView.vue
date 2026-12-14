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
        <div class="bubble" :class="{ thinking: m.thinking }">{{ m.content }}</div>
      </div>
    </div>
    <div class="input-bar">
      <el-input v-model="input" size="large" placeholder="问问 AI 教练…" @keyup.enter="send" />
      <el-button type="primary" size="large" :loading="streaming" @click="send">
        <el-icon v-if="!streaming"><Promotion /></el-icon>
        <span>发送</span>
      </el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { nextTick, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { chatApi } from '../../api'

interface Message { role: 'user' | 'assistant'; content: string; thinking?: boolean }

const messages = ref<Message[]>([
  { role: 'assistant', content: '我是你的 AI 教练，可以帮你制定计划、解答训练问题、记录打卡。' },
])
const input = ref('')
const streaming = ref(false)
const msgRef = ref<HTMLElement>()
const conversationId = 'mobile-' + Date.now()

async function scrollBottom() {
  await nextTick()
  msgRef.value!.scrollTop = msgRef.value!.scrollHeight
}

function useQuick(text: string) {
  input.value = text
}

async function send() {
  const text = input.value.trim()
  if (!text || streaming.value) return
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
  height: calc(100vh - 160px); height: calc(100dvh - 160px);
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
}
.input-bar :deep(.el-input__wrapper) { box-shadow: none; background: transparent; }
.input-bar :deep(.el-button) {
  border-radius: 11px; padding: 0 16px;
  background: linear-gradient(135deg, #409eff, #667eea); border: 0;
}
.input-bar :deep(.el-icon) { margin-right: 4px; }
</style>
