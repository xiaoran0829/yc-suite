<template>
  <div class="page">
    <div class="toolbar">
      <el-button @click="load">刷新</el-button>
      <span class="hint">菜单权限树（只读）：以库中 yc_sys_menu 为准，改动走迁移脚本。</span>
    </div>

    <el-table
      :data="rows"
      v-loading="loading"
      row-key="id"
      border
      default-expand-all
      :tree-props="{ children: 'children' }"
      style="width: 100%"
    >
      <el-table-column prop="menuName" label="菜单名称" min-width="200" />
      <el-table-column label="类型" width="90">
        <template #default="{ row }">
          <el-tag :type="typeTag(row.menuType)">{{ typeText(row.menuType) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="perms" label="权限标识" min-width="200" show-overflow-tooltip />
      <el-table-column prop="path" label="路由地址" min-width="160" show-overflow-tooltip />
      <el-table-column prop="component" label="组件路径" min-width="180" show-overflow-tooltip />
      <el-table-column label="可见" width="80">
        <template #default="{ row }">{{ row.visible === 1 ? '是' : '否' }}</template>
      </el-table-column>
      <el-table-column prop="sort" label="排序" width="80" />
    </el-table>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { menuTree, type MenuNode } from '@/api/system'

const loading = ref(false)
const rows = ref<MenuNode[]>([])

async function load() {
  loading.value = true
  try {
    rows.value = await menuTree()
  } finally {
    loading.value = false
  }
}

function typeText(t?: string) {
  return t === 'M' ? '目录' : t === 'C' ? '菜单' : t === 'F' ? '按钮' : '-'
}
function typeTag(t?: string) {
  return t === 'M' ? 'warning' : t === 'C' ? 'primary' : 'info'
}

onMounted(load)
</script>

<style scoped>
.page {
  background: #fff;
  padding: 16px;
}
.toolbar {
  margin-bottom: 12px;
  display: flex;
  align-items: center;
  gap: 12px;
}
.hint {
  color: #999;
  font-size: 12px;
}
</style>
