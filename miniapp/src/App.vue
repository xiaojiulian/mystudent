<script setup lang="ts">
import { onLaunch, onShow } from '@dcloudio/uni-app'
import { initSession } from '@/store/session'
import { resetRedirectFlag } from '@/utils/navigate'

// 冷启动：从本地存储恢复会话（须在首个页面 onShow 之前完成）。
onLaunch(() => {
  initSession()
})

// 从后台切回：复位一次性跳转标志，避免标志卡死后无法再跳登录页（FR-2.2）。
// 页面级兜底由各业务页 onShow 的 ensureLoggedIn() 负责（FR-2.1）。
onShow(() => {
  resetRedirectFlag()
})
</script>

<style lang="scss">
@import './uni.scss';

page {
  background-color: $page-bg;
  color: $text-primary;
  font-size: 28rpx;
  line-height: 1.6;
  font-family: -apple-system, BlinkMacSystemFont, 'Helvetica Neue', Helvetica, 'PingFang SC',
    'Hiragino Sans GB', 'Microsoft YaHei', sans-serif;
}
</style>
