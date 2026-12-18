<template>
  <div>
    <AdminPageHeader title="知识库管理" description="上传、预览和维护供 AI 教练检索引用的健身知识文档。" />
    <el-card shadow="hover">
      <template #header>上传健身知识文档（入库后 AI 教练可检索引用）</template>
      <el-upload drag :auto-upload="false" :limit="1" accept=".pdf,.txt,.docx,.md"
                 :on-change="(f: any) => (file = f.raw)" :on-remove="() => (file = null)">
        <el-icon size="40" color="#409eff"><UploadFilled /></el-icon>
        <div>拖拽文件到此处，或点击选择（PDF / TXT / DOCX / MD，≤20MB）</div>
      </el-upload>
      <div class="upload-actions">
        <el-button type="primary" style="margin-top: 12px" :disabled="!file" :loading="uploading"
                   @click="upload">
          {{ uploading ? '解析入库中…' : '开始入库' }}
        </el-button>
      </div>
    </el-card>

    <el-card shadow="hover" style="margin-top: 16px">
      <template #header>已入库文档</template>
      <el-table :data="files" v-loading="loading" stripe>
        <el-table-column prop="fileName" label="文件名" min-width="220" show-overflow-tooltip />
        <el-table-column prop="chunkCount" label="切片数" width="100" />
        <el-table-column prop="createTime" label="入库时间" width="180" />
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <div class="file-actions">
              <el-button size="small" text type="primary" @click="preview(row)">
                <el-icon><View /></el-icon>查看
              </el-button>
              <el-button size="small" text type="primary" @click="download(row)">
                <el-icon><Download /></el-icon>下载
              </el-button>
              <el-button type="danger" size="small" text @click="remove(row)">
                <el-icon><Delete /></el-icon>删除
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && files.length === 0" description="知识库为空，请先上传健身知识文档" />
    </el-card>

    <el-dialog v-model="previewVisible" :title="previewData?.fileName" width="720px">
      <div v-loading="previewLoading">
        <pre class="preview-text">{{ previewData?.text }}</pre>
        <el-alert v-if="previewData?.truncated" type="warning" :closable="false" style="margin-top: 8px"
                  title="文件过大，仅预览前 200KB，完整内容请下载查看" />
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { knowledgeApi, type KnowledgeFile } from '../api'
import AdminPageHeader from './AdminPageHeader.vue'

const file = ref<File | null>(null)
const files = ref<KnowledgeFile[]>([])
const loading = ref(false)
const uploading = ref(false)
const previewVisible = ref(false)
const previewLoading = ref(false)
const previewData = ref<any>(null)

async function load() {
  loading.value = true
  try {
    const res: any = await knowledgeApi.files()
    files.value = res.data
  } finally {
    loading.value = false
  }
}

async function upload() {
  if (!file.value) return
  uploading.value = true
  try {
    const res: any = await knowledgeApi.upload(file.value)
    ElMessage.success(`入库成功：${res.data.chunkCount} 个切片`)
    file.value = null
    load()
  } finally {
    uploading.value = false
  }
}

async function remove(row: KnowledgeFile) {
  await ElMessageBox.confirm(`确定从知识库删除「${row.fileName}」吗？`, '提示', { type: 'warning' })
  await knowledgeApi.remove(row.id)
  ElMessage.success('已删除')
  load()
}

async function preview(row: KnowledgeFile) {
  previewVisible.value = true
  previewLoading.value = true
  previewData.value = null
  try {
    const res: any = await knowledgeApi.preview(row.id)
    previewData.value = res.data
  } catch (e: any) {
    previewVisible.value = false
    ElMessage.error(e?.message || '预览失败')
  } finally {
    previewLoading.value = false
  }
}

async function download(row: KnowledgeFile) {
  try {
    await knowledgeApi.download(row.id, row.fileName)
  } catch {
    ElMessage.error('下载失败')
  }
}

onMounted(load)
</script>

<style scoped>
.upload-actions { display: flex; align-items: center; gap: 18px; flex-wrap: wrap; }
.file-actions { display: flex; align-items: center; gap: 8px; white-space: nowrap; }
.file-actions :deep(.el-button) { margin: 0; padding: 0 4px; }
.file-actions :deep(.el-icon) { margin-right: 3px; }
.preview-text {
  max-height: 55vh;
  overflow: auto;
  margin: 0;
  padding: 12px;
  background: #f7f8fa;
  border-radius: 8px;
  font-family: Consolas, Monaco, monospace;
  font-size: 13px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
}
</style>
