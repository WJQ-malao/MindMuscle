<template>
  <div>
    <AdminPageHeader title="用户管理" description="查看用户列表，调整角色权限及用户数据。">
      <template #actions><el-button @click="load">刷新</el-button></template>
    </AdminPageHeader>
    <el-card shadow="hover">
      <el-table :data="rows" v-loading="loading" stripe>
        <el-table-column v-if="!isMobile" prop="id" label="ID" width="70" />
        <el-table-column prop="username" label="用户名" min-width="120" />
        <el-table-column v-if="!isMobile" prop="nickname" label="昵称" min-width="120" />
        <el-table-column label="角色" min-width="160">
          <template #default="{ row }">
            <el-tag v-for="r in row.roles" :key="r" size="small"
                    :type="r === 'ADMIN' ? 'danger' : 'info'" style="margin-right: 4px">
              {{ r }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="!isMobile" prop="createTime" label="注册时间" width="180" />
        <el-table-column label="操作" :width="isMobile ? 190 : 390" fixed="right">
          <template #default="{ row }">
            <el-button size="small" text type="primary" @click="openProfile(row)">查看资料</el-button>
            <el-button size="small" text :disabled="row.id === myId" @click="openEdit(row)">调整角色</el-button>
            <el-button size="small" text type="warning" @click="openReset(row)">重置密码</el-button>
            <el-button size="small" text type="warning" @click="openDataReset(row)">数据重置</el-button>
            <el-button size="small" text type="danger" :disabled="row.id === myId" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 用户资料详情 -->
    <el-dialog v-model="profileVisible" title="用户资料" width="92%" style="max-width: 560px">
      <div v-loading="profileLoading">
        <el-descriptions v-if="profile" :column="2" border size="small">
          <el-descriptions-item label="用户名">{{ profile.username }}</el-descriptions-item>
          <el-descriptions-item label="昵称">{{ profile.nickname }}</el-descriptions-item>
          <el-descriptions-item label="角色">
            <el-tag v-for="r in profile.roles" :key="r" size="small"
                    :type="r === 'ADMIN' ? 'danger' : 'info'" style="margin-right: 4px">{{ r }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="身高">{{ profile.heightCm ? profile.heightCm + ' cm' : '未填写' }}</el-descriptions-item>
          <el-descriptions-item label="注册时间">{{ profile.createTime }}</el-descriptions-item>
          <el-descriptions-item label="训练计划">{{ profile.planCount }} 个</el-descriptions-item>
          <el-descriptions-item label="打卡记录">{{ profile.checkinCount }} 条</el-descriptions-item>
          <el-descriptions-item label="体测记录">{{ profile.metricCount }} 条</el-descriptions-item>
          <el-descriptions-item label="计划存档">{{ profile.archiveCount }} 个</el-descriptions-item>
        </el-descriptions>
        <el-card v-if="profile?.recentMetrics?.length" shadow="never" style="margin-top: 12px">
          <template #header><span style="font-weight: 600">📈 最近体测</span></template>
          <el-table :data="profile.recentMetrics" size="small">
            <el-table-column prop="recordDate" label="日期" width="120" />
            <el-table-column prop="weightKg" label="体重 (kg)" />
            <el-table-column prop="bodyFat" label="体脂率 (%)" />
          </el-table>
        </el-card>
        <el-empty v-else-if="profile && !profileLoading" description="暂无体测记录" :image-size="60" />
      </div>
    </el-dialog>

    <el-dialog v-model="dialogVisible" title="调整角色" width="88%" style="max-width: 420px">
      <p class="tip">为用户 <b>{{ current?.username }}</b> 分配角色：</p>
      <el-checkbox-group v-model="editRoles">
        <el-checkbox value="USER" label="USER">普通用户（健身功能）</el-checkbox>
        <el-checkbox value="ADMIN" label="ADMIN">系统管理员（平台管理）</el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <!-- 重置密码 -->
    <el-dialog v-model="resetVisible" title="重置密码" width="88%" style="max-width: 420px">
      <p class="tip">为用户 <b>{{ current?.username }}</b> 设置新密码（至少 6 位）：</p>
      <el-input v-model="newPassword" type="password" show-password placeholder="新密码" maxlength="64" />
      <template #footer>
        <el-button @click="resetVisible = false">取消</el-button>
        <el-button type="warning" :loading="resetSaving" @click="doReset">重置</el-button>
      </template>
    </el-dialog>

    <!-- 数据重置：选择要清理的数据类别 -->
    <el-dialog v-model="dataResetVisible" title="数据重置" width="88%" style="max-width: 460px">
      <p class="tip">
        重置用户 <b>{{ current?.username }}</b> 的个人数据，账号、密码和角色不受影响：
      </p>
      <el-checkbox-group v-model="resetCategories" class="reset-cats">
        <el-checkbox v-for="opt in resetOptions" :key="opt.value" :value="opt.value">
          {{ opt.label }}
        </el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="dataResetVisible = false">取消</el-button>
        <el-button type="danger" :loading="dataResetSaving" :disabled="!resetCategories.length" @click="doDataReset">
          重置所选数据
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '../api'
import AdminPageHeader from './AdminPageHeader.vue'

interface AdminUser {
  id: number
  username: string
  nickname: string
  roles: string[]
  createTime: string
}

const rows = ref<AdminUser[]>([])
const loading = ref(false)
/** 窄屏隐藏次要表格列 + 收窄操作列 */
const isMobile = window.innerWidth < 768
const dialogVisible = ref(false)
const saving = ref(false)
const current = ref<AdminUser>()
const editRoles = ref<string[]>([])
const myId = ref(Number(localStorage.getItem('userId')) || 0)

const profileVisible = ref(false)
const profileLoading = ref(false)
const profile = ref<any>()

const resetVisible = ref(false)
const resetSaving = ref(false)
const newPassword = ref('')

const dataResetVisible = ref(false)
const dataResetSaving = ref(false)
const resetCategories = ref<string[]>([])
const resetOptions = [
  { value: 'plan', label: '训练计划（含动作、每日名称）' },
  { value: 'checkin', label: '打卡记录' },
  { value: 'archive', label: '计划存档' },
  { value: 'metric', label: '体测记录' },
  { value: 'diet', label: '饮食记录' },
  { value: 'nutrition', label: '营养目标' },
  { value: 'customFood', label: '个人自定义食物' },
  { value: 'notice', label: '消息通知记录' },
]

async function load() {
  loading.value = true
  try {
    const res: any = await adminApi.users()
    rows.value = res.data
  } finally {
    loading.value = false
  }
}

async function openProfile(row: AdminUser) {
  current.value = row
  profileVisible.value = true
  profileLoading.value = true
  try {
    const res: any = await adminApi.userProfile(row.id)
    profile.value = res.data
  } finally {
    profileLoading.value = false
  }
}

function openEdit(row: AdminUser) {
  current.value = row
  editRoles.value = [...row.roles]
  dialogVisible.value = true
}

async function save() {
  saving.value = true
  try {
    await adminApi.updateRoles(current.value!.id, editRoles.value)
    ElMessage.success('角色已更新')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

function openReset(row: AdminUser) {
  current.value = row
  newPassword.value = ''
  resetVisible.value = true
}

async function doReset() {
  if (newPassword.value.length < 6) {
    ElMessage.warning('新密码至少 6 位')
    return
  }
  resetSaving.value = true
  try {
    await adminApi.resetPassword(current.value!.id, newPassword.value)
    ElMessage.success('密码已重置')
    resetVisible.value = false
  } finally {
    resetSaving.value = false
  }
}

function openDataReset(row: AdminUser) {
  current.value = row
  resetCategories.value = []
  dataResetVisible.value = true
}

async function doDataReset() {
  if (!resetCategories.value.length) {
    ElMessage.warning('请至少选择一类要清理的数据')
    return
  }
  const labels = resetOptions
    .filter((o) => resetCategories.value.includes(o.value))
    .map((o) => o.label)
    .join('、')
  try {
    await ElMessageBox.confirm(
      `确定重置用户「${current.value!.username}」的数据吗？将清理：${labels}。`,
      '数据重置（1/2）',
      { type: 'warning', confirmButtonText: '下一步', cancelButtonText: '取消' },
    )
  } catch { return }
  try {
    await ElMessageBox.confirm(
      `再次确认：将永久删除用户「${current.value!.username}」所选的个人数据，不可恢复。`,
      '数据重置（2/2）',
      { type: 'error', confirmButtonText: '确认重置', cancelButtonText: '取消' },
    )
  } catch { return }
  dataResetSaving.value = true
  try {
    const res: any = await adminApi.resetUserData(current.value!.id, resetCategories.value)
    ElMessage.success(`数据已重置，共清理 ${res.data?.total ?? 0} 条记录`)
    dataResetVisible.value = false
    load()
  } finally {
    dataResetSaving.value = false
  }
}

async function remove(row: AdminUser) {
  try {
    await ElMessageBox.confirm(
      `确定删除用户「${row.username}」吗？将同时删除其训练计划、打卡、体测、存档、饮食、消息等全部个人数据。`,
      '删除用户（1/2）',
      { type: 'warning', confirmButtonText: '下一步', cancelButtonText: '取消' },
    )
  } catch { return }
  try {
    await ElMessageBox.confirm(
      `再次确认：用户「${row.username}」及其全部个人数据将被永久删除，不可恢复。`,
      '删除用户（2/2）',
      { type: 'error', confirmButtonText: '确认永久删除', cancelButtonText: '取消' },
    )
  } catch { return }
  await adminApi.deleteUser(row.id)
  ElMessage.success('用户已删除')
  load()
}

onMounted(load)
</script>

<style scoped>
.header { display: flex; justify-content: space-between; align-items: center; }
.tip { margin: 0 0 12px; color: #666; }
.reset-cats { display: flex; flex-direction: column; gap: 10px; }
</style>
