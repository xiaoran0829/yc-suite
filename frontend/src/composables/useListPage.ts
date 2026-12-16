import { reactive, ref, shallowRef, toRaw, type Ref } from 'vue'

/** 列表接口的分页返回结构（各业务 api 统一是这个形状） */
export interface PageResult<T> {
  rows: T[]
  total: number
}

export interface UseListPageOptions<Q extends object, T> {
  /** 初始查询条件（重置时回到这个值） */
  initialQuery: () => Q
  /** 取数函数；signal 用于取消上一个请求 */
  fetcher: (params: Q & { pageNum: number; pageSize: number }, signal?: AbortSignal) => Promise<PageResult<T>>
  defaultPageSize?: number
  /** 是否挂载后立即加载，默认 true */
  immediate?: boolean
  /** 取回后统一处理（如补齐展示字段） */
  transform?: (rows: T[]) => T[]
}

/**
 * 列表页统一状态（搜索 / 分页 / 加载 / 错误 / 竞态）。
 *
 * <p>为什么要有这个：14 个 OA 页面各自维护一套 loading/page/total 和 load()，
 * 结果同类问题反复出现——重置不回第一页、快速连点只显示最后一次但旧的请求还在跑、
 * 删除当前页最后一条后停在空白页、请求失败后查询条件被清掉。</p>
 *
 * <p>竞态处理用 AbortController：新请求发出时 abort 上一个，
 * 避免「先发的请求后回来，把先返回的结果覆盖掉」这种经典错乱。</p>
 */
export function useListPage<Q extends object, T>(options: UseListPageOptions<Q, T>) {
  const query = reactive(options.initialQuery()) as Q
  // 泛型下 ref 会被 UnwrapRef 改写，这里显式锁成 Ref<T[]>
  const rows = ref([]) as Ref<T[]>
  const total = ref(0)
  const pageNum = ref(1)
  const pageSize = ref(options.defaultPageSize ?? 20)
  const loading = ref(false)
  const error = shallowRef<unknown>()
  let controller: AbortController | undefined

  async function load() {
    controller?.abort()
    controller = new AbortController()
    loading.value = true
    error.value = undefined
    try {
      const result = await options.fetcher(
        { ...(toRaw(query) as Q), pageNum: pageNum.value, pageSize: pageSize.value },
        controller.signal
      )
      rows.value = options.transform ? options.transform(result.rows) : result.rows
      total.value = result.total
    } catch (e) {
      // 主动取消不算错误，不要弹提示
      if ((e as DOMException)?.name === 'AbortError') return
      error.value = e
    } finally {
      loading.value = false
    }
  }

  /** 查询：回到第一页 */
  async function search() {
    pageNum.value = 1
    await load()
  }

  /** 重置：条件回初始值 + 回第一页 */
  async function reset() {
    Object.assign(query as object, options.initialQuery())
    pageNum.value = 1
    await load()
  }

  function onPageChange(p: number) {
    pageNum.value = p
    load()
  }

  function onSizeChange(s: number) {
    pageSize.value = s
    pageNum.value = 1
    load()
  }

  /**
   * 删除一条后刷新：如果删的是当前页最后一条且不是第一页，自动回退一页。
   * 不处理的话用户会看到「暂无数据」还以为数据库空了。
   */
  async function reloadAfterDelete(deletedCount = 1) {
    if (rows.value.length <= deletedCount && pageNum.value > 1) {
      pageNum.value -= 1
    }
    await load()
  }

  return {
    query,
    rows,
    total,
    pageNum,
    pageSize,
    loading,
    error,
    load,
    search,
    reset,
    onPageChange,
    onSizeChange,
    reloadAfterDelete
  }
}
