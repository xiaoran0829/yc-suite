import { reactive } from 'vue'

/**
 * 全局请求指示器（请求 loading 反馈）。
 *
 * 解决的问题：巡检发现 24 次按钮「点了没反应」，大半是请求很快/数据没变看不出反馈。
 *
 * 设计：
 *  - 计数器统计在途请求，任意一个在跑就算「忙」；
 *  - 300ms 后才显示（快请求不闪）；
 *  - 顶部细进度条，不遮挡内容、不改变布局；
 *  - 只读不写，任何页面都能用，不用逐个页面接 loading。
 */
export const httpState = reactive({
  pending: 0,
  visible: false,
  failed: false
})

let timer: number | undefined

export function beginRequest() {
  httpState.pending += 1
  if (timer) window.clearTimeout(timer)
  timer = window.setTimeout(() => {
    if (httpState.pending > 0) {
      httpState.visible = true
    }
  }, 300)
}

export function endRequest(failed = false) {
  httpState.pending = Math.max(0, httpState.pending - 1)
  if (failed) httpState.failed = true
  if (httpState.pending === 0) {
    if (timer) window.clearTimeout(timer)
    timer = undefined
    // 留一点尾巴，避免一闪而过
    window.setTimeout(() => {
      httpState.visible = false
      window.setTimeout(() => {
        httpState.failed = false
      }, 400)
    }, 120)
  }
}
