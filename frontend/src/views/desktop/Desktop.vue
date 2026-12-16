<template>
  <div class="yc-desktop">
  <div class="desktop-wrap">
    <div class="desktop-main">
    <!-- 顶部：问候 + 搜索 -->
    <header class="hero">
      <div class="hello">
        <h1>{{ greeting }}{{ userName ? '，' + userName : '' }}</h1>
        <div class="hello-badges">
          <span class="hb">UID {{ userStore.userId || '-' }}</span>
          <span class="hb">{{ userStore.username || 'admin' }}</span>
        </div>
      </div>
      <div class="hero-right">
        <div class="clock">{{ clock }}</div>
        <div class="hero-date">{{ dateText }} · {{ weekText }}</div>
        <el-input
          v-model="keyword"
          class="search"
          placeholder="筛选应用"
          clearable
        />
      </div>
    </header>

    <!-- 最近使用：最近访问优先于全量宫格 -->
    <section v-if="recent.length && !keyword.trim()" class="group recent">
      <h2 class="group-title">最近使用 <em>{{ recent.length }}</em></h2>
      <div class="recent-row">
        <button v-for="app in recent" :key="'r-' + app.key" class="recent-chip" @click="open(app)">
          <AppIcon :name="app.iconKey" :style="{ color: app.color }" />
          <span>{{ app.name }}</span>
        </button>
      </div>
    </section>

    <!-- 指标卡 -->
    <section class="stats">
      <div class="stat" @click="go('/wf/todo')">
        <div class="stat-top"><AppIcon name="todo" class="stat-ico" /><span class="stat-k">待办审批</span></div>
        <b class="stat-v">{{ stat.todo }}</b>
        <span class="stat-sub">待我处理</span>
      </div>
      <div class="stat" @click="go('/oa/apply')">
        <div class="stat-top"><AppIcon name="apply" class="stat-ico" /><span class="stat-k">我发起的</span></div>
        <b class="stat-v">{{ stat.apply }}</b>
        <span class="stat-sub">审批单</span>
      </div>
      <div class="stat" @click="go('/oa/notice')">
        <div class="stat-top"><AppIcon name="notice" class="stat-ico" /><span class="stat-k">公告通知</span></div>
        <b class="stat-v">{{ stat.notice }}</b>
        <span class="stat-sub">已发布</span>
      </div>
    </section>

    <!-- 经营概览（今日 vs 昨日）：单一聚合接口 -->
    <section v-if="!keyword.trim()" class="overview" aria-label="经营概览">
      <h2 class="group-title">经营概览 <em>今日 vs 昨日</em></h2>
      <div class="kpi-grid">
        <button v-for="c in overviewCards" :key="c.key" type="button" class="kpi-card" @click="go(c.link)">
          <span class="kpi-k">{{ c.label }}</span>
          <b class="kpi-v">{{ kpiValue(c.today, c.unit) }}</b>
          <span class="kpi-line">
            <span :class="['kpi-diff', c.diff > 0 ? 'up' : c.diff < 0 ? 'down' : '']">
              {{ c.diff > 0 ? '▲' : c.diff < 0 ? '▼' : '—' }} {{ kpiValue(Math.abs(c.diff), c.unit) }}
            </span>
            <span class="kpi-y">昨日 {{ kpiValue(c.yesterday, c.unit) }}</span>
          </span>
        </button>
      </div>
    </section>

    <!-- 搜索态：平铺结果 -->
    <section v-if="keyword.trim()" class="group">
      <h2 class="group-title">搜索结果 <em>{{ matched.length }}</em></h2>
      <div class="grid">
        <div v-for="app in matched" :key="app.key" class="app" @click="open(app)">
          <div class="app-ico" :style="{ background: grad(app.color) }">
            <AppIcon :name="app.iconKey" class="app-ico-svg" />
          </div>
          <div class="app-meta">
            <div class="app-name">{{ app.name }}</div>
            <div class="app-desc">{{ app.desc }}</div>
          </div>
          <span v-if="badge(app)" class="dot">{{ badge(app) }}</span>
        </div>
      </div>
      <p v-if="!matched.length" class="empty">没有匹配的应用</p>
    </section>

    <!-- 正常态：分组 + 可拖拽 -->
    <template v-else>
      <section v-for="g in visibleGroups" :key="g" class="group">
        <h2 class="group-title">{{ g }} <em>{{ ordered[g]?.length || 0 }}</em></h2>
        <draggable
          v-if="ordered[g]?.length"
          v-model="ordered[g]"
          item-key="key"
          class="grid"
          ghost-class="ghost"
          :animation="160"
          group="apps"
          :force-fallback="true"
          :fallback-on-body="true"
          :fallback-tolerance="4"
          :delay="180"
          :delay-on-touch-only="true"
          :scroll="true"
          :scroll-sensitivity="60"
          :scroll-speed="12"
          :bubble-scroll="true"
          @change="(e) => onDragChange(e, g)"
        >
          <template #item="{ element: app }">
            <div class="app" @click="open(app)">
              <div class="app-ico" :style="{ background: grad(app.color) }">
                <AppIcon :name="app.iconKey" class="app-ico-svg" />
              </div>
              <div class="app-meta">
                <div class="app-name">{{ app.name }}</div>
                <div class="app-desc">{{ app.desc }}</div>
              </div>
              <span v-if="badge(app)" class="dot">{{ badge(app) }}</span>
            </div>
          </template>
        </draggable>
        <p v-else class="empty">暂无</p>
      </section>
    </template>
    </div>

    <!-- 右栏：工作台信息栏 -->
    <aside class="desktop-side">
      <section class="side-card">
        <header class="side-head">
          <span>我的待办</span>
          <a @click="go('/wf/todo')">全部</a>
        </header>
        <ul class="side-list">
          <li v-for="t in todoList" :key="t.id" @click="go('/wf/todo')">
            <span class="si-title">{{ t.title }}</span>
            <span class="si-meta">{{ t.nodeName || bizName(t.bizType) }}<i v-if="t.startTime"> · {{ shortTime(t.startTime) }}</i></span>
          </li>
          <li v-if="!todoList.length" class="si-empty">暂无待办，喝口水</li>
        </ul>
      </section>

      <section class="side-card">
        <header class="side-head">
          <span>最新公告</span>
          <a @click="go('/oa/notice')">全部</a>
        </header>
        <ul class="side-list">
          <li v-for="n in noticeList" :key="n.id" @click="go('/oa/notice')">
            <span class="si-title">{{ n.title }}</span>
            <span class="si-meta">{{ (n.publishTime || n.createTime || '').slice(0, 10) }}</span>
          </li>
          <li v-if="!noticeList.length" class="si-empty">暂无公告</li>
        </ul>
      </section>
    </aside>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import draggable from 'vuedraggable'
import { get, put } from '@/api/request'
import { useUserStore } from '@/store/user'
import { APPS, GROUP_ORDER, type AppGroup, type DesktopApp } from './apps'
import { myApps } from '@/api/app'
import AppIcon from '@/components/AppIcon.vue'

const router = useRouter()
const userStore = useUserStore()

const todoList = ref<any[]>([])
const noticeList = ref<any[]>([])

/** 右栏数据：待办前 5 条 + 公告前 3 条（接口失败就空态，不打扰） */
async function loadSide() {
  try {
    const r: any = await get('/wf/tasks/todo', { pageNum: 1, pageSize: 5 })
    todoList.value = r?.rows || []
  } catch {
    todoList.value = []
  }
  try {
    const r: any = await get('/oa/notices', { pageNum: 1, pageSize: 3, status: 1 })
    noticeList.value = r?.rows || []
  } catch {
    noticeList.value = []
  }
}
const BIZ_TEXT: Record<string, string> = { oa_apply: 'OA 申请', contract: '合同', purchase: '采购' }
function bizName(t?: string) {
  return (t && BIZ_TEXT[t]) || '审批'
}
function shortTime(v?: string) {
  return (v || '').slice(5, 16)
}

const keyword = ref('')
const clock = ref('')
const now = ref(new Date())
const stat = reactive<{ todo: number | string; apply: number | string; notice: number | string }>({
  todo: 0,
  apply: 0,
  notice: 0
})

/* ---------- 经营概览（今日 vs 昨日）：单一聚合接口 /dashboard/overview ---------- */
interface OverviewCard { key: string; label: string; unit: string; link: string; today: number; yesterday: number; diff: number }
const overviewCards = ref<OverviewCard[]>([])
async function loadOverview() {
  try {
    const r: any = await get('/dashboard/overview')
    overviewCards.value = r?.cards || []
  } catch {
    overviewCards.value = []
  }
}
function kpiValue(v: number | undefined, unit: string) {
  const n = Number(v || 0)
  if (unit === '元' && Math.abs(n) >= 10000) return (n / 10000).toFixed(2) + '万'
  return n.toLocaleString()
}

/**
 * 工作台应用列表：来自后端「应用库」（已装应用 × 应用根节点下的可见菜单）。
 *
 * 之前这里是前端写死的 13 个常量，与应用市场完全脱节：
 * 客户在应用市场装了应用，工作台看不到；卸了图标还在。
 * 现在 apps.ts 只当「图标/配色/分组的样式表」，入口由后端给。
 */
const apps = ref<DesktopApp[]>([])

function joinPath(base?: string | null, p?: string) {
  if (!p) return base || ''
  if (p.startsWith('/')) return p
  return (base ? base.replace(/\/+$/, '') : '') + '/' + p
}

const CAT_GROUP: Record<string, AppGroup> = {
  office: '协同办公',
  biz: '业务流程',
  ops: '数据与管理',
  sys: '数据与管理'
}

/** 后端返回 → 工作台图标（一个应用下的每个可见菜单都是一个入口） */
function toDesktopApps(list: any[]): DesktopApp[] {
  const out: DesktopApp[] = []
  for (const app of list || []) {
    const group: AppGroup = CAT_GROUP[app.category] || '业务流程'
    if (app.appType === 'EXTERNAL' || !app.menus?.length) {
      // 外部应用或还没配菜单的应用：整块当一个入口
      if (app.entryUrl) {
        out.push({
          key: app.appKey,
          name: app.appName,
          desc: app.appDesc || '外部系统',
          icon: '◻',
          color: app.color || '#4E7BFF',
          group: '外部系统',
          url: app.entryUrl,
          open: 'blank'
        })
      }
      continue
    }
    for (const m of app.menus) {
      const fullPath = joinPath(app.basePath, m.path)
      // 用前端样式表补图标与配色；对不上就用应用自己的
      const style = APPS.find((a) => a.path === fullPath)
      out.push({
        key: fullPath || String(m.id),
        name: m.name,
        desc: style?.desc || app.appDesc || '',
        icon: style?.icon || '◻',
        iconKey: style?.iconKey,
        color: style?.color || app.color || '#4E7BFF',
        group: style?.group || group,
        path: fullPath,
        badge: style?.badge
      })
    }
  }
  return out
}

async function loadApps() {
  try {
    apps.value = toDesktopApps((await myApps()) as any[])
  } catch {
    // 接口不可用时退回本地样式表，至少不让工作台空白
    apps.value = APPS.slice()
  }
  buildOrder()
}

/** 当前用户可用应用数（受菜单权限过滤后） */
const visibleAppCount = computed(() => apps.value.filter((a) => isAllowed(a)).length)

/** 每个分组的应用顺序（可拖拽 + 本地持久化） */
const ordered = reactive<Record<AppGroup, DesktopApp[]>>({
  协同办公: [],
  业务流程: [],
  数据与管理: [],
  外部系统: []
})

/** 只显示有应用的分组：没有应用时不渲染空标题（之前会出现「外部系统 0」） */
const visibleGroups = computed(() => GROUP_ORDER.filter((g) => (ordered[g]?.length || 0) > 0))

const groupKey = computed(() => 'yc_desktop_group_' + (userStore.userId || 'anon'))
/** 用户把应用拖到其它分组后的归属覆盖（key -> group） */
const groupOverrides = ref<Record<string, AppGroup>>({})
let saveTimer: number | undefined
function loadGroupOverrides() {
  // 先用本地缓存立刻渲染（避免闪一下默认布局）
  try {
    groupOverrides.value = JSON.parse(localStorage.getItem(groupKey.value) || '{}')
  } catch {
    groupOverrides.value = {}
  }
  // 再从服务端取权威值：换电脑/换浏览器也能带回自己的排布
  get('/sys/prefs/desktop:layout')
    .then((res: any) => {
      const raw = res?.value
      if (raw) {
        const saved = JSON.parse(raw)
        if (saved && typeof saved === 'object') {
          groupOverrides.value = saved
          localStorage.setItem(groupKey.value, JSON.stringify(saved))
        }
      }
    })
    .catch(() => {
      // 取不到就用本地的，不影响使用
    })
}
/** 应用实际所在分组（用户拖过则以覆盖为准） */
function effGroup(app: DesktopApp): AppGroup {
  return groupOverrides.value[app.key] || app.group
}
/** 跨分组拖拽：以当前渲染结果回写归属与顺序，再重建宫格 */
function onDragChange(_e: unknown, _target: AppGroup) {
  const next: Record<string, AppGroup> = {}
  for (const g of GROUP_ORDER) {
    for (const app of ordered[g] || []) {
      if (g !== app.group) next[app.key] = g
    }
  }
  groupOverrides.value = next
  const flat = GROUP_ORDER.flatMap((g) => (ordered[g] || []).map((a) => a.key))
  try {
    localStorage.setItem(groupKey.value, JSON.stringify(next))
    // 推服务端：换设备也能恢复（600ms 防抖，拖动过程中不刷请求）
    window.clearTimeout(saveTimer)
    saveTimer = window.setTimeout(() => {
      put('/sys/prefs/desktop:layout', { value: JSON.stringify(groupOverrides.value) }).catch(() => {})
    }, 600)
    localStorage.setItem(orderKey.value, JSON.stringify(flat))
  } catch {
    /* 配额满则忽略 */
  }
  buildOrder()
}
const orderKey = computed(() => `yc_desktop_order_${userStore.userId || 'anon'}`)

const recentKey = computed(() => `yc_desktop_recent_${userStore.userId || 'anon'}`)
/** 最近使用（最多 6 个，localStorage 按用户隔离） */
const recent = ref<DesktopApp[]>([])
function loadRecent() {
  let keys: string[] = []
  try {
    keys = JSON.parse(localStorage.getItem(recentKey.value) || '[]')
  } catch {
    keys = []
  }
  recent.value = keys.map((k) => apps.value.find((a) => a.key === k)).filter(Boolean) as DesktopApp[]
}
function pushRecent(app: DesktopApp) {
  const keys = [app.key, ...recent.value.map((a) => a.key).filter((k) => k !== app.key)].slice(0, 6)
  try {
    localStorage.setItem(recentKey.value, JSON.stringify(keys))
  } catch {
    /* 配额满则忽略 */
  }
  loadRecent()
}

/**
 * 后端可见菜单（/system/menus/mine）→ 过滤桌面注册表。
 * 目的：菜单里没授给他的应用，工作台不出现。
 * 接口不可用或返回空时退化为全量展示，不阻塞使用。
 */
const allowedPaths = ref<string[] | null>(null)
async function loadAllowedMenus() {
  try {
    const nodes = await get<any[]>('/system/menus/mine')
    const paths: string[] = []
    // 菜单 path 可能是相对父目录的（/oa + notice），必须拼成绝对路径再比对
    const walk = (list: any[], prefix = '') => {
      for (const n of list || []) {
        const p = n && n.path ? String(n.path) : ''
        const full = p ? (p.startsWith('/') ? p : (prefix ? prefix + '/' + p : p)) : prefix
        if (p) paths.push(full)
        if (n && n.children && n.children.length) walk(n.children, full)
      }
    }
    walk(nodes)
    allowedPaths.value = paths.length ? paths : null
  } catch {
    allowedPaths.value = null
  }
}
// 菜单权限回来后重建分组顺序（否则过滤发生在数据到达之前，等于没过滤）
watch(allowedPaths, () => buildOrder())
// 最近使用变化时也要重排（不影响宫格，但保持状态一致）
watch(recent, () => {})

function isAllowed(app: DesktopApp) {
  if (!allowedPaths.value) return true
  if (!app.path) return true
  return allowedPaths.value.includes(app.path)
}

function buildOrder() {
  const saved: string[] = JSON.parse(localStorage.getItem(orderKey.value) || '[]')
  for (const g of GROUP_ORDER) {
    const list = apps.value.filter((a) => effGroup(a) === g && isAllowed(a))
    // 按已保存顺序重排，新应用追加到末尾
    list.sort((a, b) => {
      const ia = saved.indexOf(a.key)
      const ib = saved.indexOf(b.key)
      return (ia < 0 ? 999 : ia) - (ib < 0 ? 999 : ib)
    })
    ordered[g] = list
  }
}

const matched = computed(() => {
  const k = keyword.value.trim().toLowerCase()
  if (!k) return []
  return apps.value.filter(
    (a) => a.name.toLowerCase().includes(k) || (a.desc || '').toLowerCase().includes(k) || a.group.includes(k)
  )
})

const userName = computed(() => userStore.nickname || userStore.username || '')
const greeting = computed(() => {
  const h = now.value.getHours()
  if (h < 6) return '凌晨好'
  if (h < 9) return '早上好'
  if (h < 12) return '上午好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  if (h < 22) return '晚上好'
  return '夜深了'
})
const weekText = computed(() => '星期' + '日一二三四五六'[now.value.getDay()])
const dateText = computed(
  () => `${now.value.getFullYear()}年${now.value.getMonth() + 1}月${now.value.getDate()}日`
)

function tick() {
  now.value = new Date()
  const d = now.value
  const p = (n: number) => String(n).padStart(2, '0')
  clock.value = `${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}

/** 同色系渐变底（左上亮、右下深），白图标放上去有对比 */
function grad(hex: string) {
  const r = parseInt(hex.slice(1, 3), 16)
  const g = parseInt(hex.slice(3, 5), 16)
  const b = parseInt(hex.slice(5, 7), 16)
  const light = (v: number) => Math.min(255, Math.round(v + (255 - v) * 0.32))
  return `linear-gradient(140deg, rgb(${light(r)},${light(g)},${light(b)}) 0%, rgb(${r},${g},${b}) 100%)`
}

/** 颜色的 12% 透明底 */
function tint(hex: string) {
  const r = parseInt(hex.slice(1, 3), 16)
  const g = parseInt(hex.slice(3, 5), 16)
  const b = parseInt(hex.slice(5, 7), 16)
  return `rgba(${r},${g},${b},.12)`
}

function badge(app: DesktopApp) {
  const v = app.badge === 'todo' ? stat.todo : app.badge === 'apply' ? stat.apply : app.badge === 'notice' ? stat.notice : ''
  return typeof v === 'number' && v > 0 ? v : ''
}

function go(path?: string) {
  if (path) router.push(path)
}

function open(app: DesktopApp) {
  pushRecent(app)
  if (app.url) {
    if (app.open === 'blank') window.open(app.url, '_blank', 'noopener')
    else window.location.href = app.url
    return
  }
  go(app.path)
}

async function loadStats() {
  // 未登录（原型预览）不发请求，避免刷错误提示
  if (!userStore.token) return
  const safe = async (fn: () => Promise<unknown>, key: 'todo' | 'apply' | 'notice') => {
    try {
      const res: any = await fn()
      const n = typeof res?.total === 'number' ? res.total : Array.isArray(res) ? res.length : Array.isArray(res?.rows) ? res.rows.length : '—'
      stat[key] = n
    } catch {
      stat[key] = '—'
    }
  }
  await Promise.all([
    safe(() => get('/wf/tasks/todo', { pageNum: 1, pageSize: 1 }), 'todo'),
    safe(() => get('/oa/applies', { pageNum: 1, pageSize: 1 }), 'apply'),
    safe(() => get('/oa/notices', { pageNum: 1, pageSize: 1 }), 'notice')
  ])
}

let timer: number | undefined
onMounted(() => {
  loadOverview()
  loadRecent()
  loadGroupOverrides()
  loadAllowedMenus()
  loadSide()
  // 应用库从后端拉；拉回来后再排分组（否则先排的是空列表）
  loadApps()
  tick()
  timer = window.setInterval(tick, 1000)
  loadStats()
})
onBeforeUnmount(() => {
  if (timer) window.clearInterval(timer)
})

// 拖拽后保存顺序
watch(
  ordered,
  () => {
    const flat = GROUP_ORDER.flatMap((g) => (ordered[g] || []).map((a) => a.key))
    localStorage.setItem(orderKey.value, JSON.stringify(flat))
  },
  { deep: true }
)
</script>

<style scoped>
.yc-desktop {
  padding: 8px 4px 40px;
}
.hero {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  padding: 6px 4px 16px;
  flex-wrap: wrap;
}
.hello h1 {
  font-size: 20px;
  font-weight: 600;
  color: #1f2937;
  margin: 0 0 6px;
}
.hello p {
  margin: 0;
  color: #8a93a5;
  font-size: 13px;
}
.hero-right {
  display: flex;
  align-items: center;
  gap: 16px;
}
.clock {
  font-size: 15px;
  font-weight: 500;
  color: var(--muted);
  font-variant-numeric: tabular-nums;
}
.search {
  width: 240px;
}
.stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 20px;
}
.stat {
  background: #fff;
  border: 1px solid #e8ecf3;
  border-radius: 10px;
  padding: 11px 14px;
  cursor: pointer;
  transition: border-color 0.15s;
}
.stat:hover {
  border-color: var(--brand, #2f6bff);
}
.stat.hint {
  cursor: default;
  background: #f8fafc;
}
.stat-k {
  display: block;
  font-size: 12px;
  color: #8a93a5;
}
.stat-v {
  display: block;
  font-size: 22px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: #1f2937;
  line-height: 1.25;
}
.stat-v.small {
  font-size: 13px;
  font-weight: 500;
  padding-top: 6px;
}
.stat-sub {
  font-size: 12px;
  color: #a6afbf;
}
.group {
  margin-bottom: 30px;
}
.group-title {
  font-size: 14px;
  color: #5b6678;
  font-weight: 600;
  margin: 0 0 12px 4px;
}
.group-title em {
  font-style: normal;
  color: #a6afbf;
  font-weight: 400;
  margin-left: 6px;
  font-size: 12px;
}
.grid {
  display: grid;
  width: 100%;
  grid-template-columns: repeat(auto-fill, minmax(126px, 1fr));
  gap: 12px;
}
.app {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 8px;
  background: #fff;
  border: 1px solid var(--line, #e7ecf4);
  border-radius: var(--radius-card, 10px);
  padding: 16px 10px 14px;
  cursor: pointer;
  transition: border-color 0.15s;
  user-select: none;
}
.app:hover {
  border-color: var(--brand, #2f6bff);
}
.app-ico {
  width: 52px;
  height: 52px;
  border-radius: 15px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  flex: 0 0 52px;
}
.app-meta {
  min-width: 0;
}
.app-name {
  font-size: 13px;
  color: #1f2937;
  font-weight: 500;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.app-desc {
  display: none;
  font-size: 11.5px;
  color: #9aa3b2;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.dot {
  position: absolute;
  top: 10px;
  right: 12px;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 9px;
  background: #ef4444;
  color: #fff;
  font-size: 11px;
  line-height: 18px;
  text-align: center;
}
.ghost {
  opacity: 0.5;
  border-style: dashed;
}
.empty {
  color: #b4bcc9;
  font-size: 13px;
  padding: 4px 4px 12px;
}
@media (max-width: 640px) {
  .clock {
    display: none;
  }
  .search {
    width: 100%;
  }
  .hero-right {
    width: 100%;
  }
}

/* 最近使用记录 */
.recent-row {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
.recent-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 8px 14px;
  border: 1px solid var(--line);
  background: var(--panel);
  border-radius: var(--r-pill);
  color: var(--ink-2);
  font-size: 13px;
  cursor: pointer;
  transition: border-color 0.18s, color 0.18s, box-shadow 0.18s, transform 0.18s;
}
.recent-chip:hover {
  border-color: var(--brand);
  color: var(--brand);
  box-shadow: var(--sh-sm);
  transform: translateY(-1px);
}
.app-ico-svg {
  width: 24px;
  height: 24px;
  color: #fff;
  filter: drop-shadow(0 1px 1px rgba(0, 0, 0, 0.18));
}

/* 卡片 hover：描边变主题色 + 轻微抬升，不用重阴影 */
.app:hover {
  border-color: var(--brand);
  box-shadow: 0 6px 16px rgba(47, 107, 255, 0.12);
  transform: translateY(-2px);
}
/* 窄屏不再显示描述行，保证一屏看到更多应用 */
@media (max-width: 900px) {
  .stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .app-desc {
    display: none;
  }
  .grid {
    grid-template-columns: repeat(auto-fill, minmax(140px, 1fr));
    gap: 8px;
  }
  .app {
    padding: 10px;
    gap: 8px;
  }
  .app-ico {
    width: 34px;
    height: 34px;
    flex: 0 0 34px;
  }
}

/* ---------- 两栏骨架 ---------- */
.desktop-wrap {
  display: flex;
  gap: 18px;
  align-items: flex-start;
  max-width: 1680px;
  margin: 0 auto;
  padding: 14px 20px 28px;
}
.desktop-main {
  flex: 1;
  min-width: 0;
}
.desktop-side {
  width: 320px;
  flex: none;
  display: flex;
  flex-direction: column;
  gap: 14px;
}
@media (max-width: 1180px) {
  /* 右栏不再直接消失：1180 以下改为上下堆叠，待办和公告掉到主内容下方。
     原来 display:none 会让 1180px 以下的用户完全看不到待办提醒。 */
  .desktop-wrap {
    flex-direction: column;
    padding: 12px 14px 24px;
  }
  .desktop-main {
    width: 100%;
  }
  .desktop-side {
    width: 100%;
  }
}
@media (max-width: 960px) {
  .desktop-side {
    flex-direction: column;
  }
}

/* ---------- 右栏信息卡 ---------- */
.side-card {
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 1px 0 rgba(16, 26, 48, 0.03), 0 2px 10px rgba(16, 26, 48, 0.05);
  padding: 14px 14px 6px;
}
.side-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
  font-weight: 600;
  color: var(--ink);
  padding-bottom: 10px;
  border-bottom: 1px solid var(--line-2);
}
.side-head a {
  font-size: 12px;
  font-weight: 400;
  color: var(--muted);
  cursor: pointer;
}
.side-head a:hover {
  color: var(--brand);
}
.side-list {
  list-style: none;
  margin: 0;
  padding: 4px 0 0;
}
.side-list li {
  padding: 9px 6px;
  border-radius: 8px;
  cursor: pointer;
  transition: background-color 0.16s;
}
.side-list li:hover {
  background: #f5f8ff;
}
.si-title {
  display: block;
  font-size: 13px;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.si-meta {
  display: block;
  margin-top: 3px;
  font-size: 11.5px;
  color: var(--muted);
}
.si-meta i {
  font-style: normal;
}
.si-empty {
  color: var(--muted);
  font-size: 12.5px;
  text-align: center;
  padding: 18px 0 !important;
  cursor: default !important;
}
.si-empty:hover {
  background: transparent !important;
}

/* 分组标题更清瘦 */
.group-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink-2);
  margin: 0 0 10px;
}

/* 分组标题左侧竖条（层级更清楚） */
.group-title {
  position: relative;
  padding-left: 10px;
}
.group-title::before {
  content: '';
  position: absolute;
  left: 0;
  top: 50%;
  transform: translateY(-50%);
  width: 3px;
  height: 13px;
  border-radius: 2px;
  background: var(--grad-brand);
}

/* ============================================================
 * C 方案：科技感深色毛玻璃工作台
 * 只在工作台生效，其它业务页面保持浅色（表格可读性优先）
 * ============================================================ */
.yc-desktop {
  position: relative;
  min-height: 100%;
  color: #e8eefc;
  background:
    radial-gradient(900px 520px at 10% -8%, rgba(56, 189, 248, 0.3), transparent 62%),
    radial-gradient(820px 500px at 92% -4%, rgba(99, 102, 241, 0.28), transparent 64%),
    radial-gradient(700px 420px at 50% 108%, rgba(16, 185, 129, 0.14), transparent 66%),
    linear-gradient(165deg, #080e1c 0%, #0d1730 46%, #0a1226 100%);
}
/* 细网格 + 顶部渐隐，营造"科技底板" */
.yc-desktop::before {
  content: '';
  position: absolute;
  inset: 0;
  pointer-events: none;
  background-image:
    linear-gradient(rgba(120, 160, 255, 0.07) 1px, transparent 1px),
    linear-gradient(90deg, rgba(120, 160, 255, 0.07) 1px, transparent 1px);
  background-size: 46px 46px;
  -webkit-mask-image: radial-gradient(76% 62% at 50% 0%, #000 30%, transparent 100%);
  mask-image: radial-gradient(76% 62% at 50% 0%, #000 30%, transparent 100%);
}

/* 卡片统一毛玻璃 */
.app,
.stat,
.side-card,
.recent-chip {
  background: rgba(255, 255, 255, 0.055);
  border: 1px solid rgba(255, 255, 255, 0.1);
  -webkit-backdrop-filter: blur(16px) saturate(150%);
  backdrop-filter: blur(16px) saturate(150%);
  box-shadow: 0 10px 30px rgba(0, 0, 0, 0.28);
}
.app:hover,
.stat:hover {
  border-color: rgba(120, 170, 255, 0.62);
  box-shadow: 0 14px 36px rgba(56, 120, 255, 0.28);
  transform: translateY(-3px);
}
.app-name,
.stat-v,
.side-head,
.si-title {
  color: #eaf1ff;
}
.app-desc,
.stat-sub,
.si-meta,
.hello p,
.clock {
  color: rgba(178, 200, 232, 0.62);
}
.stat-k {
  color: rgba(196, 214, 240, 0.7);
}
.hello h1 {
  color: #fff;
}
.group-title {
  color: rgba(230, 240, 255, 0.92);
}
.group-title em {
  color: rgba(150, 180, 228, 0.7);
}
.group-title::before {
  background: linear-gradient(180deg, #38bdf8, #6366f1);
  box-shadow: 0 0 10px rgba(56, 189, 248, 0.8);
}
.side-head {
  border-bottom-color: rgba(255, 255, 255, 0.09);
}
.side-head a {
  color: rgba(170, 200, 240, 0.72);
}
.side-list li:hover {
  background: rgba(120, 170, 255, 0.12);
}
.si-empty {
  color: rgba(160, 185, 220, 0.5);
}
.recent-chip {
  color: #d3e2ff;
}
.recent-chip:hover {
  border-color: rgba(120, 170, 255, 0.62);
  color: #fff;
  box-shadow: 0 10px 24px rgba(56, 120, 255, 0.26);
}
/* 深色下图标阴影换成发光 */
.app-ico {
  box-shadow: 0 6px 16px rgba(0, 0, 0, 0.35), 0 0 0 1px rgba(255, 255, 255, 0.12) inset;
}
/* 空态文字别用浅色变量 */
.empty {
  color: rgba(160, 185, 220, 0.55);
}

/* 深色工作台里的输入框 */
.yc-desktop :deep(.el-input__wrapper) {
  background: rgba(255, 255, 255, 0.07);
  box-shadow: 0 0 0 1px rgba(255, 255, 255, 0.12) inset;
  border-radius: 999px;
}
.yc-desktop :deep(.el-input__inner) {
  color: #eaf1ff;
}
.yc-desktop :deep(.el-input__inner::placeholder) {
  color: rgba(170, 195, 230, 0.55);
}

/* ---------- 工作台：渐变 banner + 统计条 + 宫格 ---------- */
.hero {
  position: relative;
  border-radius: 16px;
  padding: 20px 24px !important;
  margin-bottom: 16px;
  background: linear-gradient(120deg, rgba(56, 189, 248, 0.22) 0%, rgba(99, 102, 241, 0.26) 48%, rgba(14, 165, 233, 0.16) 100%);
  border: 1px solid rgba(255, 255, 255, 0.14);
  box-shadow: 0 12px 32px rgba(8, 20, 44, 0.38);
  overflow: hidden;
}
.hero::after {
  content: '';
  position: absolute;
  right: -60px;
  top: -80px;
  width: 260px;
  height: 260px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(125, 211, 252, 0.35), transparent 66%);
}
.hero-right {
  flex-direction: column;
  align-items: flex-end !important;
  gap: 6px !important;
}
.hero-date {
  font-size: 12.5px;
  color: rgba(206, 224, 252, 0.68);
}
.hello-badges {
  display: flex;
  gap: 8px;
  margin-top: 8px;
}
.hb {
  font-size: 11.5px;
  padding: 3px 10px;
  border-radius: 999px;
  color: rgba(226, 240, 255, 0.9);
  background: rgba(255, 255, 255, 0.12);
  border: 1px solid rgba(255, 255, 255, 0.16);
}
.stat-top {
  display: flex;
  align-items: center;
  gap: 7px;
  margin-bottom: 2px;
}
.stat-ico {
  width: 15px;
  height: 15px;
  color: #7dd3fc;
}
.stat-v {
  font-size: 26px !important;
  line-height: 1.2;
}

/* ============================================================
 * UI-D 定稿：浅色工作台（2026-12-11 晚）
 * 与白色顶栏/侧栏连贯，去掉深色底与网格纹理。
 * 主色由 --primary 驱动，客户在系统设置改了自动跟随。
 * ============================================================ */
.yc-desktop {
  color: var(--ink, #111827);
  background: var(--bg, #f7f8fa);
}
.yc-desktop::before { display: none; }

/* 卡片：白底 + 细边 + 轻阴影 */
.app,
.stat,
.side-card,
.recent-chip {
  background: #fff;
  border: 1px solid var(--line, #e7e9ee);
  -webkit-backdrop-filter: none;
  backdrop-filter: none;
  box-shadow: none;
  border-radius: var(--radius-card, 12px);
}
.app:hover,
.stat:hover {
  border-color: var(--primary, #4f46e5);
  box-shadow: 0 6px 18px rgba(79, 70, 229, 0.12);
  transform: translateY(-2px);
}

.app-name, .stat-v, .side-head, .si-title { color: var(--ink, #111827); }
.app-desc, .stat-sub, .si-meta, .hello p, .clock { color: var(--muted, #8b93a1); }
.stat-k { color: var(--muted, #8b93a1); }
.hello h1 { color: var(--ink, #111827); }
.group-title { color: var(--ink, #111827); }
.group-title em { color: var(--muted, #8b93a1); }
.group-title::before {
  background: var(--primary, #4f46e5);
  box-shadow: none;
}
.side-head { border-bottom-color: var(--line, #e7e9ee); }
.side-head a { color: var(--muted, #8b93a1); }
.side-head a:hover { color: var(--primary, #4f46e5); }
.side-list li:hover { background: #f6f7f9; }
.si-empty { color: var(--muted, #8b93a1); }
.recent-chip { color: var(--ink-2, #4b5563); }
.recent-chip:hover {
  border-color: var(--primary, #4f46e5);
  color: var(--primary, #4f46e5);
  box-shadow: 0 6px 16px rgba(79, 70, 229, 0.1);
}
.app-ico { box-shadow: none; }
.empty { color: var(--muted, #8b93a1); }

/* 工作台内的输入框改浅色 */
.yc-desktop :deep(.el-input__wrapper) {
  background: #fff;
  box-shadow: 0 0 0 1px var(--line, #e7e9ee) inset;
  border-radius: 8px;
}
.yc-desktop :deep(.el-input__inner) { color: var(--ink, #111827); }
.yc-desktop :deep(.el-input__inner::placeholder) { color: var(--muted, #8b93a1); }


/* hero 区：UI-D 靛蓝渐变 + 白字（原来继承浅色导致对比不足） */
.yc-desktop .hello {
  background: linear-gradient(110deg, var(--primary, #4f46e5) 0%, #6d67f0 100%);
  border-radius: var(--radius-card, 12px);
  padding: 20px 24px;
  color: #fff;
}
.yc-desktop .hello h1 { color: #fff; }
.yc-desktop .hello p { color: rgba(255, 255, 255, 0.86); }
.yc-desktop .hello .clock { color: rgba(255, 255, 255, 0.78); }
.yc-desktop .hb {
  background: rgba(255, 255, 255, 0.18);
  color: #fff;
  border: 1px solid rgba(255, 255, 255, 0.22);
}
.yc-desktop .hello :deep(.el-input__wrapper) {
  background: rgba(255, 255, 255, 0.16);
  box-shadow: 0 0 0 1px rgba(255, 255, 255, 0.24) inset;
  border-radius: 8px;
}
.yc-desktop .hello :deep(.el-input__inner) { color: #fff; }
.yc-desktop .hello :deep(.el-input__inner::placeholder) { color: rgba(255, 255, 255, 0.7); }


/* 修正：渐变应加在 .hero（整行），不是 .hello（只包标题） */
.yc-desktop .hero {
  background: linear-gradient(110deg, var(--primary, #4f46e5) 0%, #6d67f0 100%);
  border-radius: var(--radius-card, 12px);
  padding: 20px 24px;
  color: #fff;
  align-items: center;
}
.yc-desktop .hello {
  background: transparent !important;
  padding: 0 !important;
}
.yc-desktop .hero h1 { color: #fff !important; }
.yc-desktop .hero .clock,
.yc-desktop .hero .hero-date { color: rgba(255, 255, 255, 0.82) !important; }
.yc-desktop .hero .hb {
  background: rgba(255, 255, 255, 0.18) !important;
  color: #fff !important;
  border: 1px solid rgba(255, 255, 255, 0.24) !important;
}
.yc-desktop .hero :deep(.el-input__wrapper) {
  background: rgba(255, 255, 255, 0.18) !important;
  box-shadow: 0 0 0 1px rgba(255, 255, 255, 0.26) inset !important;
}
.yc-desktop .hero :deep(.el-input__inner) { color: #fff !important; }
.yc-desktop .hero :deep(.el-input__inner::placeholder) { color: rgba(255, 255, 255, 0.72) !important; }

</style>

<style scoped>
.overview { margin-bottom: 20px; }
.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}
.kpi-card {
  text-align: left;
  background: #fff;
  border: 1px solid #e8ecf3;
  border-radius: 10px;
  padding: 12px 14px;
  cursor: pointer;
  display: flex;
  flex-direction: column;
  gap: 4px;
  transition: border-color 0.15s;
}
.kpi-card:hover { border-color: var(--brand, #2f6bff); }
.kpi-k { font-size: 12px; color: #64748b; }
.kpi-v { font-size: 22px; color: #0f172a; line-height: 1.2; }
.kpi-line { display: flex; justify-content: space-between; gap: 8px; font-size: 12px; color: #94a3b8; }
.kpi-diff.up { color: #16a34a; }
.kpi-diff.down { color: #dc2626; }
@media (max-width: 1024px) {
  .kpi-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
