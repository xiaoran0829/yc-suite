<template>
  <nav class="mtb" v-if="visible">
    <router-link v-for="t in tabs" :key="t.path" :to="t.path" class="tab"
      :class="{ on: isActive(t.path) }">
      <span class="ico">{{ t.icon }}</span>
      <span class="lbl">{{ t.label }}</span>
      <span v-if="t.badge && badgeCount(t.badge)" class="dot">{{ badgeCount(t.badge) }}</span>
    </router-link>
  </nav>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { get } from '@/api/request'
import { pageTodo } from '@/api/workflow'

const route = useRoute()
const isMobile = ref(false)
const unread = ref(0)
const todoCount = ref(0)

const tabs = [
  { path: '/desktop', label: '工作台', icon: '▦', badge: '' },
  { path: '/wf/todo', label: '待办', icon: '✓', badge: 'todo' },
  { path: '/oa/apply', label: '发起', icon: '＋', badge: '' },
  { path: '/system/message', label: '消息', icon: '🔔', badge: 'msg' },
  { path: '/system/user', label: '我的', icon: '👤', badge: '' }
]

const visible = computed(() => isMobile.value)

function isActive(p: string) {
  return route.path === p || route.path.startsWith(p + '/')
}

function badgeCount(kind: string) {
  if (kind === 'todo') return todoCount.value
  if (kind === 'msg') return unread.value
  return 0
}

let mq: MediaQueryList | null = null
function onResize(e: MediaQueryListEvent | MediaQueryList) {
  isMobile.value = e.matches
}

async function loadBadges() {
  try {
    const r: any = await get('/sys/messages', { pageNum: 1, pageSize: 1, unreadOnly: true })
    unread.value = r?.total || 0
  } catch { unread.value = 0 }
  try {
    const res: any = await pageTodo({ pageNum: 1, pageSize: 1 })
    todoCount.value = res?.total || 0
  } catch { todoCount.value = 0 }
}

onMounted(() => {
  mq = window.matchMedia('(max-width: 768px)')
  onResize(mq)
  mq.addEventListener('change', onResize)
  loadBadges()
})

onUnmounted(() => {
  mq?.removeEventListener('change', onResize)
})
</script>

<style scoped>
.mtb {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 100;
  display: none;
  background: #fff;
  border-top: 1px solid var(--line, #e7e9ee);
  padding-bottom: env(safe-area-inset-bottom, 0);
  box-shadow: 0 -2px 12px rgba(0, 0, 0, 0.04);
}
@media (max-width: 768px) {
  .mtb { display: flex; }
}
.tab {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  padding: 7px 0 6px;
  text-decoration: none;
  color: var(--muted, #8b93a1);
  position: relative;
  -webkit-tap-highlight-color: transparent;
}
.tab.on { color: var(--primary, #2f6bff); }
.tab .ico { font-size: 19px; line-height: 1; }
.tab .lbl { font-size: 10.5px; }
.tab .dot {
  position: absolute;
  top: 3px;
  right: 50%;
  transform: translateX(16px);
  min-width: 15px;
  height: 15px;
  padding: 0 4px;
  border-radius: 8px;
  background: #ef4444;
  color: #fff;
  font-size: 10px;
  line-height: 15px;
  text-align: center;
}
</style>
