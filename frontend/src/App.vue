<template>
  <router-view />
  <!-- 全局请求指示器：300ms 后才出现，不遮挡内容 -->
  <div v-if="httpState.visible" class="http-bar" :class="{ failed: httpState.failed }" />
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import { httpState } from '@/utils/httpIndicator'

let selectObserver: MutationObserver | null = null
let labelRaf = 0

/**
 * Element Plus 的 el-select 内部 combobox input 默认无 aria-label，axe 报 label(critical)。
 * 按最近的表单标签 / 占位文案补齐；数据异步渲染，所以用 MutationObserver 节流补。
 */
function labelSelectInputs() {
  document.querySelectorAll<HTMLInputElement>('.el-select input[role="combobox"]:not([aria-label])').forEach((input) => {
    const sel = input.closest('.el-select')
    const formItem = sel?.closest('.el-form-item')
    const label = formItem?.querySelector('.el-form-item__label')?.textContent?.trim()
    const placeholder =
      input.getAttribute('placeholder') ||
      sel?.querySelector('.el-select__placeholder')?.textContent?.trim() ||
      ''
    input.setAttribute('aria-label', label || placeholder || '选择')
  })
}

onMounted(() => {
  labelSelectInputs()
  selectObserver = new MutationObserver(() => {
    if (labelRaf) return
    labelRaf = requestAnimationFrame(() => {
      labelRaf = 0
      labelSelectInputs()
    })
  })
  selectObserver.observe(document.body, { childList: true, subtree: true })
})

onBeforeUnmount(() => {
  selectObserver?.disconnect()
  if (labelRaf) cancelAnimationFrame(labelRaf)
})
</script>

<style>
html,
body,
#app {
  height: 100%;
  margin: 0;
  font-family: 'Microsoft YaHei', 'PingFang SC', sans-serif;
}
.http-bar {
  position: fixed;
  left: 0;
  top: 0;
  z-index: 3000;
  height: 2px;
  width: 100%;
  background: linear-gradient(90deg, #38bdf8, #6366f1, #38bdf8);
  background-size: 200% 100%;
  animation: http-bar-move 1.1s linear infinite;
  box-shadow: 0 0 8px rgba(56, 189, 248, 0.6);
  pointer-events: none;
}
.http-bar.failed {
  background: #f04438;
  animation: none;
}
@keyframes http-bar-move {
  0% { background-position: 0% 0; }
  100% { background-position: 200% 0; }
}
</style>
