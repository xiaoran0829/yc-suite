import { ElMessage, ElMessageBox } from 'element-plus'

/**
 * 统一反馈层（消息提示 / 弹层反馈）。
 *
 * 目的：同一件事只有一种说法。
 *  - 成功 2s、失败 3s、警告 2.5s；
 *  - 破坏性操作必须写清后果，按钮文案用动词（删除/撤回/停用），不用「确定」。
 *
 * 约束（由 scripts/check-ui-rules.sh 在 CI 拦截）：
 *  - 业务页面禁止直接 import / 调用 ElMessageBox，一律走本模块；
 *  - confirmDanger 的 detail 必须说明后果（可恢复性 / 影响范围 / 数据如何处理），
 *    开发环境会对不合格文案给出告警，避免「确定要删除吗？」这类空文案回流。
 */

/** 明显缺失后果说明的文案特征（开发环境用来自检，不进生产逻辑） */
const CONSEQUENCE_HINTS = [
  '不可恢复', '无法恢复', '不能恢复', '恢复',
  '保留', '一并', '同步', '影响', '失效', '清空',
  '不再显示', '不再可用', '无法登录', '仍保留', '需要重新'
]

function lacksConsequence(detail: string): boolean {
  if (!detail || detail.length < 8) return true
  return !CONSEQUENCE_HINTS.some((h) => detail.includes(h))
}

export function useFeedback() {
  const ok = (msg: string) => ElMessage({ type: 'success', message: msg, duration: 2000 })
  const fail = (msg: string) => ElMessage({ type: 'error', message: msg, duration: 3000 })
  const warn = (msg: string) => ElMessage({ type: 'warning', message: msg, duration: 2500 })

  /**
   * 破坏性操作二次确认。
   * @param title    动作 + 对象（如「删除合同」「撤回公告」）
   * @param detail   后果说明（必须写：不可恢复 / 影响范围 / 数据如何处理）
   * @param actionText 确认按钮文案，用动词
   */
  const confirmDanger = (title: string, detail: string, actionText = '确定') => {
    if (import.meta.env.DEV) {
      if (lacksConsequence(detail)) {
        console.warn(
          `[feedback] confirmDanger 文案缺少后果说明：${title} / ${detail}\n` +
            '请补充「是否可恢复 / 影响谁 / 数据如何处理」，例如「删除后不可恢复」。'
        )
      }
      if (actionText === '确定' || actionText === '确认') {
        console.warn(`[feedback] confirmDanger 按钮文案请用动词：${title} → 当前为「${actionText}」`)
      }
    }
    return ElMessageBox.confirm(detail, title, {
      type: 'warning',
      confirmButtonText: actionText,
      cancelButtonText: '取消',
      confirmButtonClass: 'el-button--danger',
      closeOnClickModal: false,
      closeOnPressEscape: true,
      distinguishCancelAndClose: false
    })
  }

  /** 普通确认（非破坏性，如提交审批、发布流程） */
  const confirm = (title: string, detail: string, actionText = '继续') =>
    ElMessageBox.confirm(detail, title, {
      type: 'info',
      confirmButtonText: actionText,
      cancelButtonText: '取消'
    })

  /**
   * 需要一句文本输入的确认（如退回原因）。
   * 与 confirmDanger 一样收口在这里，业务页面不要自己调 ElMessageBox.prompt。
   */
  const prompt = (title: string, label: string, actionText = '确定', inputType: 'text' | 'textarea' = 'text') =>
    ElMessageBox.prompt(label, title, {
      confirmButtonText: actionText,
      cancelButtonText: '取消',
      inputType,
      inputValidator: (v: string) => (v && v.trim() ? true : '请填写后再提交')
    })

  return { ok, fail, warn, confirm, confirmDanger, prompt }
}
