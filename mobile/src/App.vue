<script>
export default {
  onLaunch() {
    // 入口页是登录页（pages.json 第一项）。这里只做一次登录态判定：
    // 有 token 直接进待办，无 token 留在登录页。
    const token = uni.getStorageSync('yc_token')
    if (token) {
      uni.switchTab({ url: '/pages/approval/todo' })
    }
  }
}
</script>

<style>
page {
  background-color: #f5f6f8;
}
</style>
