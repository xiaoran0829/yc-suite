import axios, { type AxiosInstance, type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'
import { beginRequest, endRequest } from '@/utils/httpIndicator'
import router from '@/router'

/**
 * 统一请求封装。
 *
 * 后端约定：
 *  - 业务结果走 `body.code`（成功=200）；归属越权等业务失败仍为 **HTTP 200 + body.code**（读→404/动作→403）。
 *  - 真状态码用于**协议级**错误：400 参数、401 未登录、403 功能越权、404 路由不存在、405 方法不符、**500 服务端异常**。
 * 两条线都要兼容：HTTP 2xx 看 `body.code`；非 2xx 进 error 分支，按 `status` 提示（401 仍踢回登录页）。
 */
const service: AxiosInstance = axios.create({
  baseURL: '/api/v1',
  timeout: 15000
})

service.interceptors.request.use((config) => {
  beginRequest()
  const userStore = useUserStore()
  if (userStore.token) {
    config.headers.Authorization = `Bearer ${userStore.token}`
  }
  return config
})

service.interceptors.response.use(
  (response) => {
    endRequest(false)
    // 文件流（导出）直接返回原始数据，不按业务 envelope 解析
    if (response.config.responseType === 'blob') {
      return response.data as never
    }
    const res = response.data
    if (res.code !== 200) {
      ElMessage.error(res.msg || '请求失败')
      if (res.code === 401) {
        useUserStore().clearLocal()
        router.push('/login')
      }
      return Promise.reject(new Error(res.msg || '请求失败'))
    }
    // 成功：拆包返回内层 data（各调用点均按“已拆包”约定使用：res.rows/res.total、data.accessToken…）
    return res.data
  },
  (error) => {
    endRequest(true)
    const resp = error?.response
    if (resp) {
      // 非 2xx：服务端真状态码。body 仍可能是统一 R（{code,msg}），优先用其 msg
      const body = resp.data || {}
      const msg = body.msg || (resp.status >= 500 ? '服务异常，请稍后重试' : '请求失败')
      ElMessage.error(msg)
      // 401（未登录/登录过期）：只清本地，不再回调 /auth/logout，否则会 401 递归
      if (resp.status === 401 || body.code === 401) {
        useUserStore().clearLocal()
        router.push('/login')
      }
      return Promise.reject(new Error(msg))
    }
    // 无响应：网络层错误，超时单独提示，别和业务错误混一起
    const msg = error?.code === 'ECONNABORTED' ? '请求超时，请稍后重试' : '网络异常'
    ElMessage.error(msg)
    return Promise.reject(error)
  }
)

/**
 * 文件下载：后端返回文件流时用它。失败时后端仍回 JSON（{code,msg}），这里兜底提示。
 */
export async function download(url: string, params?: Record<string, unknown>, fallbackName = 'export.csv') {
  const blob = (await service.get(url, { params, responseType: 'blob' })) as unknown as Blob
  if (blob instanceof Blob && blob.type.includes('json')) {
    const text = await blob.text()
    let msg = '导出失败'
    try {
      msg = JSON.parse(text)?.msg || msg
    } catch {
      /* 非 JSON 就用默认文案 */
    }
    ElMessage.error(msg)
    return
  }
  const link = document.createElement('a')
  const href = URL.createObjectURL(blob)
  link.href = href
  link.download = fallbackName
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(href)
}

// 响应拦截器已把 AxiosResponse 拆包成 data；axios 1.20 的返回类型是条件类型，
// 无法自动收敛成 T，这里统一显式断言（TS 层面无法表达“拦截器已改包”）。
export function get<T>(url: string, params?: object): Promise<T> {
  return service.get(url, { params }) as unknown as Promise<T>
}

export function post<T>(url: string, data?: object, config?: AxiosRequestConfig): Promise<T> {
  return service.post(url, data, config) as unknown as Promise<T>
}

export function put<T>(url: string, data?: object): Promise<T> {
  return service.put(url, data) as unknown as Promise<T>
}

export function del<T>(url: string): Promise<T> {
  return service.delete(url) as unknown as Promise<T>
}

export default service
