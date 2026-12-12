<script setup lang="ts">
/**
 * 课表页（FR-5）：以星期为分组维度展示本人已选课程。
 * - 服务端按登录账号 `refId` 限定数据范围，前端不传任何归属参数（FR-5.6 只读）；
 * - 一门课程的多段上课时间展开为多条，分属不同星期（FR-5.2）；
 * - `weekday` 越界降级为「周{weekday}」，不抛错（FR-5.3）；
 * - 无排课课程单列「未排课」分组，信息不丢失。
 */
import { computed, ref } from 'vue'
import { onPullDownRefresh, onShow } from '@dcloudio/uni-app'
import AppHeader from '@/components/AppHeader.vue'
import StateBlock from '@/components/StateBlock.vue'
import { myCourses } from '@/api/course'
import { ApiError } from '@/api/request'
import type { CourseSchedule, MyCourse } from '@/types'
import { courseTypeLabel, weekdayLabel } from '@/utils/constants'
import { errorMessage, formatCredit, formatText } from '@/utils/format'
import { ensureLoggedIn } from '@/utils/navigate'

interface ScheduleEntry {
  key: string
  weekday: number | null
  startSection: number | null
  endSection: number | null
  course: MyCourse
}

interface WeekdayGroup {
  key: string
  label: string
  order: number
  entries: ScheduleEntry[]
}

const courses = ref<MyCourse[]>([])
const state = ref<'loading' | 'ok' | 'empty' | 'error'>('loading')
const errorText = ref('')
const forbiddenMessage = ref('')

/** 分组：星期 1–7 升序 → 越界「其他」→ 未排课。 */
const groups = computed<WeekdayGroup[]>(() => {
  const map = new Map<string, WeekdayGroup>()

  function push(group: WeekdayGroup, entry: ScheduleEntry): void {
    const existing = map.get(group.key)
    if (existing) {
      existing.entries.push(entry)
    } else {
      map.set(group.key, { ...group, entries: [entry] })
    }
  }

  courses.value.forEach((course, index) => {
    const schedules: CourseSchedule[] = Array.isArray(course.schedules) ? course.schedules : []
    if (!schedules.length) {
      push(
        { key: 'unscheduled', label: '未排课', order: 99, entries: [] },
        { key: `unscheduled-${course.courseId}-${index}`, weekday: null, startSection: null, endSection: null, course }
      )
      return
    }
    schedules.forEach((schedule, scheduleIndex) => {
      const weekday = schedule.weekday
      const inRange = weekday !== null && weekday !== undefined && weekday >= 1 && weekday <= 7
      push(
        inRange
          ? { key: `w${weekday}`, label: weekdayLabel(weekday), order: Number(weekday), entries: [] }
          : { key: `w-other-${weekday ?? 'null'}`, label: weekday === null || weekday === undefined ? '其他' : weekdayLabel(weekday), order: 8, entries: [] },
        {
          key: `s-${course.courseId}-${scheduleIndex}`,
          weekday: weekday ?? null,
          startSection: schedule.startSection ?? null,
          endSection: schedule.endSection ?? null,
          course
        }
      )
    })
  })

  return Array.from(map.values())
    .map((group) => ({
      ...group,
      entries: group.entries.sort(
        (a, b) => (a.startSection ?? 0) - (b.startSection ?? 0) || String(a.course.courseName ?? '').localeCompare(String(b.course.courseName ?? ''))
      )
    }))
    .sort((a, b) => a.order - b.order || String(a.label).localeCompare(String(b.label)))
})

function sectionText(entry: ScheduleEntry): string {
  if (entry.startSection === null) {
    return '节次未排'
  }
  if (entry.endSection === null || entry.endSection === entry.startSection) {
    return `第 ${entry.startSection} 节`
  }
  return `第 ${entry.startSection}-${entry.endSection} 节`
}

async function load(): Promise<void> {
  state.value = 'loading'
  errorText.value = ''
  forbiddenMessage.value = ''
  try {
    const result = await myCourses()
    courses.value = Array.isArray(result) ? result : []
    state.value = courses.value.length ? 'ok' : 'empty'
  } catch (err) {
    courses.value = []
    if (err instanceof ApiError && err.code === 403) {
      forbiddenMessage.value = errorMessage(err, '无权访问该数据')
      state.value = 'error'
      return
    }
    state.value = 'error'
    errorText.value = errorMessage(err, '课表加载失败，请重试')
  }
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
    <AppHeader title="我的课表" />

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
      <StateBlock v-else-if="state === 'empty'" state="empty" message="本学期暂无已选课程" />

      <view v-for="group in groups" :key="group.key" class="panel">
        <text class="panel__title" aria-role="heading">{{ group.label }}</text>

        <view v-for="entry in group.entries" :key="entry.key" class="lesson">
          <view class="lesson__head">
            <text class="lesson__section">{{ sectionText(entry) }}</text>
            <text class="lesson__semester text-secondary">{{ formatText(entry.course.semester) }}</text>
          </view>
          <text class="lesson__name">{{ formatText(entry.course.courseName) }}</text>
          <view class="lesson__meta">
            <text class="lesson__meta-text">教师：{{ formatText(entry.course.teacherName) }}</text>
            <text class="lesson__meta-text">学分：{{ formatCredit(entry.course.credit) }}</text>
            <text class="lesson__meta-text">
              类型：{{ courseTypeLabel(entry.course.courseType, entry.course.courseTypeLabel) || '—' }}
            </text>
          </view>
        </view>
      </view>
    </template>
  </view>
</template>

<style lang="scss" scoped>
.lesson {
  padding: 20rpx 0;
  border-bottom: 1rpx solid $color-border;

  &:last-child {
    border-bottom: none;
  }
}

.lesson__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.lesson__section {
  font-size: 28rpx;
  font-weight: 600;
  color: $color-primary;
}

.lesson__semester {
  font-size: 24rpx;
}

.lesson__name {
  display: block;
  margin-top: 8rpx;
  font-size: 30rpx;
  font-weight: 600;
  color: $color-text;
  word-break: break-all;
}

.lesson__meta {
  display: flex;
  flex-wrap: wrap;
  margin-top: 8rpx;
}

.lesson__meta-text {
  font-size: 24rpx;
  color: $color-text-secondary;
  margin-right: 24rpx;
}
</style>
