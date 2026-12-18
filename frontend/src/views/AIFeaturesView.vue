<template>
  <div class="ai-features-page" :class="{ 'mobile-features-page': isMobileRoute }">
    <AdminPageHeader
      :title="selected ? selected.title : 'AI 功能管理'"
      :description="selected ? selected.description : '在同一页面管理 AI 教练、动作识别和食物识别，关闭后用户端对应功能停止调用。'"
      :back-to="selected ? aiHomePath : undefined"
      :show-back="!!selected || isMobileRoute"
    />

    <div v-if="!selected && !isMobileRoute" class="desktop-feature-management" v-loading="loading">
      <el-table :data="desktopRows" row-key="key" default-expand-all>
        <el-table-column label="功能" min-width="230">
          <template #default="{ row }">
            <div class="desktop-feature-name">
              <div class="feature-icon"><el-icon :size="22"><component :is="row.icon" /></el-icon></div>
              <span>{{ row.title }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="功能说明" min-width="360">
          <template #default="{ row }"><span class="desktop-feature-desc">{{ row.description }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <el-tag :type="features[row.key] ? 'success' : 'info'">
              {{ features[row.key] ? '已开启' : '已关闭' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="310">
          <template #default="{ row }">
            <div class="desktop-feature-actions">
              <el-switch
                :model-value="features[row.key]"
                :loading="changing === row.key"
                inline-prompt
                active-text="开启"
                inactive-text="关闭"
                @change="toggle(row.key, $event)"
              />
              <el-button v-if="row.key === 'exercise'" type="primary" plain size="small" @click="openAnalysisConfigs">
                动作分析配置
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div v-if="!selected && isMobileRoute" class="feature-list" v-loading="loading">
      <el-card
        v-for="item in overviewItems"
        :key="item.key"
        shadow="hover"
        class="feature-card feature-link"
        @click="openFeature(item.key)"
      >
        <div class="feature-content">
          <div class="feature-icon"><el-icon :size="24"><component :is="item.icon" /></el-icon></div>
          <div class="feature-info">
            <div class="feature-title">{{ item.title }}</div>
            <div class="feature-desc">{{ item.description }}</div>
          </div>
          <el-tag :type="features[item.key] ? 'success' : 'info'" size="small">
            {{ features[item.key] ? '已开启' : '已关闭' }}
          </el-tag>
          <el-icon class="feature-arrow"><ArrowRight /></el-icon>
        </div>
        <div class="feature-children">
          <button type="button" class="child-link" @click.stop="openFeature(item.key)">
            <span>功能开关</span>
            <el-icon><ArrowRight /></el-icon>
          </button>
          <button v-if="item.key === 'coach'" type="button" class="child-link" @click.stop="openFeature('exercise')">
            <span>动作识别管理</span>
            <el-icon><ArrowRight /></el-icon>
          </button>
        </div>
      </el-card>
    </div>

    <el-card v-else-if="selected" shadow="hover" class="feature-card">
      <div class="feature-content">
        <div class="feature-icon"><el-icon :size="24"><component :is="selected.icon" /></el-icon></div>
        <div class="feature-info">
          <div class="feature-title">{{ selected.title }}开关</div>
          <div class="feature-desc">当前{{ features[selected.key] ? '已开启，用户端可以正常使用。' : '已关闭，用户端对应功能停止调用。' }}</div>
          <div v-if="selected.key === 'exercise'" class="feature-note">
            总开关与动作的启用状态需同时开启，用户才能使用该动作的视频分析。
          </div>
        </div>
        <el-switch
          :model-value="features[selected.key]"
          :loading="changing === selected.key"
          inline-prompt
          active-text="开启"
          inactive-text="关闭"
          @change="toggle(selected.key, $event)"
        />
      </div>
      <div v-if="selected.key === 'exercise'" class="feature-actions">
        <el-button type="primary" plain @click="openAnalysisConfigs">进入动作分析配置</el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, Camera, ChatDotRound, Food } from '@element-plus/icons-vue'
import { adminApi } from '../api'
import { isMobilePath } from '../utils/route'
import AdminPageHeader from './AdminPageHeader.vue'

type FeatureKey = 'coach' | 'exercise' | 'food'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const changing = ref<FeatureKey | ''>('')
const features = reactive<Record<FeatureKey, boolean>>({ coach: true, exercise: true, food: true })
const featureItems: { key: FeatureKey; title: string; description: string; icon: any }[] = [
  { key: 'coach', title: 'AI 教练', description: '管理知识库问答、训练对话和训练计划生成等 AI 教练能力。', icon: ChatDotRound },
  { key: 'exercise', title: '动作识别', description: '管理拍照识别动作、视频动作识别、计数和规范性评分。', icon: Camera },
  { key: 'food', title: '食物识别', description: '管理拍照识别食物、估算份量和营养信息。', icon: Food },
]

const overviewItems = computed(() => featureItems.filter((item) => item.key !== 'exercise'))
const isMobileRoute = computed(() => isMobilePath(route.path))
const desktopRows = computed(() => [
  { ...featureItems[0], children: [featureItems[1]] },
  featureItems[2],
])
const selected = computed(() => featureItems.find((item) => item.key === route.params.feature))
const aiHomePath = computed(() => isMobilePath(route.path) ? '/m/admin/ai' : '/admin/ai')

async function load() {
  loading.value = true
  try {
    const res: any = await adminApi.aiFeatures()
    Object.assign(features, res.data)
  } finally {
    loading.value = false
  }
}

async function toggle(feature: FeatureKey, enabled: boolean) {
  changing.value = feature
  try {
    const res: any = await adminApi.setAiFeature(feature, enabled)
    features[feature] = enabled
    ElMessage.success(res.data || '设置已保存')
  } finally {
    changing.value = ''
  }
}

function openFeature(feature: FeatureKey) {
  router.push(`${aiHomePath.value}/${feature}`)
}

function openAnalysisConfigs() {
  router.push(isMobilePath(route.path) ? '/m/admin/analysis-configs' : '/admin/analysis-configs')
}

onMounted(load)
</script>

<style scoped>
.ai-features-page { width: 100%; }
.mobile-features-page { max-width: 900px; margin: 0 auto; }
.desktop-feature-management { padding: 8px 0; }
.desktop-feature-name { display: flex; align-items: center; gap: 12px; font-weight: 600; }
.desktop-feature-desc { color: #909399; line-height: 1.6; }
.desktop-feature-actions { display: flex; align-items: center; gap: 12px; }
.feature-list { display: flex; flex-direction: column; gap: 14px; }
.feature-link { cursor: pointer; }
.feature-content { display: flex; align-items: center; gap: 14px; }
.feature-icon {
  width: 44px; height: 44px; border-radius: 12px; flex: none;
  display: flex; align-items: center; justify-content: center;
  color: #409eff; background: #ecf5ff;
}
.feature-info { flex: 1; min-width: 0; }
.feature-title { font-size: 16px; font-weight: 600; }
.feature-desc { color: #909399; font-size: 13px; line-height: 1.6; margin-top: 5px; }
.feature-arrow { color: #c0c4cc; flex: none; }
.feature-children {
  margin: 14px 0 0 58px;
  padding-left: 14px;
  border-left: 2px solid #dfe6f1;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.child-link {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 10px 12px;
  border: 1px solid #ebeef5;
  border-radius: 8px;
  background: #f7f9fc;
  color: #606266;
  font-size: 14px;
  text-align: left;
  cursor: pointer;
}
.child-link:hover { color: #409eff; border-color: #b3d8ff; background: #ecf5ff; }
.child-link > span { flex: 1; }
.feature-note { color: #e6a23c; font-size: 12px; line-height: 1.6; margin-top: 8px; }
.feature-actions { border-top: 1px solid #ebeef5; padding-top: 14px; margin-top: 14px; }
@media (max-width: 768px) {
  .feature-content { gap: 10px; }
  .feature-icon { width: 38px; height: 38px; }
  .feature-children { margin-left: 48px; }
  .feature-content :deep(.el-switch) { flex: none; }
}
</style>
