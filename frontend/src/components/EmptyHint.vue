<template>
  <div class="empty-hint">
    <div class="ico">{{ icon }}</div>
    <div class="title">{{ title }}</div>
    <div class="desc" v-if="desc">{{ desc }}</div>
    <el-button v-if="actionText" type="primary" link @click="$emit('action')">{{ actionText }}</el-button>
  </div>
</template>

<script setup lang="ts">
withDefaults(
  defineProps<{
    /** 标题：说清楚"没有的是什么" */
    title: string
    /** 说明：告诉用户下一步可以做什么 */
    desc?: string
    /** 操作按钮文案，不填则不显示 */
    actionText?: string
  }>(),
  { desc: '', actionText: '' }
)

defineEmits<{ action: [] }>()

const icon = '□'
</script>

<style scoped>
.empty-hint {
  padding: 34px 16px;
  text-align: center;
}
.ico {
  width: 46px;
  height: 46px;
  margin: 0 auto 12px;
  border-radius: 12px;
  display: grid;
  place-items: center;
  font-size: 20px;
  color: #b6c2d4;
  background: #f2f5fa;
  border: 1px dashed #d9e2ef;
}
.title {
  font-size: 14px;
  color: var(--ink-2);
  margin-bottom: 4px;
}
.desc {
  font-size: 12.5px;
  color: var(--muted);
  margin-bottom: 10px;
}
</style>
