<script setup lang="ts" generic="T extends Record<string, any>">
/**
 * ProTable —— OA 列表页统一外壳。
 *
 * 只负责三件事，其他一律不碰（不做请求、不放搜索表单、不管弹窗）：
 *   1. 三种状态分开：加载中 / 无数据 / 加载失败（失败给重试按钮）
 *   2. 移动端自动卡片化：<768 不再把 8 列表格硬塞进手机
 *   3. 空态文案分得清「还没有数据」和「查不到结果」
 *
 * 桌面端列仍用 el-table-column 写在默认插槽里，迁移成本低；
 * 移动端卡片按 columns 渲染，字段顺序由 card 角色决定。
 */
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { cardRoleOf, cellText, type ProColumn } from './table-width'

const props = withDefaults(
  defineProps<{
    rows: T[]
    columns: ProColumn<T>[]
    /** 行主键字段 */
    rowKey?: string
    loading?: boolean
    error?: unknown
    /** 空态文案：区分「没有数据」与「查不到」 */
    emptyText?: string
    /** auto=按屏宽自动切换；table/card=强制 */
    mobileMode?: 'auto' | 'table' | 'card'
    /** 卡片主操作区宽度足够时可显示两个按钮 */
    maxCardActions?: number
    /** 整行/整卡可点（例如打开详情） */
    clickable?: boolean
    /** 树形表格默认全部展开 */
    defaultExpandAll?: boolean
    /** 表格合计行（透传给 el-table） */
    showSummary?: boolean
    summaryMethod?: (param: any) => any[]
    /** 表格最大高度（透传给 el-table，报表页用） */
    maxHeight?: string | number
  }>(),
  {
    rowKey: 'id',
    loading: false,
    emptyText: '暂无数据',
    mobileMode: 'auto',
    maxCardActions: 2,
    clickable: false,
    defaultExpandAll: false,
    showSummary: false
  }
)

const emit = defineEmits<{ (e: 'retry'): void; (e: 'rowClick', row: T): void; (e: 'selectionChange', rows: T[]): void }>()

const tableRef = ref<any>(null)

/** 屏宽监听（只关心 768 这一个断点） */
const isNarrow = ref(false)
let mql: MediaQueryList | undefined
function syncNarrow(e?: MediaQueryListEvent) {
  isNarrow.value = e ? e.matches : !!mql?.matches
}
onMounted(() => {
  if (typeof window === 'undefined' || !window.matchMedia) return
  mql = window.matchMedia('(max-width: 767px)')
  syncNarrow()
  mql.addEventListener('change', syncNarrow)
})
onBeforeUnmount(() => mql?.removeEventListener('change', syncNarrow))

const showCard = computed(() => {
  if (props.mobileMode === 'card') return true
  if (props.mobileMode === 'table') return false
  return isNarrow.value
})

const titleCol = computed(() => props.columns.find((c) => cardRoleOf(c) === 'title') ?? props.columns[0])
const statusCol = computed(() => props.columns.find((c) => cardRoleOf(c) === 'status'))
const summaryCols = computed(() => props.columns.filter((c) => cardRoleOf(c) === 'summary').slice(0, 3))
const metaCols = computed(() => props.columns.filter((c) => cardRoleOf(c) === 'meta').slice(0, 2))

defineExpose({
  /** 清空桌面端表格勾选（移动端卡片勾选由父组件自己的选中数组控制） */
  clearSelection: () => tableRef.value?.clearSelection?.()
})

const hasError = computed(() => !!props.error)
const isEmpty = computed(() => !props.loading && !hasError.value && props.rows.length === 0)
</script>

<template>
  <div class="pro-table">
    <!-- 加载失败：给原因和重试，不要让用户以为"没数据" -->
    <div v-if="hasError" class="state state-error">
      <el-icon class="state-icon"><WarningFilled /></el-icon>
      <p class="state-title">列表加载失败</p>
      <p class="state-desc">{{ typeof error === 'string' ? error : (error as Error)?.message || '网络异常或服务不可用' }}</p>
      <el-button type="primary" plain @click="emit('retry')">重试</el-button>
    </div>

    <template v-else>
      <!-- 移动端：卡片 -->
      <div v-if="showCard" v-loading="loading" class="cards">
        <div v-for="row in rows" :key="String((row as any)[rowKey])" class="card" :class="{ clickable }" @click="emit('rowClick', row)">
          <div class="card-head">
            <span class="card-title">{{ cellText(titleCol, row) }}</span>
            <span v-if="statusCol" class="card-status">{{ cellText(statusCol, row) }}</span>
          </div>
          <div v-if="summaryCols.length" class="card-summary">
            <span v-for="c in summaryCols" :key="String(c.key)" class="card-field">
              <em>{{ c.label }}</em>{{ cellText(c, row) }}
            </span>
          </div>
          <div v-if="metaCols.length" class="card-meta">
            <span v-for="c in metaCols" :key="String(c.key)">{{ cellText(c, row) }}</span>
          </div>
          <div v-if="$slots.actions" class="card-actions">
            <slot name="actions" :row="row" />
          </div>
        </div>
        <div v-if="isEmpty" class="state state-empty">
          <el-icon class="state-icon"><Files /></el-icon>
          <p class="state-title">{{ emptyText }}</p>
        </div>
      </div>

      <!-- 桌面端：表格 -->
      <template v-else>
        <el-table
          ref="tableRef"
          v-loading="loading"
          :data="rows"
          :row-key="rowKey"
          :default-expand-all="defaultExpandAll"
          :show-summary="showSummary"
          :summary-method="summaryMethod"
          :max-height="maxHeight"
          border
          style="width: 100%"
          :class="{ clickable }"
          @row-click="(row: T) => emit('rowClick', row)"
          @selection-change="(val: T[]) => emit('selectionChange', val)"
        >
          <slot />
          <template #empty>
            <div class="state state-empty">
              <el-icon class="state-icon"><Files /></el-icon>
              <p class="state-title">{{ emptyText }}</p>
            </div>
          </template>
        </el-table>
      </template>
    </template>
  </div>
</template>

<style scoped>
.pro-table {
  width: 100%;
}
/* 统一表头/行高/hover：42 个列表页不再各写各的密度 */
.pro-table :deep(.el-table th.el-table__cell) {
  background: var(--panel-2, #f8fafd);
  color: var(--ink-2, #43536b);
  font-weight: 600;
  font-size: 13px;
}
.pro-table :deep(.el-table td.el-table__cell) {
  padding: 10px 0;
  color: var(--ink, #16233a);
}
.pro-table :deep(.el-table__row:hover > td.el-table__cell) {
  background: var(--panel-2, #f8fafd);
}
.pro-table :deep(.el-table__row) {
  transition: background 0.12s;
}
.state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 36px 16px;
  color: var(--muted, #5b6b82);
}
.state-icon {
  font-size: 28px;
  opacity: 0.5;
}
.state-title {
  margin: 0;
  font-size: 14px;
  color: var(--ink-2, #43536b);
}
.state-desc {
  margin: 0 0 8px;
  font-size: 12px;
  opacity: 0.8;
  text-align: center;
}
.clickable :deep(.el-table__row),
.card.clickable {
  cursor: pointer;
}
.cards {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.card {
  background: var(--panel, #fff);
  border: 1px solid var(--line, #e7ecf4);
  border-radius: 10px;
  padding: 12px 14px;
}
.card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
}
.card-title {
  font-weight: 600;
  color: var(--ink, #16233a);
  font-size: 15px;
  line-height: 1.4;
  word-break: break-all;
}
.card-status {
  flex: none;
  font-size: 12px;
  color: var(--ink-2, #43536b);
}
.card-summary {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 14px;
  margin-top: 8px;
}
.card-field {
  font-size: 13px;
  color: var(--ink-2, #43536b);
}
.card-field em {
  font-style: normal;
  color: var(--muted, #5b6b82);
  margin-right: 4px;
  font-size: 12px;
}
.card-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 8px;
  font-size: 12px;
  color: var(--muted, #5b6b82);
}
.card-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px dashed var(--line, #e7ecf4);
}
</style>
