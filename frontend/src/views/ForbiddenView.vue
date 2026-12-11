<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

/**
 * 403 页（FR-ERR-01 / D-3）：说明无权访问 + 返回看板/上一页；不自动跳转。
 */
const route = useRoute()
const router = useRouter()

const from = computed(() => (typeof route.query.from === 'string' ? route.query.from : ''))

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
    <el-result icon="warning" title="403 · 无权访问" sub-title="你的账号没有访问该页面或数据的权限。">
      <template #title>
        <h1 class="result-title">403 · 无权访问</h1>
      </template>
      <template #extra>
        <div class="error-actions">
          <el-button type="primary" @click="goDashboard">返回数据看板</el-button>
          <el-button @click="goBack">返回上一页</el-button>
        </div>
        <p v-if="from" class="error-hint">受限路径：{{ from }}</p>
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

.error-hint {
  margin-top: 12px;
  color: var(--sms-muted);
  font-size: 13px;
}
</style>
