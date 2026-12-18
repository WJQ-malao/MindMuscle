<template>
  <div class="archives-page">
    <div class="back-row">
      <BackButton @click="goBack" />
    </div>
    <div class="archives-hero">
      <div class="hero-overline">WORKOUT COLLECTION</div>
      <h2>全部计划存档</h2>
      <p>把有效的训练安排保存下来，随时调整、复用并持续迭代。</p>
      <div class="hero-tags"><span>训练模板</span><span>动作管理</span><span>随时复用</span></div>
    </div>
    <PlanArchivePanel :limit="0" :show-view-all="false" />
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PlanArchivePanel from './PlanArchivePanel.vue'
import BackButton from './BackButton.vue'
import { isMobilePath } from '../utils/route'

const route = useRoute()
const router = useRouter()
const returnPath = computed(() => isMobilePath(route.path) ? '/m/profile' : '/metrics')
function goBack() {
  router.push(returnPath.value)
}
</script>

<style scoped>
.archives-page { max-width: 1100px; margin: 0 auto; }
.back-row { margin-bottom: 10px; }
.back-row :deep(.el-button) { padding-left: 0; }
.archives-hero {
  margin-bottom: 18px; padding: 22px 24px; border-radius: 18px; color: #fff;
  background: linear-gradient(135deg,#172554,#4f46e5 60%,#7c3aed);
  box-shadow: 0 12px 28px rgba(79,70,229,.22);
}
.hero-overline { font-size: 10px; letter-spacing: 2px; opacity: .55; }
.archives-hero h2 { margin: 7px 0; font-size: 24px; }
.archives-hero p { margin: 0; font-size: 13px; opacity: .75; }
.hero-tags { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 15px; }
.hero-tags span { padding: 5px 10px; border-radius: 999px; background: rgba(255,255,255,.12); font-size: 11px; }
@media (max-width: 600px) {
  .archives-hero { padding: 18px; border-radius: 16px; }
  .archives-hero h2 { font-size: 21px; }
}
</style>
