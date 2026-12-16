<template>
  <el-dialog
    :model-value="pref.dialogVisible.value"
    title="列设置"
    width="440px"
    @update:model-value="(v: any) => (pref.dialogVisible.value = v)"
  >
    <p class="hint">勾选要显示的列，上下调整顺序。设置会跟着你的账号保存。</p>
    <ul class="col-list">
      <li v-for="(s, i) in pref.state.value" :key="s.prop">
        <el-checkbox
          :model-value="s.visible"
          @update:model-value="(v: any) => pref.toggle(s.prop, !!v)"
        >{{ pref.labelOf(s.prop) }}</el-checkbox>
        <span class="ops">
          <el-button link :disabled="i === 0" @click="pref.move(s.prop, -1)">↑</el-button>
          <el-button link :disabled="i === pref.state.value.length - 1" @click="pref.move(s.prop, 1)">↓</el-button>
        </span>
      </li>
    </ul>
    <template #footer>
      <el-button @click="pref.reset()">恢复默认</el-button>
      <el-button type="primary" @click="pref.dialogVisible.value = false">完成</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
defineProps<{ pref: any }>()
</script>

<style scoped>
.hint { font-size: 12.5px; color: var(--muted); margin: 0 0 12px; }
.col-list { list-style: none; margin: 0; padding: 0; max-height: 380px; overflow-y: auto; }
.col-list li { display: flex; align-items: center; justify-content: space-between; padding: 6px 8px; border-radius: 8px; }
.col-list li:hover { background: #f5f8ff; }
.ops { display: flex; gap: 0; }
</style>
