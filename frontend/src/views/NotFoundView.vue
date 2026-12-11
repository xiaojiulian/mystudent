<script setup lang="ts">
import { useRouter } from 'vue-router'

/**
 * 404 页（FR-ERR-02）：说明路径不存在 + 返回看板。
 */
const router = useRouter()

function goDashboard(): void {
  router.push('/dashboard')
}

function goBack(): void {
  if (window.history.length > 1) {
    router.back()
  } else {
    router.push('/dashboard')
  }
}
</script>

<template>
  <div class="error-page">
    <el-result icon="info" title="404 · 页面不存在" sub-title="你访问的地址不存在，可能已被移动或删除。">
      <template #title>
        <h1 class="result-title">404 · 页面不存在</h1>
      </template>
      <template #extra>
        <div class="error-actions">
          <el-button type="primary" @click="goDashboard">返回数据看板</el-button>
          <el-button @click="goBack">返回上一页</el-button>
        </div>
      </template>
    </el-result>
  </div>
</template>

<style scoped>
.error-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--sms-bg);
  padding: 24px;
}

.result-title {
  font-size: 22px;
  font-weight: 600;
  margin: 0 0 6px;
}

.error-actions {
  display: flex;
  gap: 10px;
  justify-content: center;
  flex-wrap: wrap;
}
</style>
