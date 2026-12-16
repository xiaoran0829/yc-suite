<script setup lang="ts">
/**
 * ListSearchBar —— 列表页统一搜索区。
 *
 * 解决三个反复出现的问题：
 *   1. 条件一多就占两三行，把表格挤到看不见；
 *   2. 有的页面回车能查、有的不能；
 *   3. 「重置」被写成清空所有字段，把部门/日期这类默认条件也清掉了。
 *
 * 用法：默认插槽放高频条件（建议 ≤3 个），#advanced 放次要条件。
 */
const props = withDefaults(
  defineProps<{
    /** 已生效的筛选条件数（折叠时显示角标，避免"有条件在生效但看不见"） */
    activeCount?: number
    /** 高级区是否默认展开 */
    defaultExpanded?: boolean
    loading?: boolean
  }>(),
  { activeCount: 0, defaultExpanded: false, loading: false }
)

const emit = defineEmits<{
  (e: 'search'): void
  (e: 'reset'): void
}>()

const expanded = defineModel<boolean>('expanded', { default: false })
if (props.defaultExpanded) expanded.value = true

function onKeydown(e: KeyboardEvent) {
  // Enter 提交查询；Esc 不处理，避免误清条件
  if (e.key === 'Enter') {
    e.preventDefault()
    emit('search')
  }
}
</script>

<template>
  <div class="list-search" @keydown="onKeydown">
    <el-form :inline="true" class="row" @submit.prevent>
      <slot />
      <el-form-item class="ops">
        <el-button type="primary" :loading="loading" @click="emit('search')">查询</el-button>
        <el-button @click="emit('reset')">重置</el-button>
        <el-button v-if="$slots.advanced" text type="primary" @click="expanded = !expanded">
          {{ expanded ? '收起筛选' : '更多筛选' }}
          <el-badge v-if="!expanded && activeCount > 0" :value="activeCount" class="badge" />
        </el-button>
      </el-form-item>
    </el-form>
    <el-form v-if="$slots.advanced" v-show="expanded" :inline="true" class="row row-advanced" @submit.prevent>
      <slot name="advanced" />
    </el-form>
  </div>
</template>

<style scoped>
.list-search {
  background: var(--panel, #fff);
  border: 1px solid var(--line, #e7ecf4);
  border-radius: 10px;
  padding: 12px 14px 0;
  margin-bottom: 12px;
}
.row {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
}
.row-advanced {
  border-top: 1px dashed var(--line, #e7ecf4);
  margin-top: 2px;
  padding-top: 10px;
}
.ops {
  margin-left: auto;
}
.badge {
  margin-left: 4px;
}
@media (max-width: 767px) {
  .row :deep(.el-form-item) {
    width: 100%;
    margin-right: 0;
  }
  .ops {
    margin-left: 0;
  }
  .ops :deep(.el-form-item__content) {
    gap: 8px;
  }
}
</style>
