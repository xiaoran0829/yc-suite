<template>
  <svg class="app-icon" viewBox="0 0 24 24" width="20" height="20" aria-hidden="true">
    <path :d="path" fill="currentColor" />
  </svg>
</template>

<script setup lang="ts">
import { computed } from 'vue'

/**
 * 应用图标（内联 SVG，不引图标库）。
 *
 * 替代原来 apps.ts 里的 emoji —— emoji 在各端渲染不一致、大小失控、彩色难与主题协调。
 * 新增应用时在 PATHS 里加一条 path 即可，未登记的回退到「宫格」图标。
 */
const props = defineProps<{ name?: string }>()

const PATHS: Record<string, string> = {
  todo: 'M12 3a9 9 0 1 0 9 9h-2a7 7 0 1 1-7-7V3Zm1 4v6l5 3 1-1.7-4-2.3V7h-2Z',
  apply: 'M6 2h9l5 5v13a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2Zm8 2v4h4l-4-4ZM8 12h8v2H8v-2Zm0 4h8v2H8v-2Zm0-8h4v2H8V8Z',
  notice: 'M12 2a7 7 0 0 0-7 7v5l-2 3v1h18v-1l-2-3V9a7 7 0 0 0-7-7Zm0 20a2.5 2.5 0 0 0 2.5-2.3h-5A2.5 2.5 0 0 0 12 22Z',
  contract: 'M5 3h9l5 5v13H5V3Zm8 2v4h4l-4-4ZM8 12h8v1.8H8V12Zm0 3.4h8v1.8H8v-1.8Z',
  customer: 'M9 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8Zm7 0a3 3 0 1 0 0-6 3 3 0 0 0 0 6ZM9 14c-3.3 0-6 1.6-6 3.6V20h12v-2.4c0-2-2.7-3.6-6-3.6Zm7 .5c-.7 0-1.4.1-2 .3 1.2.9 2 2 2 3.2V20h6v-2c0-1.9-2.7-3.5-6-3.5Z',
  opportunity: 'M12 2 4 6v6c0 5 3.4 9.2 8 10 4.6-.8 8-5 8-10V6l-8-4Zm0 5a3 3 0 0 1 3 3 3 3 0 0 1-2 2.8V16h-2v-3.2A3 3 0 0 1 9 10a3 3 0 0 1 3-3Z',
  workorder: 'M3 20V9l6-4v4l6-4v5h6v10H3Zm4-2h3v-3H7v3Zm5 0h3v-3h-3v3Z',
  material: 'M12 2 3 7v10l9 5 9-5V7l-9-5Zm0 2.3 6.5 3.6L12 11.5 5.5 7.9 12 4.3ZM5 9.6l6 3.3v6.3l-6-3.3V9.6Zm8 9.6v-6.3l6-3.3v6.3l-6 3.3Z',
  flow: 'M4 4h6v6H4V4Zm10 0h6v6h-6V4ZM9 20h6v-6H9v6Zm0-8V8h6v4H9Z',
  user: 'M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8Zm0 2c-4.4 0-8 2.2-8 5v1h16v-1c0-2.8-3.6-5-8-5Z',
  role: 'M12 2 4 5v6c0 5.2 3.4 9.9 8 11 4.6-1.1 8-5.8 8-11V5l-8-3Zm0 4.5 2 4h4l-3.2 2.5 1.2 4.2L12 15l-4 2.2 1.2-4.2L6 10.5h4l2-4Z',
  dept: 'M3 21V8l6-3v4l6-3v4h6v11H3Zm4-2h2v-2H7v2Zm4 0h2v-2h-2v2Zm4 0h2v-2h-2v2Z',
  log: 'M6 2h12v20H6V2Zm2 4v2h8V6H8Zm0 4v2h8v-2H8Zm0 4v2h5v-2H8Z',
  menu: 'M4 5h7v7H4V5Zm9 0h7v7h-7V5ZM4 14h7v7H4v-7Zm9 0h7v7h-7v-7Z'
}

const path = computed(() => PATHS[props.name || ''] || PATHS.menu)
</script>

<style scoped>
.app-icon {
  display: block;
}
</style>
