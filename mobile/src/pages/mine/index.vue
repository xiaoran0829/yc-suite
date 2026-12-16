<template>
  <view class="mine">
    <view class="mine-header">
      <view class="mine-avatar">{{ avatarText }}</view>
      <view class="mine-info">
        <view class="mine-name">{{ nickname || '未登录' }}</view>
        <view class="mine-uid">用户ID：{{ userId || '-' }}</view>
      </view>
    </view>

    <view class="mine-group">
      <view class="mine-cell">
        <text class="mine-cell__label">待办审批</text>
        <text class="mine-cell__value" @click="goTodo">进入 ›</text>
      </view>
      <view class="mine-cell">
        <text class="mine-cell__label">接口地址</text>
        <text class="mine-cell__value mine-cell__value--sub">{{ baseUrl }}</text>
      </view>
      <view class="mine-cell">
        <text class="mine-cell__label">版本</text>
        <text class="mine-cell__value">1.0.0</text>
      </view>
    </view>

    <view class="mine-logout" @click="logout">退出登录</view>
  </view>
</template>

<script>
import { getBaseUrl, clearAuth, getUser, hasToken } from '@/api/request'

export default {
  data() {
    return {
      nickname: '',
      userId: '',
      baseUrl: getBaseUrl()
    }
  },
  computed: {
    avatarText() {
      const name = this.nickname || '未'
      return name.slice(0, 1)
    }
  },
  onShow() {
    if (!hasToken()) {
      uni.reLaunch({ url: '/pages/login/index' })
      return
    }
    const u = getUser()
    this.nickname = u.nickname || ''
    this.userId = u.userId || ''
  },
  methods: {
    goTodo() {
      uni.switchTab({ url: '/pages/approval/todo' })
    },
    logout() {
      uni.showModal({
        title: '提示',
        content: '确定要退出登录吗？',
        success: (res) => {
          if (!res.confirm) return
          clearAuth()
          uni.showToast({ title: '已退出', icon: 'none' })
          // 退出走本地清态；后端 logout 接口尚未提供，token 到期自然失效（见交付说明）
          setTimeout(() => uni.reLaunch({ url: '/pages/login/index' }), 400)
        }
      })
    }
  }
}
</script>

<style scoped>
.mine {
  padding: 20rpx 20rpx calc(20rpx + env(safe-area-inset-bottom));
}
.mine-header {
  display: flex;
  align-items: center;
  background: #2b6cb0;
  border-radius: 12rpx;
  padding: 48rpx 30rpx;
  color: #fff;
}
.mine-avatar {
  width: 110rpx;
  height: 110rpx;
  line-height: 110rpx;
  text-align: center;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.25);
  font-size: 44rpx;
  margin-right: 26rpx;
}
.mine-name {
  font-size: 34rpx;
  font-weight: 600;
}
.mine-uid {
  font-size: 24rpx;
  margin-top: 10rpx;
  opacity: 0.85;
}
.mine-group {
  background: #fff;
  border-radius: 12rpx;
  margin-top: 20rpx;
  overflow: hidden;
}
.mine-cell {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 30rpx;
  border-bottom: 1rpx solid #f2f2f2;
}
.mine-cell:last-child {
  border-bottom: none;
}
.mine-cell__label {
  font-size: 28rpx;
  color: #333;
}
.mine-cell__value {
  font-size: 26rpx;
  color: #2b6cb0;
}
.mine-cell__value--sub {
  color: #999;
  font-size: 22rpx;
  max-width: 60%;
  text-align: right;
  word-break: break-all;
}
.mine-logout {
  margin-top: 40rpx;
  background: #fff;
  border-radius: 12rpx;
  text-align: center;
  padding: 30rpx;
  color: #e53e3e;
  font-size: 30rpx;
}
</style>
