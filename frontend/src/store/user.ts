import { defineStore } from 'pinia'
import { get, post } from '@/api/request'

/**
 * 登录用户状态。
 *
 * token 存 localStorage，刷新页面不丢；登出时清干净。
 */
export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('yc_token') || '',
    refreshToken: localStorage.getItem('yc_refresh_token') || '',
    userId: 0,
    nickname: '',
    username: '',
    avatar: '',
    permissions: [] as string[]
  }),
  getters: {
    isLogin: (state) => !!state.token
  },
  actions: {
    async login(username: string, password: string) {
      const data = await post<{
        accessToken: string
        refreshToken?: string
        userId: number
        nickname: string
      }>('/auth/login', { username, password })
      this.token = data.accessToken
      this.refreshToken = data.refreshToken || ''
      this.userId = data.userId
      this.nickname = data.nickname
      this.username = username
      localStorage.setItem('yc_token', data.accessToken)
      if (data.refreshToken) localStorage.setItem('yc_refresh_token', data.refreshToken)
    },
    /**
     * 登出。
     *
     * 先通知服务端把当前 access token 拉黑、refresh 作废，再清本地。
     * 只清本地的话，token 在过期前（默认 2 小时）依然能被别人拿去用 ——
     * 同事离职、公共电脑上点退出，都属于这种情况。
     * 服务端调用失败也要清本地，不能把用户卡在已登录状态。
     */
    async logout() {
      const accessToken = this.token
      const refreshToken = this.refreshToken
      this.clearLocal()
      if (!accessToken) return
      try {
        await post('/auth/logout', { refreshToken })
      } catch {
        // 网络异常/已过期都忽略：本地已清，服务端 token 会自然过期
      }
    },
    /** 只清本地状态（401 拦截器用，避免递归调接口） */
    clearLocal() {
      this.token = ''
      this.refreshToken = ''
      this.userId = 0
      this.nickname = ''
      this.username = ''
      this.avatar = ''
      localStorage.removeItem('yc_token')
      localStorage.removeItem('yc_refresh_token')
    },
    /**
     * 拉取当前用户权限码（/auth/permissions）。
     *
     * 这个集合之前永远是空数组 —— 页面上 hasPermi 实际不可用，
     * 所有按钮对所有人显示，只靠后端 403 兜底。
     */
    async loadPermissions() {
      try {
        const data = await get<{ admin: boolean; permissions: string[] }>('/auth/permissions')
        this.permissions = data?.admin ? ['*:*:*'] : (data?.permissions || [])
      } catch {
        this.permissions = []
      }
    },
    hasPermi(perm: string) {
      // 超管通配，其余精确匹配
      return this.permissions.includes('*:*:*') || this.permissions.includes(perm)
    },
    /** 权限集合尚未加载时（首次进入）不拦截，避免页面闪一下空按钮 */
    can(perm: string) {
      if (!this.permissions.length) return true
      return this.hasPermi(perm)
    }
  }
})
