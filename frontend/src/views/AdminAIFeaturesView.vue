<template>
  <div class="desktop-ai-page">
    <AdminPageHeader
      title="AI 功能管理"
      description="在同一页面管理 AI 教练、动作识别和食物识别，关闭后用户端对应功能停止调用。"
      :show-back="false"
    />
    <el-table :data="tableRows" row-key="key" v-loading="loading">
      <el-table-column label="功能" min-width="230">
        <template #default="{ row }">
          <div class="feature-name" :class="{ 'child-feature': row.parentKey }">
            <div class="feature-icon"><el-icon :size="22"><component :is="row.icon" /></el-icon></div>
            <span>{{ row.title }}</span>
            <el-icon
              v-if="row.key === 'coach'"
              class="expand-toggle"
              :class="{ expanded }"
              title="展开或收起动作识别"
              @click.stop="expanded = !expanded"
            >
              <ArrowRight />
            </el-icon>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="功能说明" min-width="360">
        <template #default="{ row }"><span class="feature-desc">{{ row.description }}</span></template>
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
          <div class="feature-actions">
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
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, Camera, ChatDotRound, Food } from '@element-plus/icons-vue'
import { adminApi } from '../api'
import AdminPageHeader from './AdminPageHeader.vue'

type FeatureKey = 'coach' | 'exercise' | 'food'

const router = useRouter()
const loading = ref(false)
const changing = ref<FeatureKey | ''>('')
const features = reactive<Record<FeatureKey, boolean>>({ coach: true, exercise: true, food: true })
const items: { key: FeatureKey; title: string; description: string; icon: any }[] = [
  { key: 'coach', title: 'AI 教练', description: '管理知识库问答、训练对话和训练计划生成等 AI 教练能力。', icon: ChatDotRound },
  { key: 'exercise', title: '动作识别', description: '管理拍照识别动作、视频动作识别、计数和规范性评分。', icon: Camera },
  { key: 'food', title: '食物识别', description: '管理拍照识别食物、估算份量和营养信息。', icon: Food },
]
const expanded = ref(true)
const tableRows = computed(() => expanded.value
  ? [items[0], { ...items[1], parentKey: 'coach' }, items[2]]
  : [items[0], items[2]])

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

function openAnalysisConfigs() {
  router.push('/admin/analysis-configs')
}

onMounted(load)
</script>

<style scoped>
.desktop-ai-page { width: 100%; }
.feature-name { display: flex; align-items: center; gap: 12px; font-weight: 600; }
.expand-toggle { color: #909399; cursor: pointer; transition: transform 0.2s; }
.expand-toggle:hover { color: #409eff; }
.expand-toggle.expanded { transform: rotate(90deg); }
.child-feature { padding-left: 34px; position: relative; }
.child-feature::before {
  content: '';
  position: absolute;
  left: 12px;
  top: -22px;
  width: 12px;
  height: 40px;
  border-left: 1px solid #dcdfe6;
  border-bottom: 1px solid #dcdfe6;
}
.feature-icon {
  width: 40px; height: 40px; border-radius: 10px; flex: none;
  display: flex; align-items: center; justify-content: center;
  color: #409eff; background: #ecf5ff;
}
.feature-desc { color: #909399; line-height: 1.6; }
.feature-actions { display: flex; align-items: center; gap: 12px; }
</style>
