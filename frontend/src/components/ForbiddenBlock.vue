<script setup lang="ts">
import { useRouter } from 'vue-router'

/**
 * 页内 403 区块（AC-22 / §8.7.2）：接口返回 body `code=403` 时替代列表内容渲染，
 * 文案与整页 `ForbiddenView` 同口径，避免只依赖一闪而过的 toast 或空白页面。
 */
const router = useRouter()

function goDashboard(): void {
  router.push('/dashboard')
}
</script>

<template>
  <div class="forbidden-block" role="alert" aria-live="assertive">
    <el-result icon="warning" title="403 · 无权访问" sub-title="你的账号没有访问该页面或数据的权限。">
      <template #title>
        <h2 class="forbidden-title">403 · 无权访问</h2>
      </template>
      <template #extra>
        <p class="forbidden-hint">宿舍管理仅管理员可访问。</p>
        <el-button type="primary" @click="goDashboard">返回数据看板</el-button>
      </template>
    </el-result>
  </div>
</template>

<style scoped>
.forbidden-block {
  padding: 24px 0;
}

.forbidden-title {
  margin: 0 0 6px;
  font-size: 20px;
  font-weight: 600;
}

.forbidden-hint {
  margin: 0 0 12px;
  color: var(--sms-muted);
  font-size: 13px;
}
</style>
