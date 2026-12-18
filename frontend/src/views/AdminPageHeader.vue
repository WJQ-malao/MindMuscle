<template>
  <div class="admin-page-header">
    <BackButton v-if="showBack" :to="target" />
    <div class="heading-content">
      <h3>{{ title }}</h3>
      <p v-if="description">{{ description }}</p>
    </div>
    <div v-if="$slots.actions" class="header-actions"><slot name="actions" /></div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import BackButton from './BackButton.vue'
import { isMobilePath } from '../utils/route'

const props = withDefaults(defineProps<{ title: string; description?: string; backTo?: string; showBack?: boolean }>(), {
  showBack: true,
})
const route = useRoute()
const target = computed(() => props.backTo ?? (isMobilePath(route.path) ? '/m/admin' : '/dashboard'))
</script>

<style scoped>
.admin-page-header { display: flex; align-items: flex-start; gap: 12px; margin-bottom: 18px; }
.admin-page-header :deep(.back-button) { margin-top: 1px; }
.heading-content { flex: 1; min-width: 0; }
.heading-content h3 { margin: 0 0 6px; font-size: 20px; }
.heading-content p { margin: 0; color: #909399; font-size: 13px; line-height: 1.6; }
.header-actions { flex: none; }
@media (max-width: 768px) {
  .admin-page-header { gap: 8px; }
  .heading-content h3 { font-size: 18px; }
}
</style>
