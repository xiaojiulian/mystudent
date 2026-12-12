<script setup lang="ts">
import { onLaunch, onShow } from '@dcloudio/uni-app'
import { initSession, isLoggedIn } from '@/store/session'
import { LOGIN_PAGE, resetRedirectFlag } from '@/utils/navigate'

// 冷启动：从本地存储恢复会话（须在首个页面 onShow 之前完成）+ 守卫第 1 点（design §5.3）。
onLaunch(() => {
  initSession()
  // 未登录且入口页非登录页时直接回登录页；入口页即登录页（pages.json 首页）时无需跳转。
  if (!isLoggedIn() && !isEntryLoginPage()) {
    uni.reLaunch({ url: LOGIN_PAGE })
  }
})

/** 冷启动入口路径（去掉前导 `/` 便于与 `pages.json` 的 `path` 比对）。 */
function isEntryLoginPage(): boolean {
  const launch = uni.getLaunchOptionsSync() as { path?: string } | undefined
  const entry = (launch?.path ?? '').replace(/^\//, '')
  return entry === LOGIN_PAGE.replace(/^\//, '')
}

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
