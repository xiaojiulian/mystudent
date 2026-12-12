<script setup lang="ts">
/**
 * 成绩页（FR-4）：GPA + 已录入学分合计 + 学期筛选 + 明细。
 * - `gpa` 为 null 显示「—」（服务端无有效数据）；
 * - `totalCredit` 直接展示服务端值，文案为「已录入学分合计」，**不**改写成「≥60 分学分之和」（R-1）；
 * - 学期筛选由明细 `examTerm` 本地去重派生，不重新请求（D-6）；
 * - 不展示班级排名、他人姓名 / 学号（FR-4.5）。
 */
import { computed, ref } from 'vue'
import { onPullDownRefresh, onShow } from '@dcloudio/uni-app'
import AppHeader from '@/components/AppHeader.vue'
import FilterBar from '@/components/FilterBar.vue'
import StatCard from '@/components/StatCard.vue'
import StateBlock from '@/components/StateBlock.vue'
import { myScores } from '@/api/score'
import { ApiError } from '@/api/request'
import type { Score, ScoreReport } from '@/types'
import { passLabel } from '@/utils/constants'
import { DASH, errorMessage, formatAverage, formatCredit, formatCount, formatScore, formatText } from '@/utils/format'
import { ensureLoggedIn } from '@/utils/navigate'

const report = ref<ScoreReport | null>(null)
const state = ref<'loading' | 'ok' | 'empty' | 'error'>('loading')
const errorText = ref('')
const forbiddenMessage = ref('')
const selectedTerm = ref('')

const scores = computed<Score[]>(() => (Array.isArray(report.value?.scores) ? report.value!.scores : []))

/** 学期选项：明细去重降序派生（FR-4.2）。 */
const terms = computed<string[]>(() => {
  const set = new Set<string>()
  scores.value.forEach((item) => {
    if (item.examTerm) {
      set.add(item.examTerm)
    }
  })
  return Array.from(set).sort((a, b) => b.localeCompare(a))
})

const filteredScores = computed<Score[]>(() =>
  selectedTerm.value ? scores.value.filter((item) => item.examTerm === selectedTerm.value) : scores.value
)

/** 派生门数：本地统计，须与「总学分」服务端口径区分（FR-4.6）。 */
const scoreCount = computed(() => filteredScores.value.length)

/**
 * 已录入学分合计：无成绩时显示「—」而非 0（design §5.4.3 / FR-6.3）。
 * 服务端空态返回 `totalCredit = 0`，直接渲染会与同屏的 GPA「—」口径不一致。
 */
const creditText = computed(() => (scores.value.length ? formatCredit(report.value?.totalCredit) : DASH))

async function load(): Promise<void> {
  state.value = 'loading'
  errorText.value = ''
  forbiddenMessage.value = ''
  try {
    const result = await myScores()
    report.value = result
    // 学期选项由本次明细重新派生：若选中学期已不存在，回落到「全部」，
    // 避免 picker 标签与实际下发给列表的过滤条件不一致（FR-4.2）
    if (selectedTerm.value && !terms.value.includes(selectedTerm.value)) {
      selectedTerm.value = ''
    }
    state.value = scores.value.length ? 'ok' : 'empty'
  } catch (err) {
    report.value = null
    if (err instanceof ApiError && err.code === 403) {
      forbiddenMessage.value = errorMessage(err, '无权访问该数据')
      state.value = 'error'
      return
    }
    state.value = 'error'
    errorText.value = errorMessage(err, '成绩加载失败，请重试')
  }
}

function onTermChange(event: { detail: { value: number | string } }): void {
  // mode="selector" 的 detail.value 是**选项下标**（0 = 全部），须映射回学期字符串
  const index = Number(event.detail.value)
  selectedTerm.value = index > 0 ? terms.value[index - 1] ?? '' : ''
}

onShow(() => {
  if (!ensureLoggedIn()) {
    return
  }
  void load()
})

onPullDownRefresh(async () => {
  if (ensureLoggedIn()) {
    await load()
  }
  uni.stopPullDownRefresh()
})
</script>

<template>
  <view class="miniapp-page">
    <AppHeader title="我的成绩" />

    <StateBlock v-if="forbiddenMessage" state="forbidden" :message="forbiddenMessage" />

    <template v-else>
      <view v-if="state === 'loading'" class="panel">
        <StateBlock state="loading" />
      </view>
      <StateBlock
        v-else-if="state === 'error'"
        state="error"
        :message="errorText"
        retryable
        @retry="load"
      />

      <template v-else>
        <view class="stat-grid">
          <StatCard
            label="GPA"
            :value="formatAverage(report?.gpa)"
            hint="4.0 制，按学分加权"
            :aria-label="`GPA ${formatAverage(report?.gpa)}`"
          />
          <StatCard
            label="已录入学分合计"
            :value="creditText"
            hint="服务端已录入成绩的学分合计"
            :aria-label="`已录入学分合计 ${creditText}`"
          />
          <StatCard
            label="成绩门数"
            :value="scoreCount ? formatCount(scoreCount) : '—'"
            hint="本地统计"
            :aria-label="`成绩门数 ${scoreCount ? formatCount(scoreCount) : '—'}`"
          />
        </view>

        <FilterBar title="学期">
          <picker
            mode="selector"
            :range="['全部', ...terms]"
            :value="selectedTerm ? terms.indexOf(selectedTerm) + 1 : 0"
            @change="onTermChange"
          >
            <view
              class="picker tap-target"
              aria-role="button"
              :aria-label="`学期筛选 当前 ${selectedTerm || '全部'}`"
            >
              <text class="picker__text">{{ selectedTerm || '全部' }}</text>
            </view>
          </picker>
        </FilterBar>

        <view class="panel">
          <text class="panel__title">成绩明细</text>

          <StateBlock v-if="state === 'empty'" state="empty" message="暂无成绩记录" />
          <StateBlock
            v-else-if="!filteredScores.length"
            state="empty"
            :message="`该学期暂无成绩记录（${selectedTerm}）`"
          />

          <view v-for="item in filteredScores" :key="item.id" class="score">
            <view class="score__head">
              <text class="score__name">{{ formatText(item.courseName) }}</text>
              <view class="score__value">
                <text class="score__number">{{ formatScore(item.score) }}</text>
                <text
                  v-if="passLabel(item.score)"
                  class="score__pass"
                  :class="passLabel(item.score) === '及格' ? 'score__pass--ok' : 'score__pass--fail'"
                  :aria-label="`成绩判定：${passLabel(item.score)}`"
                >
                  {{ passLabel(item.score) }}
                </text>
              </view>
            </view>
            <view class="score__meta">
              <text class="score__meta-text">学分：{{ formatCredit(item.credit) }}</text>
              <text class="score__meta-text">学期：{{ formatText(item.examTerm) }}</text>
            </view>
            <text class="score__remark text-secondary">备注：{{ formatText(item.remark) }}</text>
          </view>
        </view>
      </template>
    </template>
  </view>
</template>

<style lang="scss" scoped>
.stat-grid {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
}

.picker {
  min-width: 320rpx;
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

.score {
  padding: 20rpx 0;
  border-bottom: 1rpx solid $color-border;

  &:last-child {
    border-bottom: none;
  }
}

.score__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}

.score__name {
  flex: 1;
  font-size: 30rpx;
  font-weight: 600;
  color: $color-text;
  word-break: break-all;
  padding-right: 16rpx;
}

.score__value {
  display: flex;
  align-items: center;
}

.score__number {
  font-size: 36rpx;
  font-weight: 600;
  color: $color-text;
}

.score__pass {
  margin-left: 12rpx;
  font-size: 22rpx;
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
}

.score__pass--ok {
  color: #0f7b52;
  background-color: #e6f6ee;
}

.score__pass--fail {
  color: #b3261e;
  background-color: #fdeceb;
}

.score__meta {
  display: flex;
  flex-wrap: wrap;
  margin-top: 8rpx;
}

.score__meta-text {
  font-size: 24rpx;
  color: $color-text-secondary;
  margin-right: 24rpx;
}

.score__remark {
  display: block;
  margin-top: 4rpx;
  font-size: 24rpx;
  word-break: break-all;
}
</style>
