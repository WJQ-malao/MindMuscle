<template>
  <el-button
    circle
    class="back-button"
    title="返回上一级"
    aria-label="返回上一级"
    @click="goBack"
  >
    <el-icon :size="18"><ArrowLeft /></el-icon>
  </el-button>
</template>

<script setup lang="ts">
import { useAttrs } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowLeft } from '@element-plus/icons-vue'

const props = defineProps<{ to?: string }>()
const emit = defineEmits<{ click: [] }>()
const attrs = useAttrs()
const router = useRouter()

function goBack() {
  emit('click')
  if (props.to) router.push(props.to)
  else if (!attrs.onClick) router.back()
}
</script>

<style scoped>
.back-button {
  width: 34px;
  height: 34px;
  flex: none;
  padding: 0;
  color: #606266;
  border: 1px solid #e4e7ed;
  background: #fff;
  box-shadow: 0 2px 8px rgba(31, 35, 41, 0.06);
  transition: color 0.2s, border-color 0.2s, background 0.2s;
}
.back-button:hover {
  color: #409eff;
  border-color: #b3d8ff;
  background: #ecf5ff;
}
</style>
