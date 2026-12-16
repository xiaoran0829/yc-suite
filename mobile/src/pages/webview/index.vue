<template>
  <web-view :src="url"></web-view>
</template>

<script>
export default {
  data() {
    return { url: '' }
  },
  onLoad(options) {
    const url = decodeURIComponent(options.url || '')
    if (!url) {
      uni.showToast({ title: '地址无效', icon: 'none' })
      return
    }
    this.url = url
  }
}
</script>
