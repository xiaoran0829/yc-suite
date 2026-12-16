<script setup lang="ts">
/**
 * 按钮级权限门（按权限码显示/隐藏）。
 *
 * 用法：
 *   <PermissionGate code="oa:notice:add">
 *     <el-button type="primary" @click="openCreate">新增公告</el-button>
 *   </PermissionGate>
 *
 * 说明：
 * - 权限码来自后端 /auth/permissions（与 @PreAuthorize 同源），不在前端写死角色名。
 * - 权限集合加载完成前（permissions 为空）默认放行，避免页面闪一下空按钮；
 *   后端 @PreAuthorize 仍是最终安全边界，前端隐藏只是减少误操作入口。
 */
import { computed } from 'vue'
import { useUserStore } from '@/store/user'

const props = defineProps<{ code: string; mode?: 'hide' | 'disable' }>()
const userStore = useUserStore()

const allowed = computed(() => {
  if (!userStore.permissions.length) return true
  return userStore.hasPermi(props.code)
})
</script>

<template>
  <slot v-if="allowed" />
  <template v-else-if="mode === 'disable'">
    <slot :disabled="true" />
  </template>
</template>
