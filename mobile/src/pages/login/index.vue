<template>
  <view class="login">
    <view class="login-brand">
      <view class="login-logo">慧淞科技</view>
      <view class="login-title">{{ sysName || '慧淞信息技术一体化企业管理系统 V1.0' }}</view>
      <view class="login-sub">移动审批中心</view>
    </view>

    <view class="login-form">
      <view class="login-field">
        <text class="login-label">账号</text>
        <input
          class="login-input"
          v-model="username"
          type="text"
          placeholder="请输入账号"
          :disabled="loading"
          confirm-type="next"
        />
      </view>
      <view class="login-field">
        <text class="login-label">密码</text>
        <input
          class="login-input"
          v-model="password"
          password
          placeholder="请输入密码"
          :disabled="loading"
          confirm-type="done"
          @confirm="submit"
        />
      </view>

      <button class="login-btn" type="primary" :loading="loading" :disabled="loading" @click="submit">
        登 录
      </button>
    </view>

    <!-- 联调提示：BASE_URL 可在 uni storage 覆盖（见 api/request.js） -->
    <view class="login-tip">接口地址：{{ baseUrl }}</view>
  </view>
</template>

<script>
import { post, setAuth, getBaseUrl, hasToken } from '@/api/request'
import systemsCfg from '@/config/systems.json'

export default {
  data() {
    return {
      username: '',
      password: '',
      loading: false,
      baseUrl: getBaseUrl(),
      sysKey: '',
      sysName: ''
    }
  },
  onLoad(options) {
    // 多系统入口：由门户页带 sys=<key> 进来
    const key = (options && options.sys) || ''
    const sys = (systemsCfg.systems || []).find((s) => s.key === key)
    if (sys) {
      this.sysKey = sys.key
      this.sysName = sys.shortName || sys.name
      if (sys.entryUrl) uni.setStorageSync('yc_base_url', sys.entryUrl)
    }
    // 已有登录态直接进主页，避免重复登录
    if (hasToken()) {
      this.goHome()
    }
  },
  methods: {
    goHome() {
      // 待办是 tabBar 页，用 switchTab
      uni.switchTab({ url: '/pages/approval/todo' })
    },
    async submit() {
      const username = (this.username || '').trim()
      const password = this.password || ''
      if (!username || !password) {
        uni.showToast({ title: '请输入账号和密码', icon: 'none' })
        return
      }
      this.loading = true
      try {
        const data = await post('/auth/login', { username, password })
        setAuth(data || {})
        uni.showToast({ title: '登录成功', icon: 'success' })
        setTimeout(() => this.goHome(), 400)
      } catch (e) {
        // 提示已由 request 统一弹出（账号或密码错误 / 登录已过期）
      } finally {
        this.loading = false
      }
    }
  }
}
</script>

<style scoped>
.login {
  min-height: 100vh;
  background: #fff;
  padding: 0 60rpx;
  box-sizing: border-box;
}
.login-brand {
  padding: 160rpx 0 100rpx;
  text-align: center;
}
.login-logo {
  width: 140rpx;
  height: 140rpx;
  line-height: 140rpx;
  margin: 0 auto 36rpx;
  border-radius: 32rpx;
  background: #2b6cb0;
  color: #fff;
  font-size: 48rpx;
  font-weight: 600;
  letter-spacing: 2rpx;
}
.login-title {
  font-size: 34rpx;
  color: #1a202c;
  font-weight: 600;
}
.login-sub {
  margin-top: 14rpx;
  font-size: 26rpx;
  color: #999;
}
.login-form {
  margin-top: 40rpx;
}
.login-field {
  display: flex;
  align-items: center;
  border-bottom: 1rpx solid #eee;
  padding: 26rpx 0;
}
.login-label {
  width: 120rpx;
  font-size: 28rpx;
  color: #333;
}
.login-input {
  flex: 1;
  font-size: 28rpx;
  color: #222;
}
.login-btn {
  margin-top: 70rpx;
  background: #2b6cb0;
  border-radius: 44rpx;
  font-size: 32rpx;
}
.login-tip {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 40rpx;
  text-align: center;
  font-size: 22rpx;
  color: #bbb;
  padding: 0 40rpx;
  word-break: break-all;
}
</style>
