<template>
  <view class="portal">
    <view class="hero">
      <view class="brand">
        <image class="brand-ico" src="/static/logo/mark_512.png" mode="aspectFit" />
        <view class="brand-txt">
          <text class="brand-zh">{{ cfg.brand }}</text>
          <text class="brand-en">{{ cfg.brandEn }}</text>
        </view>
      </view>
      <text class="tagline">一体化企业管理系统 —— 一个入口，统一管理客户、合同与协同办公。</text>
    </view>

    <view class="sec">
      <text class="sec-title">系统入口</text>
      <text class="sec-hint">配置驱动 · 可扩展</text>
    </view>

    <view class="list">
      <view
        v-for="s in cfg.systems"
        :key="s.key"
        class="card"
        :class="{ off: s.status !== 'available' }"
        @click="open(s)"
      >
        <view class="card-ico">{{ initial(s.shortName || s.name) }}</view>
        <view class="card-txt">
          <text class="card-name">{{ s.name }}</text>
          <text class="card-desc">{{ s.desc }}</text>
          <text v-if="s.status !== 'available'" class="card-badge">待接入</text>
        </view>
      </view>
    </view>

    <view class="foot">
      <text class="foot-sub">{{ cfg.subject }}</text>
      <text class="foot-muted">© {{ year }} {{ cfg.brand }}　保留所有权利</text>
    </view>
  </view>
</template>

<script>
import cfg from '@/config/systems.json'

export default {
  data() {
    return { cfg, year: new Date().getFullYear() }
  },
  onReady() {
    // H5/小程序：统一标题
    uni.setNavigationBarTitle({ title: '系统入口' })
  },
  methods: {
    initial(c) {
      return c ? c.slice(0, 1) : '·'
    },
    open(s) {
      if (s.status !== 'available') {
        uni.showToast({ title: '该入口待接入', icon: 'none' })
        return
      }
      // 一期：先到登录页（用户名/密码）→ 该系统 /auth/login 拿 token
      uni.navigateTo({ url: `/pages/login/index?sys=${s.key}` })
    }
  }
}
</script>

<style scoped>
.portal { min-height: 100vh; background: #f6f9ff; padding-bottom: calc(60rpx + env(safe-area-inset-bottom)); }
.hero {
  background: linear-gradient(120deg, #0f2f8f 0%, #1747d1 45%, #00c4e0 100%);
  padding: 90rpx 48rpx 70rpx;
  color: #fff;
}
.brand { display: flex; align-items: center; }
.brand-ico { width: 96rpx; height: 96rpx; border-radius: 24rpx; background: #fff; padding: 8rpx; }
.brand-txt { margin-left: 24rpx; display: flex; flex-direction: column; }
.brand-zh { font-size: 40rpx; font-weight: 700; letter-spacing: 2rpx; }
.brand-en { font-size: 22rpx; opacity: 0.85; letter-spacing: 3rpx; }
.tagline { display: block; margin-top: 34rpx; font-size: 26rpx; line-height: 1.7; opacity: 0.95; }

.sec { display: flex; align-items: baseline; justify-content: space-between; padding: 44rpx 48rpx 10rpx; }
.sec-title { font-size: 32rpx; font-weight: 600; color: #1a202c; }
.sec-hint { font-size: 22rpx; color: #94a3b8; }

.list { padding: 0 32rpx; }
.card {
  display: flex; align-items: center;
  background: #fff; border-radius: 24rpx; padding: 32rpx;
  margin-bottom: 24rpx; box-shadow: 0 6rpx 20rpx rgba(23, 71, 209, 0.06);
}
.card.off { opacity: 0.62; }
.card-ico {
  width: 96rpx; height: 96rpx; border-radius: 24rpx; flex: none;
  background: linear-gradient(135deg, #1747d1, #00c4e0);
  color: #fff; font-size: 40rpx; font-weight: 700;
  display: flex; align-items: center; justify-content: center;
}
.card-txt { margin-left: 28rpx; display: flex; flex-direction: column; flex: 1; min-width: 0; }
.card-name { font-size: 30rpx; color: #1a202c; font-weight: 600; word-break: break-word; }
.card-desc { margin-top: 8rpx; font-size: 24rpx; color: #64748b; word-break: break-word; }
.card-badge {
  margin-top: 10rpx; align-self: flex-start;
  font-size: 20rpx; color: #94a3b8; background: #f1f5f9;
  padding: 4rpx 16rpx; border-radius: 20rpx;
}

.foot { margin-top: 50rpx; padding: 0 48rpx; display: flex; flex-direction: column; }
.foot-sub { font-size: 24rpx; color: #475569; }
.foot-muted { margin-top: 8rpx; font-size: 22rpx; color: #94a3b8; }
</style>
