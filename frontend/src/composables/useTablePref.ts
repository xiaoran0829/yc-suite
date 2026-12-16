import { ref, watch } from 'vue'
import { get, put } from '@/api/request'

/**
 * 表格列偏好（显隐 + 顺序），存在 sys_user_pref 里，跟着账号走。
 */
export interface ColumnDef {
  prop: string
  label: string
  defaultVisible?: boolean
}

export interface ColumnState {
  prop: string
  visible: boolean
}

export function useTablePref(key: string, defaults: ColumnDef[]) {
  const prefKey = 'table:' + key
  const state = ref<ColumnState[]>(
    defaults.map((d) => ({ prop: d.prop, visible: d.defaultVisible !== false }))
  )
  const loaded = ref(false)
  const dialogVisible = ref(false)

  async function load() {
    try {
      const res: any = await get('/sys/prefs/' + prefKey)
      const raw = res?.value
      if (raw) {
        const saved: ColumnState[] = JSON.parse(raw)
        const known = new Set(defaults.map((d) => d.prop))
        const merged = saved.filter((s) => known.has(s.prop))
        for (const d of defaults) {
          if (!merged.some((m) => m.prop === d.prop)) {
            merged.push({ prop: d.prop, visible: d.defaultVisible !== false })
          }
        }
        state.value = merged
      }
    } catch {
      // 读不到就用默认
    } finally {
      loaded.value = true
    }
  }

  async function save() {
    try {
      await put<void>('/sys/prefs/' + prefKey, { value: JSON.stringify(state.value) })
    } catch {
      // 偏好丢了不影响使用
    }
  }

  let timer: number | undefined
  watch(
    state,
    () => {
      if (!loaded.value) return
      window.clearTimeout(timer)
      timer = window.setTimeout(save, 600)
    },
    { deep: true }
  )

  function visible(prop: string) {
    const row = state.value.find((s) => s.prop === prop)
    return row ? row.visible : true
  }

  function toggle(prop: string, v: boolean) {
    const row = state.value.find((s) => s.prop === prop)
    if (row) {
      row.visible = v
    } else {
      state.value.push({ prop, visible: v })
    }
    save()
  }

  function move(prop: string, dir: number) {
    const i = state.value.findIndex((s) => s.prop === prop)
    const j = i + dir
    if (i < 0 || j < 0 || j >= state.value.length) return
    const arr = state.value.slice()
    const tmp = arr[i]
    arr[i] = arr[j]
    arr[j] = tmp
    state.value = arr
    save()
  }

  function reset() {
    state.value = defaults.map((d) => ({ prop: d.prop, visible: d.defaultVisible !== false }))
    save()
  }

  function labelOf(prop: string) {
    const d = defaults.find((x) => x.prop === prop)
    return d ? d.label : prop
  }

  return {
    state,
    dialogVisible,
    load,
    save,
    visible,
    toggle,
    move,
    reset,
    labelOf,
    open() {
      dialogVisible.value = true
    }
  }
}
