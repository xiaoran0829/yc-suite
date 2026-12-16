<template>
  <div class="nav2">
    <!-- 一级：图标栏（工作台 + 后端菜单树顶级分组） -->
    <div class="nav-rail" role="tablist" aria-label="一级应用">
      <button
        type="button"
        role="tab"
        class="rail-item"
        :class="{ 'is-active': activeGroupId === 'workbench' }"
        :aria-selected="activeGroupId === 'workbench'"
        title="工作台"
        @click="goWorkbench"
      >
        <AppIcon name="menu" class="mi" />
        <span class="rail-label">工作台</span>
      </button>
      <button
        v-for="g in groups"
        :key="g.id"
        type="button"
        role="tab"
        class="rail-item"
        :class="{ 'is-active': activeGroupId === g.id }"
        :aria-selected="activeGroupId === g.id"
        :title="g.menuName"
        @click="selectGroup(g.id)"
      >
        <AppIcon :name="g.icon" class="mi" />
        <span class="rail-label">{{ g.menuName }}</span>
      </button>
    </div>

    <!-- 二级：当前一级分组的子菜单 -->
    <div class="nav-panel" role="tabpanel">
      <template v-if="activeGroup">
        <div class="panel-title">{{ activeGroup.menuName }}</div>
        <button
          v-for="c in activeGroup.children"
          :key="c.id"
          type="button"
          class="panel-item"
          :class="{ 'is-active': route.path === c.fullPath }"
          @click="goItem(c)"
        >
          <span class="panel-item-name">{{ c.menuName }}</span>
          <el-badge
            v-if="c.fullPath === '/wf/todo' && todoCount > 0"
            :value="todoCount"
            :max="99"
            class="menu-badge"
          />
        </button>
      </template>
      <template v-else>
        <div class="panel-title">工作台</div>
        <div class="panel-tip">从左侧选择应用</div>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from '@/components/AppIcon.vue'
import { pageTodo } from '@/api/workflow'
import { myMenus } from '@/api/system'

const route = useRoute()
const router = useRouter()
const emit = defineEmits<{ (e: 'select', index: string): void }>()

const todoCount = ref(0)
/** 当前选中的一级分组：'workbench' 或菜单分组 id */
const activeGroupId = ref<number | string>('workbench')
const GROUP_KEY = 'yc_nav_group'

interface MenuItemNode {
  id: number | string
  parentId?: number | string | null
  menuName: string
  path?: string
  component?: string
  menuType?: string
  visible?: number
  sort?: number
  children?: MenuItemNode[]
  fullPath?: string
}

interface GroupNode {
  id: number | string
  menuName: string
  icon: string
  children: MenuItemNode[]
}

const groups = ref<GroupNode[]>([])

/** 顶级菜单名 → 图标（AppIcon 的 name） */
const ICON_OF: Record<string, string> = {
  办公协同: 'notice',
  协同办公: 'notice',
  审批中心: 'todo',
  客户管理: 'customer',
  合同管理: 'contract',
  生产制造: 'workorder',
  进销存: 'material',
  财务管理: 'money',
  支付中心: 'contract',
  平台管理: 'role',
  系统管理: 'user',
  政企管理: 'approve'
}

const activeGroup = computed<GroupNode | null>(() => {
  if (activeGroupId.value === 'workbench') return null
  return groups.value.find((g) => g.id === activeGroupId.value) || groups.value[0] || null
})

/** 拼完整路由路径：父 '/oa' + 子 'notice' → '/oa/notice' */
function joinPath(base: string, p?: string) {
  if (!p) return base
  if (p.startsWith('/')) return p
  return (base.replace(/\/+$/, '') + '/' + p).replace(/\/+/g, '/')
}

async function loadTodo() {
  try {
    const res: any = await pageTodo({ pageNum: 1, pageSize: 1 })
    todoCount.value = res?.total || 0
  } catch {
    todoCount.value = 0
  }
}

/**
 * 从后端菜单树生成两级导航：顶级菜单 = 一级图标栏分组，子菜单 = 二级面板。
 * 只保留前端路由真实存在的菜单项，避免点进去空白。
 */
async function loadMenus() {
  try {
    const tree = (await myMenus()) as any as MenuItemNode[]
    const validPaths = new Set(router.getRoutes().map((r) => r.path))

    const walk = (nodes: MenuItemNode[], base: string): MenuItemNode[] => {
      const out: MenuItemNode[] = []
      for (const n of nodes || []) {
        const full = joinPath(base, n.path)
        if (n.menuType === 'M' && Array.isArray(n.children) && n.children.length) {
          const children = walk(n.children, full)
          if (children.length) out.push({ ...n, fullPath: full, children })
        } else if (n.menuType === 'C' || (n.path && validPaths.has(full))) {
          if (validPaths.has(full)) out.push({ ...n, fullPath: full })
        }
      }
      return out
    }

    const treeWithBase = walk(tree, '')
    groups.value = treeWithBase
      .filter((n) => n.children && n.children.length)
      .map((n) => ({
        id: n.id,
        menuName: n.menuName,
        icon: ICON_OF[n.menuName] || 'menu',
        children: n.children || []
      }))
    syncActiveGroup()
  } catch {
    groups.value = []
  }
}

function syncActiveGroup() {
  if (route.path === '/desktop') {
    activeGroupId.value = 'workbench'
    return
  }
  const hit = groups.value.find((g) => g.children.some((c) => c.fullPath === route.path))
  if (hit) {
    activeGroupId.value = hit.id
    return
  }
  // 当前路径不在任何分组（例如工作台或未知路径）：保留已选分组；若分组不存在则回落到第一个
  if (!groups.value.some((g) => g.id === activeGroupId.value)) {
    activeGroupId.value = groups.value.length ? groups.value[0].id : 'workbench'
  }
}

function selectGroup(id: number | string) {
  activeGroupId.value = id
  try {
    localStorage.setItem(GROUP_KEY, String(id))
  } catch {
    /* ignore */
  }
}

function goWorkbench() {
  selectGroup('workbench')
  emit('select', '/desktop')
  router.push('/desktop')
}

function goItem(c: MenuItemNode) {
  if (!c.fullPath) return
  emit('select', c.fullPath)
  router.push(c.fullPath)
}

function reload() {
  loadMenus()
  loadTodo()
}

onMounted(() => {
  try {
    const raw = localStorage.getItem(GROUP_KEY)
    if (raw) activeGroupId.value = raw === 'workbench' ? 'workbench' : raw
  } catch {
    /* ignore */
  }
  loadMenus()
  loadTodo()
  // 应用市场装/卸、菜单配置变更后广播 → 侧栏重新拉菜单
  window.addEventListener('yc:apps-changed', reload)
  window.addEventListener('yc:menus-changed', reload)
})

watch(() => route.path, syncActiveGroup)

onUnmounted(() => {
  window.removeEventListener('yc:apps-changed', reload)
  window.removeEventListener('yc:menus-changed', reload)
})
</script>

<style scoped>
.nav2 {
  display: flex;
  flex: 1;
  min-height: 0;
  min-width: 0;
}
.nav-rail {
  width: 56px;
  flex: none;
  overflow-y: auto;
  padding: 8px 0;
  border-right: 1px solid var(--line, #eef1f5);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
}
.rail-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
  width: 48px;
  padding: 7px 2px;
  border: 0;
  background: transparent;
  border-radius: 8px;
  color: #4b5563;
  cursor: pointer;
  font-size: 10px;
  line-height: 1.1;
}
.rail-item:hover { background: #f3f5f8; }
.rail-item.is-active {
  background: #eef2ff;
  color: var(--primary, #4f46e5);
  font-weight: 600;
}
.mi {
  width: 16px;
  height: 16px;
  flex: none;
  opacity: 0.72;
}
.rail-item.is-active .mi { opacity: 1; }
.rail-label {
  max-width: 46px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.nav-panel {
  flex: 1;
  min-width: 0;
  overflow-y: auto;
  padding: 10px 8px 16px;
}
.panel-title {
  font-size: 12px;
  color: #8b93a1;
  padding: 4px 8px 8px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.panel-item {
  display: flex;
  align-items: center;
  width: 100%;
  border: 0;
  background: transparent;
  text-align: left;
  padding: 8px 10px;
  border-radius: 8px;
  font-size: 13px;
  color: #4b5563;
  cursor: pointer;
  gap: 6px;
}
.panel-item:hover { background: #f3f5f8; }
.panel-item.is-active {
  background: #eef2ff;
  color: var(--primary, #4f46e5);
  font-weight: 600;
}
.panel-item-name {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.menu-badge { margin-left: auto; }
:deep(.menu-badge .el-badge__content) { border: none; }
.panel-tip {
  color: #94a3b8;
  font-size: 12px;
  padding: 4px 8px;
}
</style>
