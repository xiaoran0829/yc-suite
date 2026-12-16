<template>
  <div class="broken">
    <el-icon class="ico"><WarningFilled /></el-icon>
    <h2>这个页面还没有配好</h2>
    <p class="desc">
      菜单「{{ menuName || '未知' }}」指向的页面组件不存在，所以点进来是空的。
      这不是你的操作问题，请联系管理员在「菜单管理」里修正，或先隐藏该菜单。
    </p>
    <div class="meta">
      <span>菜单 ID：{{ menuId || '—' }}</span>
      <span>组件：{{ component || '—' }}</span>
      <span>路径：{{ routePath }}</span>
    </div>
    <div class="ops">
      <el-button type="primary" @click="goDesktop">回到工作台</el-button>
      <el-button @click="copyInfo">复制诊断信息</el-button>
    </div>
    <p class="hint">
      为什么要有这一页：之前菜单 component 写错时，用户看到的是白屏，没有任何线索，
      也分不清是系统坏了还是自己没权限。现在至少能说清是哪条菜单、该改哪个字段。
    </p>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useFeedback } from '@/composables/useFeedback'

const route = useRoute()
const router = useRouter()
const fb = useFeedback()

const menuName = computed(() => (route.meta?.title as string) || '')
const menuId = computed(() => (route.meta?.menuId as string) || '')
const component = computed(() => (route.meta?.component as string) || '')

const routePath = route.fullPath

function goDesktop() {
  router.push('/desktop')
}

async function copyInfo() {
  const text = [
    `菜单：${menuName.value || '-'}`,
    `菜单ID：${menuId.value || '-'}`,
    `组件：${component.value || '-'}`,
    `路径：${routePath}`,
    `时间：${new Date().toLocaleString()}`
  ].join('\n')
  try {
    await navigator.clipboard.writeText(text)
    fb.ok('诊断信息已复制，可直接发给管理员')
  } catch {
    fb.warn('复制失败，请手动截图本页')
  }
}
</script>

<style scoped>
.broken {
  max-width: 640px;
  margin: 8vh auto 0;
  padding: 0 16px;
  text-align: center;
}
.ico {
  font-size: 40px;
  color: var(--warn, #f79009);
  margin-bottom: 8px;
}
h2 {
  margin: 0 0 10px;
  font-size: 18px;
  color: var(--ink, #16233a);
}
.desc {
  margin: 0 0 14px;
  font-size: 14px;
  line-height: 1.75;
  color: var(--ink-2, #43536b);
  text-align: left;
}
.meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 18px;
  justify-content: center;
  font-size: 12px;
  color: var(--muted, #5b6b82);
  background: var(--panel-2, #f8fafd);
  border: 1px solid var(--line, #e7ecf4);
  border-radius: 8px;
  padding: 10px 12px;
  word-break: break-all;
}
.ops {
  margin: 18px 0 12px;
}
.hint {
  margin: 0;
  font-size: 12px;
  line-height: 1.7;
  color: var(--muted, #5b6b82);
  text-align: left;
}
</style>
