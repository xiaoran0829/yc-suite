<template>
  <div class="yc-layout">
    <!-- 桌面：固定侧栏 -->
    <el-aside v-if="!isMobile" class="yc-aside" aria-label="侧边导航">
      <div class="yc-logo">
        <img v-if="site['site.logo']" :src="site['site.logo']" class="yc-logo-img" alt="logo" />
        <span v-else class="yc-logo-mark">{{ site['site.name'].slice(0, 1) }}</span>
        <span class="yc-logo-text">
          <b>{{ site['site.name'] }}</b>
          <small>{{ site['site.short_name'] }} · V1.1</small>
        </span>
      </div>
      <MenuNav />
    </el-aside>

    <!-- 移动：抽屉菜单（默认收起，汉堡触发） -->
    <el-drawer
      v-else
      v-model="drawer"
      direction="ltr"
      :with-header="false"
      size="210px"
      class="yc-drawer"
    >
      <div class="yc-logo">
        <img v-if="site['site.logo']" :src="site['site.logo']" class="yc-logo-img" alt="logo" />
        <span v-else class="yc-logo-mark">{{ site['site.name'].slice(0, 1) }}</span>
        <span class="yc-logo-text">
          <b>{{ site['site.name'] }}</b>
          <small>{{ site['site.short_name'] }} · V1.1</small>
        </span>
      </div>
      <MenuNav @select="drawer = false" />
    </el-drawer>

    <div class="yc-main-wrap">
      <el-header class="yc-header">
        <div class="yc-header-left">
          <h1 class="sr-only">{{ pageTitle || '工作台' }}</h1>
          <el-button
            v-if="isMobile"
            class="yc-menu-btn"
            text
            aria-label="打开菜单"
            @click="drawer = true"
          >☰</el-button>
          <el-breadcrumb separator="/" class="yc-crumb">
            <el-breadcrumb-item :to="{ path: '/desktop' }">工作台</el-breadcrumb-item>
            <el-breadcrumb-item v-if="groupName">{{ groupName }}</el-breadcrumb-item>
            <el-breadcrumb-item v-if="pageTitle && pageTitle !== '工作台'">{{ pageTitle }}</el-breadcrumb-item>
          </el-breadcrumb>
        </div>
        <div class="yc-header-right">
          <el-input
            v-model="globalSearch"
            class="yc-search"
            placeholder="搜索功能，回车直达"
            clearable
            @keyup.enter="onSearch"
          >
            <template #prefix>
              <svg viewBox="0 0 24 24" width="15" height="15" aria-hidden="true">
                <path d="M11 4a7 7 0 1 0 4.9 12l4.1 4.1 1.4-1.4-4.1-4.1A7 7 0 0 0 11 4Zm0 2a5 5 0 1 1 0 10 5 5 0 0 1 0-10Z" fill="currentColor" />
              </svg>
            </template>
          </el-input>
          <el-popover placement="bottom-end" :width="340" trigger="click" @show="loadMessages">
            <template #reference>
              <span class="yc-bell" title="消息">
            <svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true">
              <path d="M12 3a6 6 0 0 0-6 6v3.6L4.6 16h14.8L18 12.6V9a6 6 0 0 0-6-6Zm0 18a2.6 2.6 0 0 0 2.6-2.4H9.4A2.6 2.6 0 0 0 12 21Z" fill="currentColor" />
            </svg>
                <i v-if="unread > 0" class="yc-bell-dot" />
                <b v-if="unread > 0" class="yc-bell-count">{{ unread > 99 ? '99+' : unread }}</b>
              </span>
            </template>
            <div class="msg-panel">
              <div class="msg-head">
                <span>消息 <em v-if="unread">{{ unread }} 条未读</em></span>
                <a @click="readAllMessages">全部已读</a>
                <a @click="router.push('/system/message')">查看全部</a>
              </div>
              <ul class="msg-list">
                <li v-for="m in messages" :key="m.id" :class="{ unread: m.readFlag === 0 }" @click="openMessage(m)">
                  <div class="msg-title">{{ m.title }}</div>
                  <div class="msg-meta">{{ m.content || '' }}</div>
                  <div class="msg-time">{{ (m.createTime || '').slice(5, 16) }}</div>
                </li>
                <li v-if="!messages.length" class="msg-empty">暂无消息</li>
              </ul>
            </div>
          </el-popover>
        </div>
        <el-dropdown trigger="click" class="yc-user-drop" @command="onUserCommand">
          <span class="yc-user">
            <el-avatar :size="28" :src="userStore.avatar || undefined" class="yc-avatar">
              <span class="yc-avatar-fallback">{{ avatarChar }}</span>
            </el-avatar>
            <span class="yc-username">{{ displayName }}</span>
            <span class="yc-caret">▾</span>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="profile">个人信息</el-dropdown-item>
              <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </el-header>

      <div v-if="!isMobile" class="yc-tags" role="tablist" aria-label="已打开页面">
        <button
          v-for="t in tabs"
          :key="t.path"
          type="button"
          role="tab"
          class="yc-tag"
          :class="{ 'is-active': t.path === route.path }"
          :aria-selected="t.path === route.path"
          @click="openTab(t)"
        >
          <span class="yc-tag-t">{{ t.title }}</span>
          <span
            v-if="t.path !== '/desktop'"
            class="yc-tag-x"
            role="button"
            aria-label="关闭页签"
            tabindex="0"
            @click.stop="closeTab(t)"
            @keydown.enter.stop="closeTab(t)"
          >×</span>
        </button>
      </div>

      <el-dialog v-model="profileVisible" title="个人信息" width="360px" align-center>
        <div class="yc-profile-row"><span class="yc-profile-k">用户名</span><span class="yc-profile-v">{{ displayName }}</span></div>
        <div class="yc-profile-row"><span class="yc-profile-k">用户ID</span><span class="yc-profile-v">{{ userStore.userId || '-' }}</span></div>
        <div class="yc-profile-row"><span class="yc-profile-k">昵称</span><span class="yc-profile-v">{{ userStore.nickname || '-' }}</span></div>
        <template #footer>
          <el-button type="primary" @click="profileVisible = false">知道了</el-button>
        </template>
      </el-dialog>
      <el-main>
        <router-view v-slot="{ Component, route: current }">
          <keep-alive :max="10">
            <component :is="Component" :key="current.path" />
          </keep-alive>
        </router-view>
      </el-main>
    </div>
  </div>
  <MobileTabBar />
</template>

<script setup lang="ts">
import { ref, computed, watch, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { get, post } from '@/api/request'
import { useUserStore } from '@/store/user'
import MenuNav from './MenuNav.vue'
import MobileTabBar from '@/components/MobileTabBar.vue'
import { useSiteConfig } from '@/composables/useSiteConfig'

/** 路径 → 页面名（面包屑与全局搜索共用；新增页面在这里登记一行即可） */
const TITLE_MAP: Record<string, string> = {
  '/desktop': '工作台',
  '/wf/todo': '待办审批',
  '/wf/defs': '流程定义',
  '/oa/notice': '公告通知',
  '/oa/apply': '审批中心',
  '/ct/contract': '合同台账',
  '/crm/customer': '客户档案',
  '/crm/opportunity': '商机管理',
  '/mes/workorder': '生产工单',
  '/erp/material': '物料资料',
  '/system/user': '用户管理',
  '/system/role': '角色管理',
  '/system/dept': '部门管理',
  '/system/menu': '菜单管理',
  '/system/log': '操作日志',
  '/system/ops': '运维台',
  '/system/forms': '表单设计',
  '/system/forms/design': '表单设计器',
  '/system/apps': '应用市场',
  '/system/settings': '系统设置',
  '/system/message': '消息中心',
  '/oa/meeting': '会议管理',
  '/oa/attendance': '考勤管理',
  '/oa/kb': '知识库',
  '/oa/doc': '公文管理',
  '/oa/doc/print': '公文版式预览',
  '/oa/duty': '值班管理',
  '/oa/supervise': '督查督办',
  '/oa/archive': '档案管理',
  '/oa/asset': '固定资产',
  '/oa/vehicle': '用车管理',
  '/oa/supply': '办公用品',
  '/oa/schedule': '日程安排',
  '/oa/forum': '内部论坛',
  '/fin/account': '会计科目',
  '/fin/voucher': '凭证管理',
  '/fin/reports': '财务报表',
  '/erp/stock': '库存查询',
  '/erp/purchase': '采购订单',
  '/erp/sales': '销售订单',
  '/erp/report': '经营报表'
}

const userStore = useUserStore()
const route = useRoute()
const router = useRouter()
const drawer = ref(false)
const site = useSiteConfig()
const isMobile = ref(false)
const profileVisible = ref(false)
/** 站内消息（顶栏铃铛） */
const messages = ref<any[]>([])
const unread = ref(0)
let msgTimer: number | undefined

async function loadUnread() {
  try {
    const r: any = await get('/sys/messages/unread-count')
    unread.value = r?.count || 0
  } catch {
    unread.value = 0
  }
}
async function loadMessages() {
  try {
    const r: any = await get('/sys/messages', { pageNum: 1, pageSize: 8 })
    messages.value = r?.rows || []
  } catch {
    messages.value = []
  }
  loadUnread()
}
async function openMessage(m: any) {
  try {
    if (m.readFlag === 0) {
      await post('/sys/messages/' + m.id + '/read')
      m.readFlag = 1
      loadUnread()
    }
  } catch {
    /* 已读失败不打断跳转 */
  }
  if (m.link) router.push(m.link)
}
async function readAllMessages() {
  try {
    await post('/sys/messages/read-all')
    messages.value = messages.value.map((m) => ({ ...m, readFlag: 1 }))
    unread.value = 0
  } catch {
    /* 忽略 */
  }
}
const globalSearch = ref('')

/** 当前页名：精确匹配优先，其次按前缀（设计器子路由等） */
/** 当前页所属业务分组，用于面包屑第二层 */
const groupName = computed(() => {
  const p = route.path
  if (p.startsWith("/oa/notice") || p.startsWith("/oa/apply") || p.startsWith("/oa/meeting")
    || p.startsWith("/oa/attendance") || p.startsWith("/oa/doc") || p.startsWith("/oa/schedule")
    || p.startsWith("/oa/kb") || p.startsWith("/oa/forum")) return "协同办公"
  if (p.startsWith("/oa/")) return "政企管理"
  if (p.startsWith("/ct/") || p.startsWith("/crm/") || p.startsWith("/mes/")
    || p.startsWith("/erp/") || p.startsWith("/fin/")) return "业务应用"
  if (p.startsWith("/wf/defs")) return "流程设计"
  if (p.startsWith("/system/")) return "系统管理"
  return ""
})

const pageTitle = computed(() => {
  const exact = TITLE_MAP[route.path]
  if (exact) return exact
  const hit = Object.keys(TITLE_MAP)
    .filter((k) => k !== '/desktop' && route.path.startsWith(k))
    .sort((a, b) => b.length - a.length)[0]
  return hit ? TITLE_MAP[hit] : ''
})

/** 顶部搜索：在已登记页面里按名称模糊跳转（V1.1 先做导航级，W5 接全局检索） */
function onSearch() {
  const q = globalSearch.value.trim()
  if (!q) return
  const hit = Object.entries(TITLE_MAP).find(([, title]) => title.includes(q))
  if (hit) {
    router.push(hit[0])
    globalSearch.value = ''
  } else {
    ElMessage.info(`没有找到「${q}」相关功能`)
  }
}

// 展示名：昵称优先，退化到用户名，再兜底为「用户」
const displayName = computed(
  () => userStore.nickname || userStore.username || '用户'
)
// 头像缺省兜底：无头像图时显示首字，避免空白
const avatarChar = computed(() => displayName.value.trim().charAt(0) || '用')

function onUserCommand(cmd: string) {
  if (cmd === 'profile') {
    profileVisible.value = true
  } else if (cmd === 'logout') {
    userStore.logout()
    router.push('/login')
  }
}

let mql: MediaQueryList | null = null
function apply(e: MediaQueryList | MediaQueryListEvent) {
  isMobile.value = e.matches
}

onMounted(() => {
  // 刷新页面后 token 还在，但权限集合在内存里会丢 —— 进布局就补拉一次
  userStore.loadPermissions()
  loadUnread()
  msgTimer = window.setInterval(loadUnread, 60000)
  mql = window.matchMedia('(max-width: 767px)')
  apply(mql)
  // 兼容旧内核：addListener 兜底
  if (mql.addEventListener) mql.addEventListener('change', apply)
  else (mql as unknown as { addListener: (f: typeof apply) => void }).addListener(apply)
})

onBeforeUnmount(() => {
  if (msgTimer) window.clearInterval(msgTimer)
  if (!mql) return
  if (mql.removeEventListener) mql.removeEventListener('change', apply)
  else (mql as unknown as { removeListener: (f: typeof apply) => void }).removeListener(apply)
})

/* ---------- 顶部页签（桌面端多页签布局） ---------- */
interface TabItem { path: string; title: string }
const tabs = ref<TabItem[]>([])
const TAB_STORE = 'yc_open_tabs'
function saveTabs() {
  try { sessionStorage.setItem(TAB_STORE, JSON.stringify(tabs.value)) } catch { /* ignore */ }
}
function addTab(path: string) {
  const title = TITLE_MAP[path]
  if (!title) return
  if (!tabs.value.some((t) => t.path === path)) {
    tabs.value.push({ path, title })
    if (tabs.value.length > 12) {
      const idx = tabs.value.findIndex((t) => t.path !== '/desktop' && t.path !== path)
      if (idx >= 0) tabs.value.splice(idx, 1)
    }
    saveTabs()
  }
}
function openTab(t: TabItem) { router.push(t.path) }
function closeTab(t: TabItem) {
  const idx = tabs.value.findIndex((x) => x.path === t.path)
  if (idx < 0) return
  tabs.value.splice(idx, 1)
  saveTabs()
  if (route.path === t.path) {
    const next = tabs.value[idx] || tabs.value[idx - 1] || tabs.value[tabs.value.length - 1]
    router.push(next ? next.path : '/desktop')
  }
}
function restoreTabs() {
  try {
    const raw = sessionStorage.getItem(TAB_STORE)
    if (raw) {
      const arr = JSON.parse(raw)
      if (Array.isArray(arr)) {
        tabs.value = arr.filter((x) => x && typeof x.path === 'string' && TITLE_MAP[x.path])
      }
    }
  } catch { /* ignore */ }
}
restoreTabs()

// 路由切换后自动收起抽屉；同时维护顶部页签
watch(() => route.path, (p) => {
  drawer.value = false
  if (p === '/login') {
    tabs.value = []
    saveTabs()
    return
  }
  addTab(p)
}, { immediate: true })
</script>

<style scoped>
.yc-layout {
  height: 100%;
  display: flex;
  width: 100%;
  min-width: 0;
}
/* 用 div 代替 el-container：Element Plus 的 el-container 渲染 <section>，
 * 把 <header>/<aside> 嵌进 section 里它们就不再是 banner/complementary 地标（axe region 报错） */
.yc-main-wrap {
  flex: 1;
  min-width: 0;
  height: 100%;
  display: flex;
  flex-direction: column;
}
.yc-aside {
  /* 白底侧栏：整列固定高度，菜单区单独滚动（展开多个分组后仍能滚到底） */
  height: 100%;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: #fff;
  border-right: 1px solid var(--line, #e7e9ee);
  color: var(--ink-2, #4b5563);
  --el-menu-bg-color: transparent;
  --el-menu-text-color: var(--ink-2, #4b5563);
  --el-menu-active-color: var(--primary, #4f46e5);
  --el-menu-hover-bg-color: #f6f7f9;
}
.yc-logo {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 60px;
  padding: 0 16px;
  border-bottom: 1px solid var(--line, #e7e9ee);
}
.yc-logo-mark {
  flex: none;
  width: 32px;
  height: 32px;
  border-radius: 10px;
  background: var(--grad-brand);
  color: #fff;
  display: grid;
  place-items: center;
  font-size: 16px;
  font-weight: 700;
  box-shadow: var(--sh-brand);
}
.yc-logo-text {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
  min-width: 0;
}
.yc-logo-text b {
  font-size: 14px;
  color: #f2f7ff;
  letter-spacing: 0.2px;
}
.yc-logo-text small {
  font-size: 11px;
  color: var(--muted, #5b6b82);
  letter-spacing: 0.3px;
}
.yc-header {
  height: 60px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 0 18px;
  /* UI-D 定稿：白底顶栏 + 细底边，整站浅色，靠边框与留白分区 */
  background: #fff;
  border-bottom: 1px solid var(--line, #e7e9ee);
  color: var(--ink, #111827);
}
.yc-crumb {
  font-size: 14px;
}
.yc-crumb :deep(.el-breadcrumb__inner) {
  /* 顶栏是白底，文字必须走深色 token —— 之前是深色主题残留的白字，白字白底看不见 */
  color: var(--muted, #5b6b82);
  font-weight: 500;
}
.yc-crumb :deep(.el-breadcrumb__inner.is-link:hover) {
  color: var(--brand, #2f6bff);
}
.yc-crumb :deep(.el-breadcrumb__item:last-child .el-breadcrumb__inner) {
  color: var(--ink, #16233a);
  font-weight: 600;
}
.yc-crumb :deep(.el-breadcrumb__separator) {
  color: var(--line, #cfd7e3);
}
.yc-header-right {
  display: flex;
  align-items: center;
  gap: 12px;
}
.yc-search {
  width: 260px;
}
.yc-search :deep(.el-input__wrapper) {
  background: var(--panel-2, #f8fafd);
  box-shadow: none;
  border: 1px solid var(--line, #e7ecf4);
  border-radius: 999px;
  padding: 0 12px;
}
.yc-search :deep(.el-input__wrapper.is-focus) {
  border-color: var(--brand, #2f6bff);
  background: rgba(255, 255, 255, 0.12);
}
.yc-search :deep(.el-input__inner) {
  color: #fff;
}
.yc-search :deep(.el-input__inner::placeholder) {
  color: rgba(255, 255, 255, 0.45);
}
.yc-search :deep(.el-input__prefix) {
  color: rgba(255, 255, 255, 0.5);
}
.yc-bell {
  position: relative;
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 10px;
  color: rgba(255, 255, 255, 0.82);
  cursor: pointer;
  transition: background-color 0.2s, color 0.2s;
}
.yc-bell:hover {
  background: rgba(255, 255, 255, 0.12);
  color: #fff;
}
.yc-bell-dot {
  position: absolute;
  top: 8px;
  right: 8px;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--danger);
}
.yc-header-left {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}
.yc-header-title {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.yc-menu-btn {
  font-size: 20px;
  line-height: 1;
  padding: 4px 8px;
}
/* 菜单：圆角条目 + 选中浅蓝底（不再靠纯文字颜色区分） */
.yc-aside :deep(.el-menu) {
  border-right: none;
  padding: 8px 10px 16px;
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overscroll-behavior: contain;
}
.yc-aside :deep(.el-menu)::-webkit-scrollbar {
  width: 6px;
}
.yc-aside :deep(.el-menu)::-webkit-scrollbar-thumb {
  background: #d7deea;
  border-radius: 3px;
}
.yc-aside :deep(.el-menu-item),
.yc-aside :deep(.el-sub-menu__title) {
  height: 40px;
  line-height: 40px;
  margin: 1px 0;
  border-radius: 8px;
  font-size: 13.5px;
}
.yc-aside :deep(.el-menu-item.is-active) {
  background: var(--brand-soft, #edf3ff);
  color: var(--primary, #2f6bff);
  font-weight: 600;
  box-shadow: inset 3px 0 0 var(--primary, #2f6bff);
}
.yc-aside :deep(.el-sub-menu .el-menu-item) {
  font-size: 13px;
  min-width: auto;
}
.yc-layout :deep(.el-main) {
  /* 统一内容区留白：之前是 0，导致列表页筛选项贴侧栏、右上角按钮被裁切 */
  padding: 16px 20px 24px;
  min-width: 0;
  overflow-x: hidden;
  background: var(--bg);
  overflow-y: auto;
}
.yc-user-drop {
  flex: none;
  margin-left: 8px;
}
.yc-user:focus-visible {
  outline: 2px solid var(--primary, #4f46e5);
  outline-offset: 2px;
  border-radius: 8px;
}
.yc-user {
  display: flex;
  align-items: center;
  gap: 8px;
  color: rgba(255, 255, 255, 0.88);
  cursor: pointer;
  outline: none;
  padding: 4px 6px;
  border-radius: 8px;
  transition: background-color 0.2s;
}
.yc-user:hover {
  background: rgba(255, 255, 255, 0.12);
}
.yc-avatar {
  flex: none;
  background: var(--brand);
  color: #fff;
}
.yc-avatar-fallback {
  font-size: 13px;
  line-height: 1;
}
.yc-username {
  max-width: 140px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.yc-caret {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.5);
  line-height: 1;
}
.yc-profile-row {
  display: flex;
  justify-content: space-between;
  padding: 6px 0;
  font-size: 14px;
}
.yc-profile-k {
  color: #909399;
}
.yc-profile-v {
  color: #303133;
}

/* 移动端顶栏更紧凑 */
@media (max-width: 767px) {
  .yc-header {
    padding: 0 8px;
  }
  .yc-header-title {
    font-size: 14px;
  }
}

/* ===== 侧栏宽度变量驱动 + 图标态（2026-12-11）===== */
.yc-aside {
  width: var(--sidebar-w, 224px) !important;
  transition: width 0.18s ease;
  overflow: hidden;
}
.yc-logo-img { width: 32px; height: 32px; border-radius: 8px; object-fit: cover; flex: none; }
.yc-logo-text { min-width: 0; overflow: hidden; }
.yc-logo-text b, .yc-logo-text small { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; display: block; }

/* 1024–1200：侧栏收窄，文字仍显示但更紧 */
@media (max-width: 1200px) {
  .yc-logo { padding: 0 12px; }
  .yc-logo-text small { display: none; }
}

/* ≤1024：图标态——只留图标，hover 展开 */
@media (max-width: 1024px) {
  .yc-aside { width: 64px !important; }
  .yc-aside:hover { width: 224px !important; box-shadow: 4px 0 18px rgba(0,0,0,.18); }
  .yc-aside .yc-logo-text { display: none; }
  .yc-aside:hover .yc-logo-text { display: block; }
  .yc-aside :deep(.el-menu-item span),
  .yc-aside :deep(.el-sub-menu__title span),
  .yc-aside :deep(.el-menu-item.is-active span) { display: none !important; }
  .yc-aside:hover :deep(.el-menu-item span),
  .yc-aside:hover :deep(.el-sub-menu__title span) { display: inline; }
  .yc-aside :deep(.el-menu-item),
  .yc-aside :deep(.el-sub-menu__title) { padding-left: 20px !important; justify-content: center; }
  .yc-aside:hover :deep(.el-menu-item),
  .yc-aside:hover :deep(.el-sub-menu__title) { justify-content: flex-start; padding-left: 14px !important; }
}

/* ≤768：完全隐藏侧栏（走抽屉） */
@media (max-width: 768px) {
  .yc-aside { display: none; }
}


/* 图标态：整列裁切，文字自然溢出被隐藏（比 display:none 更可靠，兼容 Element Plus 内部结构） */
@media (max-width: 1024px) {
  .yc-aside { overflow: hidden; }
  .yc-aside :deep(.el-menu) { width: 64px !important; overflow: hidden; }
  .yc-aside :deep(.el-menu-item),
  .yc-aside :deep(.el-sub-menu__title) {
    width: 64px !important;
    max-width: 64px !important;
    overflow: hidden !important;
    white-space: nowrap !important;
    padding-left: 20px !important;
    padding-right: 0 !important;
  }
  .yc-aside:hover :deep(.el-menu),
  .yc-aside:hover :deep(.el-menu-item),
  .yc-aside:hover :deep(.el-sub-menu__title) {
    width: 224px !important;
    max-width: none !important;
    padding-left: 14px !important;
  }
}


/* ===== UI-D 定稿配套：浅色壳内的文字与控件配色 ===== */
.yc-logo-text b { color: var(--ink, #111827); font-weight: 700; }
.yc-logo-text small { color: var(--muted, #8b93a1); }
.yc-logo-mark { background: var(--primary, #4f46e5) !important; }

.yc-crumb :deep(.el-breadcrumb__inner),
.yc-crumb :deep(.el-breadcrumb__separator) { color: var(--muted, #8b93a1) !important; }
.yc-crumb :deep(.el-breadcrumb__item:last-child .el-breadcrumb__inner) {
  color: var(--ink, #111827) !important; font-weight: 600;
}

.yc-header :deep(.el-input__wrapper) { background: #f4f5f7; box-shadow: none; }
.yc-header :deep(.el-input__inner) { color: var(--ink-2, #4b5563); }
.yc-header :deep(.el-button) { color: var(--ink-2, #4b5563); }

/* 侧栏菜单选中态：主色浅底 + 主色文字（UI-D 的彩色方块观感） */
.yc-aside :deep(.el-menu-item.is-active) {
  background: var(--primary-soft, #eef0ff) !important;
  color: var(--primary, #4f46e5) !important;
  font-weight: 600;
  border-radius: 8px;
  margin: 0 8px;
}
.yc-aside :deep(.el-menu-item) { border-radius: 8px; margin: 1px 8px; }
.yc-aside :deep(.el-sub-menu__title) { border-radius: 8px; margin: 1px 8px; }


/* 图标态：彻底不显示文字（用 visibility 而非 overflow，兼容 Element Plus 结构） */
@media (max-width: 1024px) {
  .yc-aside:not(:hover) :deep(.el-menu-item span),
  .yc-aside:not(:hover) :deep(.el-sub-menu__title span) {
    visibility: hidden !important;
    display: inline-block !important;
    width: 0 !important;
    overflow: hidden !important;
  }
}


/* 移动端底部 TabBar 占位，避免内容被遮挡 */
@media (max-width: 768px) {
  .yc-layout :deep(.el-main),
  .yc-layout :deep(.el-container > .el-container) {
    padding-bottom: calc(56px + env(safe-area-inset-bottom, 0px));
  }
}
</style>

<style>
/* 抽屉内菜单底色跟随浅色方案（非 scoped，作用于 teleport 到 body 的抽屉） */
.yc-drawer .el-drawer__body {
  padding: 0;
  background: linear-gradient(180deg, #0b1424 0%, #101c33 100%);
  --el-menu-bg-color: transparent;
  --el-menu-text-color: rgba(226, 236, 255, 0.74);
  --el-menu-active-color: #7dd3fc;
  --el-menu-hover-bg-color: rgba(255, 255, 255, 0.06);
}

/* 铃铛徽标与消息面板 */
.yc-bell-count {
  position: absolute;
  top: 2px;
  right: 0;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: 8px;
  background: var(--danger);
  color: #fff;
  font-size: 10px;
  font-weight: 600;
  line-height: 16px;
  text-align: center;
}
.msg-panel {
  margin: -6px -4px;
}
.msg-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 10px 10px;
  border-bottom: 1px solid var(--line-2);
  font-size: 13px;
  font-weight: 600;
  color: var(--ink);
}
.msg-head em {
  font-style: normal;
  font-weight: 400;
  color: var(--danger);
  font-size: 12px;
}
.msg-head a {
  font-size: 12px;
  font-weight: 400;
  color: var(--brand);
  cursor: pointer;
}
.msg-list {
  list-style: none;
  margin: 0;
  padding: 4px;
  max-height: 360px;
  overflow-y: auto;
}
.msg-list li {
  padding: 9px 10px;
  border-radius: 8px;
  cursor: pointer;
}
.msg-list li:hover {
  background: #f5f8ff;
}
.msg-list li.unread .msg-title::before {
  content: '';
  display: inline-block;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--danger);
  margin-right: 6px;
  vertical-align: middle;
}
.msg-title {
  font-size: 13px;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.msg-meta {
  font-size: 12px;
  color: var(--muted);
  margin-top: 2px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.msg-time {
  font-size: 11px;
  color: #a8b3c4;
  margin-top: 3px;
}
.msg-empty {
  text-align: center;
  color: var(--muted);
  font-size: 12.5px;
  padding: 24px 0 !important;
  cursor: default !important;
}
</style>

<style scoped>
.yc-tags {
  display: flex;
  gap: 6px;
  padding: 8px 18px 0;
  overflow-x: auto;
  background: var(--bg, #f4f7fb);
  flex-shrink: 0;
}
.yc-tag {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border: 1px solid var(--line, #e7ecf4);
  background: #fff;
  color: #475569;
  border-radius: 6px 6px 0 0;
  padding: 5px 10px;
  font-size: 12px;
  cursor: pointer;
  white-space: nowrap;
}
.yc-tag.is-active {
  color: var(--brand, #4F46E5);
  border-color: var(--brand, #4F46E5);
  background: #fff;
  font-weight: 600;
}
.yc-tag-x {
  font-size: 13px;
  line-height: 1;
  opacity: 0.6;
  padding: 0 2px;
}
.yc-tag-x:hover { opacity: 1; }
</style>
