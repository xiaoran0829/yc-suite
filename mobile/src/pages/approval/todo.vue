<template>
  <view class="todo-page">
    <!-- 顶部页签 -->
    <view class="todo-tabs">
      <view
        v-for="tab in tabs"
        :key="tab.value"
        :class="['todo-tab', activeTab === tab.value ? 'todo-tab--active' : '']"
        @click="switchTab(tab.value)"
      >
        {{ tab.label }}
      </view>
    </view>

    <!-- 基础筛选：业务类型 + 标题关键字 -->
    <view class="todo-filter">
      <picker class="todo-filter__picker" mode="selector" :range="bizTypeLabels" :value="bizTypeIndex" @change="onBizTypeChange">
        <view class="todo-filter__picker-inner">{{ bizTypeLabels[bizTypeIndex] }}</view>
      </picker>
      <input
        class="todo-filter__input"
        v-model="keyword"
        type="text"
        placeholder="标题关键字"
        confirm-type="search"
        @confirm="onSearch"
      />
      <view class="todo-filter__btn" @click="onSearch">查询</view>
      <view class="todo-filter__btn todo-filter__btn--plain" @click="onReset">重置</view>
    </view>

    <view v-if="loading && list.length === 0" class="todo-tip">加载中…</view>
    <view v-else-if="!loading && list.length === 0 && loadError" class="todo-tip todo-tip--error">
      <text>{{ loadError }}</text>
      <view class="todo-retry" @click="refresh()">重试</view>
    </view>
    <view v-else-if="!loading && list.length === 0" class="todo-tip">暂无数据</view>

    <view v-for="item in list" :key="item.id" class="todo-item" @click="goDetail(item)">
      <view class="todo-item__title">{{ item.title || '（无标题）' }}</view>
      <view class="todo-item__meta">
        <text>{{ item.nodeName || '' }}</text>
        <text class="todo-item__status">{{ statusText(item.status) }}</text>
      </view>
      <view class="todo-item__meta todo-item__meta--sub">
        <text>{{ bizTypeText(item.bizType) }}</text>
        <text>{{ item.startTime || item.createTime || '' }}</text>
      </view>
    </view>

    <view v-if="list.length > 0" class="todo-foot">
      <text v-if="loading">加载中…</text>
      <text v-else-if="finished">没有更多了</text>
      <text v-else @click="load">加载更多</text>
    </view>
  </view>
</template>

<script>
import { get, hasToken } from '@/api/request'

export default {
  data() {
    return {
      tabs: [
        { label: '待办', value: 'todo' },
        { label: '已办', value: 'done' }
      ],
      activeTab: 'todo',
      bizTypeOptions: [
        { label: '全部类型', value: '' },
        { label: '办公申请', value: 'oa_apply' },
        { label: '合同', value: 'contract' }
      ],
      bizTypeIndex: 0,
      keyword: '',
      // 分页
      pageNum: 1,
      pageSize: 10,
      total: 0,
      list: [],
      loading: false,
      finished: false,
      loadError: ''
    }
  },
  computed: {
    bizTypeLabels() {
      return this.bizTypeOptions.map((o) => o.label)
    }
  },
  onShow() {
    if (!hasToken()) {
      uni.reLaunch({ url: '/pages/login/index' })
      return
    }
    this.refresh()
  },
  onPullDownRefresh() {
    this.refresh(() => uni.stopPullDownRefresh())
  },
  onReachBottom() {
    this.load()
  },
  methods: {
    currentBizType() {
      return this.bizTypeOptions[this.bizTypeIndex].value
    },
    buildParams() {
      const params = { pageNum: this.pageNum, pageSize: this.pageSize }
      const bizType = this.currentBizType()
      if (bizType) params.bizType = bizType
      const kw = (this.keyword || '').trim()
      if (kw) params.keyword = kw
      return params
    },
    refresh(done) {
      this.pageNum = 1
      this.finished = false
      this.list = []
      this.load(done)
    },
    async load(done) {
      if (this.loading || this.finished) {
        if (done) done()
        return
      }
      this.loading = true
      this.loadError = ''
      try {
        const data = await get('/wf/tasks/' + this.activeTab, this.buildParams())
        const rows = (data && data.rows) || []
        this.total = (data && data.total) || 0
        this.list = this.pageNum === 1 ? rows : this.list.concat(rows)
        // 终止条件：累计已到总数，或本页不满
        if (this.list.length >= this.total || rows.length < this.pageSize) {
          this.finished = true
        } else {
          this.pageNum += 1
        }
      } catch (e) {
        // 失败不能显示成"暂无数据"：明确给出失败文案和重试入口
        this.loadError = (e && e.message) || '加载失败，请稍后重试'
      } finally {
        this.loading = false
        if (done) done()
      }
    },
    switchTab(tab) {
      if (this.activeTab === tab) return
      this.activeTab = tab
      this.refresh()
    },
    onBizTypeChange(e) {
      this.bizTypeIndex = Number(e.detail.value)
      this.refresh()
    },
    onSearch() {
      this.refresh()
    },
    onReset() {
      this.keyword = ''
      this.bizTypeIndex = 0
      this.refresh()
    },
    statusText(status) {
      return { 0: '待处理', 1: '已处理', 2: '加签', 3: '抄送' }[status] || '未知'
    },
    bizTypeText(bizType) {
      return { oa_apply: '办公申请', contract: '合同' }[bizType] || bizType || ''
    },
    goDetail(item) {
      const query = [
        'id=' + item.id,
        'instanceId=' + (item.instanceId || ''),
        'status=' + (item.status == null ? '' : item.status),
        'bizType=' + encodeURIComponent(item.bizType || ''),
        'title=' + encodeURIComponent(item.title || ''),
        'nodeName=' + encodeURIComponent(item.nodeName || '')
      ].join('&')
      uni.navigateTo({ url: '/pages/approval/detail?' + query })
    }
  }
}
</script>

<style scoped>
.todo-page {
  padding: 20rpx 20rpx calc(40rpx + env(safe-area-inset-bottom));
}
.todo-tabs {
  display: flex;
  background: #fff;
  border-radius: 12rpx;
  margin-bottom: 20rpx;
}
.todo-tab {
  flex: 1;
  text-align: center;
  padding: 24rpx 0;
  color: #666;
}
.todo-tab--active {
  color: #2b6cb0;
  font-weight: 600;
  border-bottom: 4rpx solid #2b6cb0;
}
.todo-filter {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12rpx;
  background: #fff;
  border-radius: 12rpx;
  padding: 16rpx 20rpx;
  margin-bottom: 20rpx;
}
.todo-filter__picker {
  flex: 1 1 220rpx;
  min-width: 0;
  font-size: 26rpx;
  color: #333;
}
.todo-filter__picker-inner {
  padding: 10rpx 0;
}
.todo-filter__input {
  flex: 1 1 100%;
  min-width: 0;
  font-size: 26rpx;
  padding: 12rpx 0;
  border-bottom: 1rpx solid #eef0f3;
}
.todo-filter__btn {
  flex: 0 0 auto;
  font-size: 26rpx;
  color: #fff;
  background: #2b6cb0;
  border-radius: 28rpx;
  padding: 10rpx 26rpx;
}
.todo-filter__btn--plain {
  color: #666;
  background: #f0f0f0;
}
.todo-item {
  background: #fff;
  border-radius: 12rpx;
  padding: 24rpx;
  margin-bottom: 16rpx;
}
.todo-item__title {
  font-size: 30rpx;
  line-height: 1.45;
  color: #222;
  word-break: break-word;
  white-space: normal;
}
.todo-item__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8rpx;
  justify-content: space-between;
  margin-top: 14rpx;
  font-size: 24rpx;
  color: #999;
  min-width: 0;
}
.todo-item__meta--sub {
  margin-top: 8rpx;
}
.todo-item__status {
  color: #2b6cb0;
}
.todo-tip {
  text-align: center;
  color: #999;
  padding: 60rpx 0;
}
.todo-tip--error {
  color: #c0392b;
}
.todo-retry {
  display: inline-block;
  margin-top: 16rpx;
  padding: 10rpx 32rpx;
  border-radius: 28rpx;
  background: #2b6cb0;
  color: #fff;
  font-size: 26rpx;
}
.todo-foot {
  text-align: center;
  color: #999;
  font-size: 24rpx;
  padding: 30rpx 0;
}
</style>
