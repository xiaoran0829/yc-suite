import { ref, type Ref } from 'vue'

/**
 * 延迟 loading（500ms 后才显示 loading）。
 *
 * 为什么需要：局域网接口常在 100ms 内返回，"一请求就转圈"会闪一下，反而显得卡。
 * 约定：300ms 内完成的请求不显示 loading，超过才显示。
 */
export function useDelayLoading(delay = 300) {
  const loading = ref(false)
  let timer: number | undefined

  const start = () => {
    if (timer) window.clearTimeout(timer)
    timer = window.setTimeout(() => {
      loading.value = true
    }, delay)
  }
  const end = () => {
    if (timer) window.clearTimeout(timer)
    timer = undefined
    loading.value = false
  }
  /** 包一层：await withLoading(() => api()) */
  const withLoading = async <T>(fn: () => Promise<T>): Promise<T> => {
    start()
    try {
      return await fn()
    } finally {
      end()
    }
  }

  return { loading: loading as Ref<boolean>, start, end, withLoading }
}
