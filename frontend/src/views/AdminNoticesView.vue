<template>
  <div>
    <el-card shadow="hover">
      <template #header>
        <div class="header">
          <div>
            <span class="title">📨 消息管理</span>
            <span class="sub">发送站内消息并查看发送日志</span>
          </div>
          <div class="actions">
            <el-button size="small" @click="loadLogs">刷新</el-button>
            <el-button type="primary" size="small" @click="openSend">发送消息</el-button>
          </div>
        </div>
      </template>

      <el-table :data="logs" v-loading="loading" stripe>
        <el-table-column prop="title" label="标题" min-width="170">
          <template #default="{ row }">
            <el-button text type="primary" class="link-title" @click="openDetail(row)">
              {{ row.title }}
            </el-button>
          </template>
        </el-table-column>
        <el-table-column v-if="!isMobile" label="类型" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="typeTag(row.type)">{{ typeLabel(row.type) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="!isMobile" label="范围" width="90">
          <template #default="{ row }">{{ row.sendScope === 'ALL' ? '全部用户' : '指定用户' }}</template>
        </el-table-column>
        <el-table-column label="接收/已读" width="110">
          <template #default="{ row }">{{ row.recipientCount }} / {{ row.readCount }}</template>
        </el-table-column>
        <el-table-column v-if="!isMobile" prop="senderName" label="发送人" width="120" />
        <el-table-column prop="createTime" label="发送时间" width="175" />
        <el-table-column v-if="!isMobile" label="阅读率" width="100">
          <template #default="{ row }">{{ readRate(row) }}%</template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && !logs.length" :image-size="60" description="还没有发送过消息" />
    </el-card>

    <el-dialog v-model="sendVisible" title="发送站内消息" width="92%" style="max-width: 600px">
      <el-form label-width="88px">
        <el-form-item label="标题" required>
          <el-input v-model="form.title" maxlength="200" show-word-limit placeholder="消息标题" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="form.type" style="width: 100%">
            <el-option v-for="t in typeOptions" :key="t.value" :label="t.label" :value="t.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="内容" required>
          <el-input v-model="form.content" type="textarea" :rows="5" maxlength="2000"
                    show-word-limit placeholder="输入消息内容" />
        </el-form-item>
        <el-form-item label="发送范围">
          <el-radio-group v-model="form.sendScope">
            <el-radio value="ALL">全部用户</el-radio>
            <el-radio value="SPECIFIC">指定用户</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.sendScope === 'SPECIFIC'" label="接收用户" required>
          <el-select v-model="form.recipientIds" multiple filterable collapse-tags
                     placeholder="搜索并选择用户" style="width: 100%">
            <el-option v-for="u in users" :key="u.id" :value="u.id"
                       :label="`${u.nickname || u.username} (${u.username})`" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="sendVisible = false">取消</el-button>
        <el-button type="primary" :loading="sending" @click="send">发送</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailVisible" :title="current?.title" width="92%" style="max-width: 560px">
      <template v-if="current">
        <div class="detail-meta">
          <el-tag size="small" :type="typeTag(current.type)">{{ typeLabel(current.type) }}</el-tag>
          <span>{{ current.senderName }} · {{ current.createTime }}</span>
        </div>
        <div class="detail-content">{{ current.content }}</div>
        <div class="detail-foot">
          接收 {{ current.recipientCount }} 人，已读 {{ current.readCount }} 人
          <span v-if="current.link"> · 跳转 {{ current.link }}</span>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adminApi, type AdminNotice } from '../api'

interface AdminUser {
  id: number
  username: string
  nickname: string
}

const isMobile = window.innerWidth < 768
const loading = ref(false)
const sending = ref(false)
const logs = ref<AdminNotice[]>([])
const users = ref<AdminUser[]>([])
const sendVisible = ref(false)
const detailVisible = ref(false)
const current = ref<AdminNotice>()
const form = reactive<{
  title: string
  content: string
  type: string
  sendScope: 'ALL' | 'SPECIFIC'
  recipientIds: number[]
}>({
  title: '',
  content: '',
  type: 'ANNOUNCEMENT',
  sendScope: 'ALL',
  recipientIds: [],
})

const typeOptions = [
  { value: 'ANNOUNCEMENT', label: '公告' },
  { value: 'SYSTEM', label: '系统消息' },
  { value: 'TRAINING', label: '训练提醒' },
  { value: 'DIET', label: '饮食提醒' },
  { value: 'REPORT', label: '周报通知' },
]

function typeLabel(type: string): string {
  return typeOptions.find((t) => t.value === type)?.label ?? type
}

function typeTag(type: string): 'success' | 'warning' | 'danger' | 'info' | 'primary' {
  if (type === 'TRAINING') return 'success'
  if (type === 'DIET') return 'warning'
  if (type === 'REPORT') return 'primary'
  if (type === 'SYSTEM') return 'info'
  return 'danger'
}

function readRate(row: AdminNotice): number {
  if (!row.recipientCount) return 0
  return Math.round(row.readCount / row.recipientCount * 100)
}

async function loadLogs() {
  loading.value = true
  try {
    const res: any = await adminApi.notices()
    logs.value = res.data ?? []
  } finally {
    loading.value = false
  }
}

async function loadUsers() {
  const res: any = await adminApi.users()
  users.value = res.data ?? []
}

function openSend() {
  Object.assign(form, {
    title: '',
    content: '',
    type: 'ANNOUNCEMENT',
    sendScope: 'ALL',
    recipientIds: [],
  })
  sendVisible.value = true
}

function openDetail(row: AdminNotice) {
  current.value = row
  detailVisible.value = true
}

async function send() {
  if (!form.title.trim()) {
    ElMessage.warning('请输入消息标题')
    return
  }
  if (!form.content.trim()) {
    ElMessage.warning('请输入消息内容')
    return
  }
  if (form.sendScope === 'SPECIFIC' && !form.recipientIds.length) {
    ElMessage.warning('请选择接收用户')
    return
  }
  sending.value = true
  try {
    await adminApi.sendNotice({
      title: form.title,
      content: form.content,
      type: form.type,
      sendScope: form.sendScope,
      recipientIds: form.sendScope === 'SPECIFIC' ? form.recipientIds : undefined,
    })
    ElMessage.success('消息已发送')
    sendVisible.value = false
    await loadLogs()
  } finally {
    sending.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadLogs(), loadUsers()])
})
</script>

<style scoped>
.header { display: flex; justify-content: space-between; align-items: center; gap: 12px; }
.title { font-weight: 700; font-size: 15px; }
.sub { color: #9aa0aa; font-size: 12px; margin-left: 8px; }
.actions { display: flex; gap: 8px; }
.link-title { padding: 0; font-weight: 600; }
.detail-meta { display: flex; align-items: center; gap: 10px; color: #8a8f99; font-size: 12px; }
.detail-content {
  white-space: pre-wrap; line-height: 1.8; color: #333;
  margin-top: 16px; padding: 14px; background: #f7f8fa; border-radius: 10px;
}
.detail-foot { margin-top: 14px; color: #9aa0aa; font-size: 12px; }
@media (max-width: 600px) {
  .header { align-items: flex-start; flex-direction: column; }
  .sub { display: block; margin: 4px 0 0; }
  .actions { width: 100%; justify-content: flex-end; }
}
</style>
