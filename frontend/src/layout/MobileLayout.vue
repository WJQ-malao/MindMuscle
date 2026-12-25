<template>
  <div class="mobile-layout">
    <div class="page-content">
      <router-view />
    </div>
    <footer class="icp-footer">
      <a href="https://beian.miit.gov.cn/" target="_blank" rel="noopener">粤ICP备2026213331号-1</a>
      <a href="https://beian.mps.gov.cn/#/query/webSearch?code=44152102000215" rel="noreferrer" target="_blank">粤公网安备44152102000215号</a>
    </footer>
    <nav class="tab-bar">
      <router-link v-for="t in tabs" :key="t.path" :to="t.path" class="tab"
                   :class="{ active: t.match ? $route.path.startsWith(t.path) : $route.path === t.path }">
        <span class="icon">
          {{ t.icon }}
          <span v-if="t.path === '/m/profile' && unreadCount" class="tab-badge">
            {{ unreadCount > 99 ? '99+' : unreadCount }}
          </span>
        </span>
        <span class="label">{{ t.label }}</span>
      </router-link>
    </nav>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElNotification } from 'element-plus'
import { noticeApi } from '../api'

const role = localStorage.getItem('role') || 'USER'
const router = useRouter()
const unreadCount = ref(0)
const lastUnread = ref<number | null>(null)
let unreadTimer: number | undefined

async function loadUnread() {
  try {
    const res: any = await noticeApi.unreadCount()
    const next = Number(res.data) || 0
    if (lastUnread.value !== null && next > lastUnread.value) {
      const inbox: any = await noticeApi.inbox(true)
      const latest = inbox.data?.[0]
      ElNotification({
        title: latest?.title || '新的站内消息',
        message: latest?.content?.slice(0, 90) || '你有一条新的站内消息',
        type: 'warning',
        duration: 6000,
        onClick: () => router.push('/m/notices'),
      })
    }
    lastUnread.value = next
    unreadCount.value = next
  } catch {
    // 消息数量失败不阻塞页面
  }
}

onMounted(() => {
  loadUnread()
  unreadTimer = window.setInterval(loadUnread, 3000)
})
onBeforeUnmount(() => {
  if (unreadTimer) window.clearInterval(unreadTimer)
})

interface TabItem { path: string; icon: string; label: string; match?: boolean }

const userTabs: TabItem[] = [
  { path: '/m/home', icon: '📊', label: '数据看板' },
  { path: '/m/chat', icon: '🤖', label: 'AI教练' },
  { path: '/m/nutrition', icon: '🍽️', label: '饮食', match: true },
  { path: '/m/train', icon: '🏋️', label: '训练计划' },
  { path: '/m/profile', icon: '👤', label: '我的' },
]

const adminTabs: TabItem[] = [
  { path: '/m/admin', icon: '🛠️', label: '管理', match: true },
  { path: '/m/profile', icon: '👤', label: '我的' },
]

const tabs = computed(() => (role === 'ADMIN' ? adminTabs : userTabs))
</script>

<style scoped>
.mobile-layout {
  max-width: 520px;
  margin: 0 auto;
  min-height: 100vh;
  background: #f5f6fa;
  display: flex;
  flex-direction: column;
  animation: mmPageIn 0.5s ease both;
}
@keyframes mmPageIn {
  from { opacity: 0; transform: translateY(14px); }
  to { opacity: 1; transform: translateY(0); }
}
.page-content {
  flex: 1;
  padding: 12px 12px 16px;
  overflow-y: auto;
}
.icp-footer {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
  padding: 4px 12px 8px;
  font-size: 11px;
  color: #909399;
  background: #f5f6fa;
}
.icp-footer a { color: inherit; text-decoration: none; }
/* 底部导航：sticky 而非 fixed。微信/Android WebView 对 fixed+transform 有合成层bug，
   滚动后底栏会悬空；sticky 在文档流内贴底，配合 mobile-layout 的 min-height:100vh 表现稳定 */
.tab-bar {
  position: sticky;
  bottom: 0;
  z-index: 100;
  width: 100%;
  max-width: 520px;
  margin: 0 auto;
  display: flex;
  background: #fff;
  border-top: 1px solid #eee;
  padding-bottom: env(safe-area-inset-bottom);
}
.tab {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 6px 0 4px;
  text-decoration: none;
  color: #999;
  font-size: 12px;
}
.tab .icon { font-size: 22px; position: relative; }
.tab-badge {
  position: absolute; top: -6px; right: -14px; min-width: 16px; height: 16px;
  padding: 0 4px; border-radius: 8px; background: #f56c6c; color: #fff;
  font-size: 10px; line-height: 16px; text-align: center;
}
.tab.active { color: #409eff; }
</style>
