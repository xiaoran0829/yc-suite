<template>
  <view class="detail-page">
    <view class="detail-card">
      <view class="detail-title">{{ form.title || '审批详情' }}</view>
      <view class="detail-row">
        <text class="detail-row__label">当前节点</text>
        <text class="detail-row__value">{{ form.nodeName || '-' }}</text>
      </view>
      <view class="detail-row">
        <text class="detail-row__label">业务类型</text>
        <text class="detail-row__value">{{ bizTypeText }}</text>
      </view>
      <view class="detail-row">
        <text class="detail-row__label">任务状态</text>
        <text class="detail-row__value">{{ statusText }}</text>
      </view>
    </view>

    <view class="detail-card">
      <view class="detail-card__title">审批意见</view>
      <textarea
        class="detail-opinion"
        v-model="opinion"
        placeholder="请输入审批意见（可空，驳回建议填写）"
        :maxlength="500"
        :disabled="handled"
      />
    </view>

    <view class="detail-card">
      <view class="detail-card__title">审批轨迹</view>
      <view v-if="records.length === 0" class="detail-empty">暂无轨迹</view>
      <view v-for="r in records" :key="r.id" class="detail-record">
        <view class="detail-record__head">
          <text class="detail-record__node">{{ r.nodeName || '' }}</text>
          <text class="detail-record__action">{{ actionText(r.action) }}</text>
        </view>
        <view class="detail-record__body">
          <text>{{ r.opinion || '' }}</text>
        </view>
        <view class="detail-record__time">{{ r.recordTime || '' }}</view>
      </view>
    </view>

    <view class="detail-card" v-if="!handled">
      <view class="detail-card__title">转办</view>
      <view class="detail-transfer">
        <input
          class="detail-transfer__input"
          v-model="transferTo"
          type="number"
          placeholder="转办人用户ID"
        />
        <view class="detail-transfer__btn" @click="onTransfer">转办</view>
      </view>
      <view class="detail-transfer__tip">转办后该待办会出现在对方列表（不改变任务状态）</view>
    </view>

    <view class="detail-actions" v-if="!handled">
      <button type="warn" :disabled="submitting" @click="handle('reject')">驳回</button>
      <button type="primary" :disabled="submitting" @click="handle('approve')">同意</button>
    </view>
    <view class="detail-handled" v-else>该待办已处理，仅可查看</view>
  </view>
</template>

<script>
import { get, post, hasToken } from '@/api/request'

export default {
  data() {
    return {
      form: { id: 0, instanceId: 0, status: null, bizType: '', title: '', nodeName: '' },
      opinion: '',
      transferTo: '',
      records: [],
      submitting: false
    }
  },
  computed: {
    handled() {
      return this.form.status !== 0
    },
    statusText() {
      return { 0: '待处理', 1: '已处理', 2: '加签', 3: '抄送' }[this.form.status] || '未知'
    },
    bizTypeText() {
      return { oa_apply: '办公申请', contract: '合同' }[this.form.bizType] || this.form.bizType || '-'
    }
  },
  onLoad(options) {
    if (!hasToken()) {
      uni.reLaunch({ url: '/pages/login/index' })
      return
    }
    this.form = {
      id: Number(options.id || 0),
      instanceId: Number(options.instanceId || 0),
      status: options.status === '' || options.status == null ? null : Number(options.status),
      bizType: decodeURIComponent(options.bizType || ''),
      title: decodeURIComponent(options.title || ''),
      nodeName: decodeURIComponent(options.nodeName || '')
    }
    this.loadRecords()
  },
  methods: {
    async loadRecords() {
      if (!this.form.instanceId) return
      try {
        // 复用 PC 端同一接口；无 instanceId 就不请求（避免无谓 404）
        const data = await get('/wf/tasks/instances/' + this.form.instanceId + '/records', null, { silent: true })
        this.records = data || []
      } catch (e) {
        // 轨迹失败不阻断审批主流程
      }
    },
    handle(kind) {
      const label = kind === 'approve' ? '同意' : '驳回'
      uni.showModal({
        title: '确认' + label,
        content: `确定要${label}该审批吗？`,
        success: (res) => {
          if (res.confirm) this.submitAction(kind)
        }
      })
    },
    async submitAction(kind) {
      this.submitting = true
      try {
        await post(`/wf/tasks/${this.form.id}/${kind}`, { opinion: (this.opinion || '').trim() })
        uni.showToast({ title: '操作成功', icon: 'success' })
        setTimeout(() => uni.navigateBack(), 600)
      } catch (e) {
        // 提示已由 request 统一处理
      } finally {
        this.submitting = false
      }
    },
    async onTransfer() {
      const to = Number(this.transferTo)
      if (!to) {
        uni.showToast({ title: '请输入转办人用户ID', icon: 'none' })
        return
      }
      this.submitting = true
      try {
        await post(`/wf/tasks/${this.form.id}/transfer`, {
          assigneeId: to,
          opinion: (this.opinion || '').trim()
        })
        uni.showToast({ title: '已转办', icon: 'success' })
        setTimeout(() => uni.navigateBack(), 600)
      } catch (e) {
        // 提示已由 request 统一处理
      } finally {
        this.submitting = false
      }
    },
    actionText(action) {
      return (
        {
          submit: '发起',
          agree: '同意',
          reject: '驳回',
          transfer: '转办',
          cancel: '撤销',
          revoke: '撤销'
        }[action] || action || ''
      )
    }
  }
}
</script>

<style scoped>
.detail-page {
  padding: 20rpx 20rpx calc(60rpx + env(safe-area-inset-bottom));
}
.detail-card {
  background: #fff;
  border-radius: 12rpx;
  padding: 24rpx;
  margin-bottom: 20rpx;
}
.detail-card__title {
  font-size: 28rpx;
  font-weight: 600;
  color: #333;
  margin-bottom: 16rpx;
}
.detail-title {
  font-size: 34rpx;
  line-height: 1.4;
  font-weight: 600;
  color: #1a202c;
  margin-bottom: 20rpx;
  word-break: break-word;
}
.detail-row {
  display: flex;
  justify-content: space-between;
  font-size: 26rpx;
  padding: 10rpx 0;
}
.detail-row__label {
  color: #999;
}
.detail-row__value {
  color: #333;
  max-width: 60%;
  text-align: right;
}
.detail-opinion {
  width: 100%;
  height: 160rpx;
  font-size: 26rpx;
  color: #333;
  background: #f7f8fa;
  border-radius: 8rpx;
  padding: 16rpx;
  box-sizing: border-box;
}
.detail-empty {
  color: #bbb;
  font-size: 26rpx;
  text-align: center;
  padding: 20rpx 0;
}
.detail-record {
  border-bottom: 1rpx solid #f0f0f0;
  padding: 16rpx 0;
}
.detail-record__head {
  display: flex;
  justify-content: space-between;
  font-size: 26rpx;
  color: #333;
}
.detail-record__action {
  color: #2b6cb0;
}
.detail-record__body {
  font-size: 24rpx;
  color: #666;
  margin-top: 8rpx;
}
.detail-record__time {
  font-size: 22rpx;
  color: #bbb;
  margin-top: 6rpx;
}
.detail-transfer {
  display: flex;
  align-items: center;
}
.detail-transfer__input {
  flex: 1;
  font-size: 26rpx;
  background: #f7f8fa;
  border-radius: 8rpx;
  padding: 14rpx 16rpx;
  margin-right: 16rpx;
}
.detail-transfer__btn {
  flex: 0 0 auto;
  font-size: 26rpx;
  color: #fff;
  background: #ed8936;
  border-radius: 28rpx;
  padding: 12rpx 30rpx;
}
.detail-transfer__tip {
  font-size: 22rpx;
  color: #bbb;
  margin-top: 12rpx;
}
.detail-actions {
  display: flex;
  gap: 24rpx;
  margin-top: 10rpx;
}
.detail-actions button {
  flex: 1;
}
.detail-handled {
  text-align: center;
  color: #999;
  font-size: 26rpx;
  padding: 30rpx 0;
}
</style>
