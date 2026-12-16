<script setup lang="ts">
/**
 * AppDialog —— 统一弹窗。
 *
 * 规则由组件强制，不靠开发记：
 *   - 宽度只有 sm/md/lg 三档，且都带 `min(..., calc(100vw - 32px))`，手机上不会被挤出屏幕；
 *   - 默认禁止点遮罩关闭（表单填一半点外面就没了，是最常见的投诉）；
 *   - 表单有改动时，点关闭/Esc 要先确认；
 *   - 保存中不允许关闭。
 */
import { computed, watch } from 'vue'
import { useFeedback } from '@/composables/useFeedback'

const props = withDefaults(
  defineProps<{
    title: string
    size?: 'sm' | 'md' | 'lg'
    /** 表单是否有未保存改动 */
    dirty?: boolean
    /** 保存中：禁止关闭与重复提交 */
    loading?: boolean
    closeOnClickModal?: boolean
    destroyOnClose?: boolean
    /** 是否显示底部按钮区（纯查看类弹窗传 false，避免出现「取消/保存」） */
    showFooter?: boolean
  }>(),
  {
    size: 'md',
    dirty: false,
    loading: false,
    closeOnClickModal: false,
    destroyOnClose: true,
    showFooter: true
  }
)

const visible = defineModel<boolean>({ default: false })
const emit = defineEmits<{ (e: 'closed'): void; (e: 'submit'): void }>()

const fb = useFeedback()

const width = computed(
  () =>
    ({
      sm: 'min(440px, calc(100vw - 32px))',
      md: 'min(640px, calc(100vw - 32px))',
      lg: 'min(860px, calc(100vw - 32px))'
    })[props.size]
)

/** 关闭前的统一守卫：保存中 / 有改动 */
async function requestClose() {
  if (props.loading) {
    fb.warn('正在保存，请稍候')
    return
  }
  if (props.dirty) {
    try {
      await fb.confirmDanger(
        '放弃未保存的修改',
        '当前修改尚未保存，关闭后需要重新填写，已输入的内容不会保留。',
        '放弃修改'
      )
    } catch {
      return
    }
  }
  visible.value = false
}

// Esc：走同一套守卫，不能绕过
watch(visible, (v, old) => {
  if (old && !v) emit('closed')
})
</script>

<template>
  <el-dialog
    v-model="visible"
    class="app-dialog"
    :title="title"
    :width="width"
    :close-on-click-modal="closeOnClickModal"
    :close-on-press-escape="false"
    :destroy-on-close="destroyOnClose"
    :before-close="(done: () => void) => { requestClose().then(() => { if (!visible) done() }) }"
    append-to-body
  >
    <slot />
    <template v-if="showFooter" #footer>
      <slot name="footer">
        <el-button :disabled="loading" @click="requestClose">取消</el-button>
        <el-button type="primary" :loading="loading" @click="emit('submit')">
          <slot name="submitText">保存</slot>
        </el-button>
      </slot>
    </template>
  </el-dialog>
</template>

<style>
/* 统一弹窗外形：标题栏 16px 内边距 + 底部按钮右对齐。业务页面不再各写一份。 */
.el-dialog.app-dialog .el-dialog__header,
.app-dialog .el-dialog__header {
  padding: 16px 18px 10px;
  margin-right: 0;
}
.app-dialog .el-dialog__title {
  font-size: 16px;
  font-weight: 600;
  color: var(--ink, #16233a);
}
.app-dialog .el-dialog__body {
  padding: 4px 18px 16px;
}
.app-dialog .el-dialog__footer {
  padding: 10px 18px 16px;
  border-top: 1px solid var(--line, #e7ecf4);
}
</style>
