/// <reference types="vite/client" />

/**
 * 自定义环境变量（Vite `import.meta.env`）。
 *
 * - `VITE_WF_USE_MOCK`：流程设计器接口是否走本地 mock。
 *   缺省 `true`（后端未就绪）；联调时在 `.env.local` 里设 `VITE_WF_USE_MOCK=false` 切真接口。
 */
interface ImportMetaEnv {
  readonly VITE_WF_USE_MOCK?: string
}
