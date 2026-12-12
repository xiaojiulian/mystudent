<script setup lang="ts">
/**
 * 考勤页（FR-3）：汇总卡片 + 日期范围筛选 + 明细分页。
 * 汇总与明细使用同一 query 对象，保证同口径（FR-3.3）；
 * 出勤率等数值一律直接展示服务端返回值，前端不重算（FR-3.7）。
 */
import { computed, ref } from 'vue'
import { onPullDownRefresh, onReachBottom, onShow } from '@dcloudio/uni-app'
import AppHeader from '@/components/AppHeader.vue'
import FilterBar from '@/components/FilterBar.vue'
import StatCard from '@/components/StatCard.vue'
import StateBlock from '@/components/StateBlock.vue'
import { attendancePage, studentStats } from '@/api/attendance'
import { ApiError } from '@/api/request'
import type { AttendanceRecord, AttendanceStats } from '@/types'
import { attendanceStatusLabel, attendanceStatusTheme, PAGE_SIZE } from '@/utils/constants'
import { errorMessage, formatCount, formatDate, formatRate, textOrDash } from '@/utils/format'
import { ensureLoggedIn } from '@/utils/navigate'

type BlockState = 'loading' | 'ok' | 'empty' | 'error'

const start = ref('')
const end = ref('')
const rangeError = ref('')

const stats = ref<AttendanceStats | null>(null)
const statsState = ref<BlockState>('loading')
const statsError = ref('')

const records = ref<AttendanceRecord[]>([])
const total = ref(0)
const page = ref(1)
const listState = ref<BlockState>('loading')
const listError = ref('')
const loadingMore = ref(false)
const loadMoreError = ref('')

/** 未绑定学生档案 / 越权：整页无权态，展示服务端 message 原文（FR-2.3）。 */
const forbiddenMessage = ref('')

/** 竞态防护：筛选快速变更时丢弃过期响应。 */
let seq = 0

const summaryCards = computed(() => {
  const data = stats.value
  return [
    { label: '出勤', value: data ? formatCount(data.attend) : '—', hint: '状态为「出勤」的人次' },
    { label: '迟到', value: data ? formatCount(data.late) : '—', hint: '迟到计入出勤率分子' },
    { label: '请假', value: data ? formatCount(data.leaveCount) : '—', hint: '计入应到，不计缺勤' },
    { label: '缺勤', value: data ? formatCount(data.absent) : '—', hint: '状态为「缺勤」的人次' },
    { label: '出勤率', value: data ? formatRate(data.rate) : '—', hint: `应到 ${data ? formatCount(data.total) : '—'} 次` }
  ]
})

const hasMore = computed(() => records.value.length < total.value)
const hasFilter = computed(() => Boolean(start.value || end.value))

function rangeParams(): { start?: string; end?: string } {
  return { start: start.value || undefined, end: end.value || undefined }
}

/**
 * 日期范围校验：不通过则展示行内错误并**阻止请求**。
 * 所有加载路径（筛选变更 / 重试 / 下拉刷新 / onShow）共用，避免非法范围被发往服务端。
 */
function validateRange(): boolean {
  rangeError.value = ''
  if (start.value && end.value && start.value > end.value) {
    rangeError.value = '开始日期不能晚于结束日期'
    return false
  }
  return true
}

/** 汇总 + 明细同口径重查（FR-3.3）。 */
async function loadAll(): Promise<void> {
  // 非法范围直接返回：不改状态、不发请求，保留上一次有效范围的数据与行内错误提示
  if (!validateRange()) {
    return
  }
  const mySeq = ++seq
  forbiddenMessage.value = ''
  statsState.value = 'loading'
  listState.value = 'loading'
  statsError.value = ''
  listError.value = ''
  loadMoreError.value = ''
  records.value = []
  total.value = 0
  page.value = 1

  const params = rangeParams()
  const [statsResult, listResult] = await Promise.allSettled([
    studentStats(params),
    attendancePage({ page: 1, size: PAGE_SIZE, ...params })
  ])

  if (mySeq !== seq) {
    return
  }

  if (statsResult.status === 'fulfilled') {
    stats.value = statsResult.value
    statsState.value = 'ok'
  } else {
    stats.value = null
    statsState.value = 'error'
    statsError.value = errorMessage(statsResult.reason, '考勤统计加载失败，请重试')
    if (statsResult.reason instanceof ApiError && statsResult.reason.code === 403) {
      forbiddenMessage.value = errorMessage(statsResult.reason, '无权访问该数据')
      return
    }
  }

  if (listResult.status === 'fulfilled') {
    const result = listResult.value
    records.value = Array.isArray(result.records) ? result.records : []
    total.value = Number(result.total) || 0
    listState.value = records.value.length ? 'ok' : 'empty'
  } else {
    listState.value = 'error'
    listError.value = errorMessage(listResult.reason, '考勤记录加载失败，请重试')
    if (listResult.reason instanceof ApiError && listResult.reason.code === 403) {
      forbiddenMessage.value = errorMessage(listResult.reason, '无权访问该数据')
    }
  }
}

/** 分页加载：失败不清空已加载数据，仅在底部提示可重试（FR-3.6）。 */
async function loadMore(): Promise<void> {
  if (loadingMore.value || !hasMore.value) {
    return
  }
  const mySeq = seq
  loadingMore.value = true
  loadMoreError.value = ''
  try {
    const next = page.value + 1
    const result = await attendancePage({ page: next, size: PAGE_SIZE, ...rangeParams() })
    if (mySeq !== seq) {
      return
    }
    page.value = next
    const seen = new Set(records.value.map((item) => item.id))
    result.records.forEach((item) => {
      if (!seen.has(item.id)) {
        records.value.push(item)
        seen.add(item.id)
      }
    })
    total.value = Number(result.total) || total.value
  } catch (err) {
    if (mySeq === seq) {
      loadMoreError.value = errorMessage(err, '加载更多失败，请重试')
    }
  } finally {
    loadingMore.value = false
  }
}

function applyFilter(): void {
  // 校验与请求统一由 loadAll 负责（含非法范围拦截）
  void loadAll()
}

function onStartChange(event: { detail: { value: string } }): void {
  start.value = event.detail.value
  applyFilter()
}

function onEndChange(event: { detail: { value: string } }): void {
  end.value = event.detail.value
  applyFilter()
}

function onReset(): void {
  start.value = ''
  end.value = ''
  rangeError.value = ''
  void loadAll()
}

onShow(() => {
  if (!ensureLoggedIn()) {
    return
  }
  void loadAll()
})

onPullDownRefresh(async () => {
  if (ensureLoggedIn()) {
    await loadAll()
  }
  uni.stopPullDownRefresh()
})

onReachBottom(() => {
  void loadMore()
})
</script>

<template>
  <view class="miniapp-page">
    <AppHeader title="我的考勤" />

    <FilterBar title="日期范围">
      <view class="filter-item">
        <text class="filter-item__label">开始</text>
        <picker mode="date" :value="start" @change="onStartChange">
          <view class="picker tap-target" aria-role="button" :aria-label="`开始日期 ${start || '不限'}`">
            <text class="picker__text">{{ start || '不限' }}</text>
          </view>
        </picker>
      </view>

      <view class="filter-item">
        <text class="filter-item__label">结束</text>
        <picker mode="date" :value="end" @change="onEndChange">
          <view class="picker tap-target" aria-role="button" :aria-label="`结束日期 ${end || '不限'}`">
            <text class="picker__text">{{ end || '不限' }}</text>
          </view>
        </picker>
      </view>

      <button class="btn btn--ghost filter-reset" @tap="onReset">重置</button>
    </FilterBar>

    <text v-if="rangeError" class="range-error" aria-role="alert">{{ rangeError }}</text>

    <StateBlock v-if="forbiddenMessage" state="forbidden" :message="forbiddenMessage" />

    <template v-else>
      <view v-if="statsState === 'loading'" class="panel">
        <StateBlock state="loading" />
      </view>
      <StateBlock
        v-else-if="statsState === 'error'"
        state="error"
        :message="statsError"
        retryable
        @retry="loadAll"
      />
      <view v-else class="stat-grid">
        <StatCard
          v-for="card in summaryCards"
          :key="card.label"
          :label="card.label"
          :value="card.value"
          :hint="card.hint"
          :aria-label="`${card.label} ${card.value}`"
        />
      </view>

      <view class="panel">
        <text class="panel__title">考勤明细</text>

        <StateBlock v-if="listState === 'loading'" state="loading" />
        <StateBlock
          v-else-if="listState === 'error'"
          state="error"
          :message="listError"
          retryable
          @retry="loadAll"
        />
        <StateBlock
          v-else-if="listState === 'empty'"
          state="empty"
          :message="hasFilter ? '所选范围内暂无考勤记录' : '暂无考勤记录'"
        />

        <template v-else>
          <view v-for="item in records" :key="item.id" class="record">
            <view class="record__head">
              <text class="record__date">{{ formatDate(item.attendanceDate) }}</text>
              <text
                class="record__status"
                :style="{
                  color: attendanceStatusTheme(item.status).color,
                  backgroundColor: attendanceStatusTheme(item.status).background
                }"
                :aria-label="`考勤状态：${attendanceStatusLabel(item.status, item.statusLabel)}`"
              >
                {{ attendanceStatusLabel(item.status, item.statusLabel) }}
              </text>
            </view>
            <text class="record__course">{{ textOrDash(item.courseName) }}</text>
            <text class="record__remark text-secondary">备注：{{ textOrDash(item.remark) }}</text>
          </view>

          <view class="list-footer">
            <text v-if="loadingMore" class="text-secondary">正在加载更多…</text>
            <button v-else-if="loadMoreError" class="btn btn--ghost" @tap="loadMore">
              {{ loadMoreError }}（点击重试）
            </button>
            <button v-else-if="hasMore" class="btn btn--ghost" @tap="loadMore">加载更多</button>
            <text v-else class="text-secondary">没有更多了</text>
          </view>
        </template>
      </view>
    </template>
  </view>
</template>

<style lang="scss" scoped>
.filter-item {
  display: flex;
  flex-direction: column;
  margin-right: 24rpx;
  margin-bottom: 12rpx;
}

.filter-item__label {
  font-size: 24rpx;
  color: $color-text-secondary;
}

.picker {
  min-width: 240rpx;
  min-height: 88rpx;
  padding: 0 20rpx;
  border: 1rpx solid $color-border;
  border-radius: 12rpx;
  background-color: $color-surface;
}

.picker__text {
  font-size: 28rpx;
  color: $color-text;
}

.filter-reset {
  margin-bottom: 12rpx;
  min-width: 160rpx;
}

.range-error {
  display: block;
  margin-bottom: 16rpx;
  font-size: 26rpx;
  color: $color-absent;
}

.stat-grid {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
}

.record {
  padding: 20rpx 0;
  border-bottom: 1rpx solid $color-border;

  &:last-child {
    border-bottom: none;
  }
}

.record__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.record__date {
  font-size: 30rpx;
  font-weight: 600;
  color: $color-text;
}

.record__status {
  font-size: 24rpx;
  padding: 4rpx 16rpx;
  border-radius: 999rpx;
}

.record__course {
  display: block;
  margin-top: 8rpx;
  font-size: 28rpx;
  color: $color-text;
  word-break: break-all;
}

.record__remark {
  display: block;
  margin-top: 4rpx;
  font-size: 24rpx;
  word-break: break-all;
}

.list-footer {
  display: flex;
  align-items: center;
  justify-content: center;
  padding-top: 24rpx;
}

.list-footer .btn {
  min-width: 240rpx;
}
</style>
