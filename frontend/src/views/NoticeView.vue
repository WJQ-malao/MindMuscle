<template>
  <div class="notice-page">
    <div class="back-row">
      <BackButton :to="isMobile ? '/m/profile' : '/metrics'" />
    </div>

    <div class="mm-page-header">
      <div class="page-title-row">
        <div>
          <h2>消息中心</h2>
          <div class="sub">查看系统公告、训练和饮食提醒</div>
        </div>
        <el-button :disabled="!unreadCount" @click="markAll">全部已读</el-button>
      </div>
    </div>

    <el-card shadow="hover">
      <div class="filter-row">
        <el-radio-group v-model="filter">
          <el-radio-button value="ALL">全部消息</el-radio-button>
          <el-radio-button value="UNREAD">未读 {{ unreadCount }}</el-radio-button>
        </el-radio-group>
        <el-button text type="primary" @click="load">刷新</el-button>
      </div>

      <div v-if="filteredNotices.length" v-loading="loading" class="notice-list">
        <div v-for="item in filteredNotices" :key="item.noticeId"
             class="notice-item" :class="{ unread: !item.isRead }" @click="openDetail(item)">
          <div class="notice-icon" :style="{ background: typeInfo(item.type).bg }">
            {{ typeInfo(item.type).icon }}
          </div>
          <div class="notice-main">
            <div class="notice-head">
              <span class="notice-title">
                <i v-if="!item.isRead" class="unread-dot" />
                {{ item.title }}
              </span>
              <span class="notice-time">{{ formatTime(item.createTime) }}</span>
            </div>
            <div class="notice-content">{{ item.content }}</div>
            <div class="notice-meta">
              <el-tag size="small" :type="typeInfo(item.type).tag">{{ typeInfo(item.type).label }}</el-tag>
              <span>来自 {{ item.senderName }}</span>
              <span v-if="!item.isRead" class="unread-label">未读</span>
            </div>
          </div>
        </div>
      </div>
      <el-empty v-else-if="!loading" :image-size="70"
                :description="filter === 'UNREAD' ? '没有未读消息' : '暂时没有消息'" />
    </el-card>

    <el-dialog v-model="detailVisible" :title="current?.title" width="92%" style="max-width: 580px">
      <template v-if="current">
        <div class="detail-meta">
          <el-tag size="small" :type="typeInfo(current.type).tag">{{ typeInfo(current.type).label }}</el-tag>
          <span>{{ current.senderName }} · {{ formatTime(current.createTime) }}</span>
        </div>
        <div class="detail-content">{{ current.content }}</div>
        <div v-if="current.link" class="detail-link">
          <el-button type="primary" size="small" @click="goLink(current.link)">前往相关页面</el-button>
        </div>
      </template>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import { noticeApi, type NoticeItem } from '../api'
import BackButton from './BackButton.vue'
import { isMobilePath } from '../utils/route'

const route = useRoute()
const router = useRouter()
const isMobile = computed(() => isMobilePath(route.path))
const loading = ref(false)
const notices = ref<NoticeItem[]>([])
const filter = ref<'ALL' | 'UNREAD'>('ALL')
const detailVisible = ref(false)
const current = ref<NoticeItem>()

const unreadCount = computed(() => notices.value.filter((n) => !n.isRead).length)
const filteredNotices = computed(() =>
  filter.value === 'UNREAD' ? notices.value.filter((n) => !n.isRead) : notices.value,
)

const typeMap: Record<string, { label: string; icon: string; bg: string; tag: 'success' | 'warning' | 'danger' | 'info' | 'primary' }> = {
  ANNOUNCEMENT: { label: '公告', icon: '📢', bg: '#eef4ff', tag: 'danger' },
  SYSTEM: { label: '系统消息', icon: '⚙️', bg: '#f1f3f7', tag: 'info' },
  TRAINING: { label: '训练提醒', icon: '🏋️', bg: '#e9faf0', tag: 'success' },
  DIET: { label: '饮食提醒', icon: '🍽️', bg: '#fff6e8', tag: 'warning' },
  REPORT: { label: '周报通知', icon: '📊', bg: '#f0ebff', tag: 'primary' },
}

function typeInfo(type: string) {
  return typeMap[type] ?? { label: type, icon: '🔔', bg: '#f1f3f7', tag: 'info' as const }
}

function formatTime(value: string): string {
  return value ? value.replace('T', ' ').slice(0, 16) : ''
}

async function load() {
  loading.value = true
  try {
    const res: any = await noticeApi.inbox()
    notices.value = res.data ?? []
  } finally {
    loading.value = false
  }
}

async function openDetail(item: NoticeItem) {
  current.value = item
  detailVisible.value = true
  if (!item.isRead) {
    await noticeApi.markRead(item.noticeId)
    item.isRead = true
    item.readTime = new Date().toISOString()
  }
}

async function markAll() {
  await noticeApi.markAllRead()
  notices.value.forEach((n) => { n.isRead = true })
  ElMessage.success('已全部标记为已读')
}

function goLink(link?: string | null) {
  if (!link) return
  detailVisible.value = false
  router.push(link)
}

onMounted(load)
</script>

<style scoped>
.notice-page { max-width: 980px; margin: 0 auto; }
.back-row { margin-bottom: 8px; }
.back-row :deep(.el-button) { padding-left: 0; }
.page-title-row { display: flex; justify-content: space-between; align-items: flex-end; gap: 16px; }
.filter-row { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
.notice-list { display: flex; flex-direction: column; }
.notice-item {
  display: flex; gap: 14px; padding: 16px 8px; border-bottom: 1px solid #f0f1f4;
  cursor: pointer; transition: background 0.2s;
}
.notice-item:hover { background: #f8faff; }
.notice-item.unread { background: #fbfdff; }
.notice-icon {
  width: 44px; height: 44px; border-radius: 12px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center; font-size: 21px;
}
.notice-main { flex: 1; min-width: 0; }
.notice-head { display: flex; justify-content: space-between; gap: 12px; align-items: center; }
.notice-title { font-weight: 600; color: #1f2329; display: flex; align-items: center; gap: 7px; }
.unread-dot { width: 7px; height: 7px; border-radius: 50%; background: #409eff; display: inline-block; }
.notice-time { color: #a0a4ad; font-size: 12px; white-space: nowrap; }
.notice-content {
  color: #7b8089; font-size: 13px; line-height: 1.6; margin-top: 6px;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
}
.notice-meta { display: flex; align-items: center; gap: 10px; color: #a0a4ad; font-size: 11px; margin-top: 8px; }
.unread-label { color: #409eff; }
.detail-meta { display: flex; align-items: center; gap: 10px; color: #8a8f99; font-size: 12px; }
.detail-content {
  white-space: pre-wrap; line-height: 1.9; color: #333; margin-top: 16px;
  padding: 16px; background: #f7f8fa; border-radius: 10px;
}
.detail-link { margin-top: 14px; text-align: right; }
@media (max-width: 600px) {
  .notice-page { max-width: none; }
  .notice-item { padding: 14px 4px; }
  .notice-head { align-items: flex-start; flex-direction: column; gap: 4px; }
  .notice-time { align-self: flex-end; }
}
</style>
