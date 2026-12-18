<template>
  <div :class="{ 'profile-desktop': !isMobile }">
    <el-card v-if="isMobile" shadow="never" class="user-card">
      <div class="user-info">
        <div class="avatar" role="button" title="点击更换头像" @click="avatarUpload?.open()">
          <img v-if="avatarUrl" :src="avatarUrl" alt="用户头像" />
          <template v-else>{{ nickname.slice(0, 1) }}</template>
        </div>
        <div>
          <div class="name">{{ nickname }}</div>
          <div class="sub">账号 {{ username }}</div>
        </div>
      </div>
    </el-card>
    <div v-if="isMobile" class="avatar-tip">点击头像可更换</div>
    <AvatarUpload v-if="isMobile" ref="avatarUpload" @updated="avatarUrl = $event" />

    <el-card shadow="never" class="notice-card" @click="router.push(isMobile ? '/m/notices' : '/notices')">
      <div class="notice-row">
        <span class="notice-icon">📩</span>
        <div class="notice-info">
          <div class="notice-title">消息中心</div>
          <div class="notice-sub">查看系统公告、训练与饮食提醒</div>
        </div>
        <el-tag v-if="unreadCount" type="danger" round size="small">
          {{ unreadCount > 99 ? '99+' : unreadCount }}
        </el-tag>
        <span class="notice-arrow">›</span>
      </div>
    </el-card>

    <el-card shadow="never" class="m-card">
      <template #header>
        <div class="card-header">
          <span>📈 最近记录</span>
          <div class="record-actions">
            <el-button type="primary" size="small" round @click="openRecord">记录今日状态</el-button>
          </div>
        </div>
      </template>
      <div v-if="rows.length" class="record-list">
        <div v-for="r in recentRows" :key="r.id" class="record">
          <span>{{ r.recordDate }}</span>
          <span>{{ r.weightKg }} kg<span v-if="r.bodyFat"> · {{ r.bodyFat }}%</span></span>
        </div>
      </div>
      <el-empty v-else :image-size="50" description="暂无记录，点右上角记录第一条吧" />
      <div class="view-all-row">
        <el-button text type="primary" @click="router.push(isMobile ? '/m/metrics' : '/body-metrics')">查看全部记录 →</el-button>
      </div>
    </el-card>

    <el-dialog v-model="dialogVisible" title="记录今日状态" width="88%" style="max-width: 400px">
      <div class="record-form">
        <div class="field">
          <span>体重 (kg)</span>
          <el-input-number v-model="form.weightKg" :min="20" :max="300" :precision="1" size="large" />
        </div>
        <div class="field">
          <span>体脂率 (%)</span>
          <el-input-number v-model="form.bodyFat" :min="1" :max="60" :precision="1" size="large" placeholder="选填" />
        </div>
        <div class="field">
          <span>日期</span>
          <el-date-picker v-model="form.recordDate" type="date" value-format="YYYY-MM-DD"
                          size="large" style="width: 180px" />
        </div>
      </div>
      <template #footer>
        <el-button size="large" type="primary" style="width: 100%" :loading="saving" @click="save">
          保存
        </el-button>
      </template>
    </el-dialog>

    <PlanArchivePanel style="margin-top: 12px" />

    <el-button v-if="isMobile" size="large" round style="width: 100%; margin-top: 16px" @click="logout">
      退出登录
    </el-button>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import { metricApi, noticeApi, type BodyMetric } from '../../api'
import PlanArchivePanel from '../PlanArchivePanel.vue'
import AvatarUpload from '../AvatarUpload.vue'
import { isMobilePath } from '../../utils/route'

const route = useRoute()
const router = useRouter()
const isMobile = computed(() => isMobilePath(route.path))
const nickname = ref(localStorage.getItem('nickname') || '用户')
// 老会话可能没存 username，退回用昵称展示
const username = ref(localStorage.getItem('username') || nickname.value)
const avatarUrl = ref(localStorage.getItem('avatar') || '')
const avatarUpload = ref<InstanceType<typeof AvatarUpload>>()
const rows = ref<BodyMetric[]>([])
const unreadCount = ref(0)
const recentRows = computed(() => [...rows.value]
  .sort((a, b) => b.recordDate.localeCompare(a.recordDate) || b.id - a.id)
  .slice(0, 2))
const dialogVisible = ref(false)
const saving = ref(false)
const form = reactive<{ weightKg: number; bodyFat?: number; recordDate?: string }>({
  weightKg: 65,
  recordDate: new Date().toISOString().slice(0, 10),
})

async function load() {
  const res: any = await metricApi.list(30)
  rows.value = res.data
}

async function loadUnread() {
  try {
    const res: any = await noticeApi.unreadCount()
    unreadCount.value = Number(res.data) || 0
  } catch {
    // 消息数量失败不影响个人页
  }
}

function openRecord() {
  dialogVisible.value = true
}

async function save() {
  saving.value = true
  try {
    await metricApi.add(form)
    ElMessage.success('已保存')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

function logout() {
  localStorage.clear()
  router.push('/login')
}

onMounted(() => {
  load()
  loadUnread()
})
</script>

<style scoped>
.profile-desktop { width: 100%; max-width: 1100px; margin: 0 auto; }
.user-card { border-radius: 12px; margin-bottom: 12px; }
.notice-card { border-radius: 12px; margin-bottom: 12px; cursor: pointer; }
.notice-row { display: flex; align-items: center; gap: 12px; }
.notice-icon { font-size: 24px; }
.notice-info { flex: 1; min-width: 0; }
.notice-title { font-weight: 600; }
.notice-sub { color: #999; font-size: 12px; margin-top: 3px; }
.notice-arrow { color: #c0c4cc; font-size: 23px; }
.user-info { display: flex; align-items: center; gap: 14px; }
.avatar {
  width: 52px; height: 52px; border-radius: 50%; background: #409eff; color: #fff;
  display: flex; align-items: center; justify-content: center; font-size: 22px; font-weight: 600;
  cursor: pointer; overflow: hidden; flex-shrink: 0;
}
.avatar img { width: 100%; height: 100%; object-fit: cover; }
.avatar-tip { margin: -6px 0 12px; color: #9aa0aa; font-size: 12px; }
.name { font-size: 18px; font-weight: 700; }
.sub { color: #999; font-size: 13px; margin-top: 3px; }
.m-card { border-radius: 12px; }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.record-actions { display: flex; align-items: center; gap: 4px; }
.view-all-row { text-align: center; border-top: 1px solid #f0f2f6; margin-top: 8px; padding-top: 4px; }
.record-list { display: flex; flex-direction: column; gap: 8px; }
.record { display: flex; justify-content: space-between; padding: 10px 12px;
  background: #f7f8fa; border-radius: 8px; color: #555; }
.record-form { display: flex; flex-direction: column; gap: 14px; }
.field { display: flex; justify-content: space-between; align-items: center; }
.field > span { color: #666; }
</style>
