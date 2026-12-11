<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { dropEnrollment, enrollCourse, listAvailableCourses } from '@/api/enrollment'
import { type ListQuery, useListPage } from '@/composables/useListPage'
import { confirmAction } from '@/composables/useConfirm'
import { COURSE_TYPE, dictLabel } from '@/utils/constants'
import { DASH, formatCount, formatDateTime } from '@/utils/format'
import PageHeader from '@/components/PageHeader.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import type { EnrollableCourse, PageResult } from '@/types'

/**
 * 选课中心（PG-10，design.md v2.0 §7.5.1）。
 *
 * 可选性与不可选原因**完全由服务端裁决**（`enrollable` / `reason`），前端不自行判定规则
 * （FR-ENR-01/02、D-8）：不可选课程直接展示服务端 reason 文案并禁用按钮。
 */

/**
 * 「已选」判定：服务端返回本人在该课程上的选课记录 id（`enrollmentId`）即为已选；
 * 兼容服务端以 `reason === '已选'` 表达的情形（design §7.5.1 判定顺序第 4 项）。
 * 用记录 id 判定而非仅看 reason，可在选课窗口关闭后仍正确显示「已选/退课」（FR-ENR-06）。
 */
const ENROLLED_REASON = '已选'

type CourseState = 'enrolled' | 'available' | 'unavailable'

interface EnrollmentQuery extends ListQuery {
  keyword?: string
  status?: CourseState
}

const STATE_META: Record<CourseState, { label: string; tagType: 'success' | 'primary' | 'info' }> = {
  enrolled: { label: '已选', tagType: 'success' },
  available: { label: '可选', tagType: 'primary' },
  unavailable: { label: '不可选', tagType: 'info' }
}

function stateOf(row: EnrollableCourse): CourseState {
  if (enrollmentIdOf(row) !== null || row.reason === ENROLLED_REASON) {
    return 'enrolled'
  }
  return row.enrollable ? 'available' : 'unavailable'
}

const {
  query,
  list,
  total,
  loading,
  error,
  load,
  search,
  reset,
  changePage,
  changeSize
} = useListPage<EnrollableCourse, EnrollmentQuery>({
  createQuery: () => ({ page: 1, size: 10, keyword: '', status: undefined }),
  fetcher: async (q): Promise<PageResult<EnrollableCourse>> => {
    // 服务端 `/enrollments/available` 返回全量数组且不分页，此处按条件过滤后再本地分页，
    // 以保持列表页统一的分页/检索交互（§8.7.2）。
    const all = await listAvailableCourses()
    const keyword = (q.keyword ?? '').trim()
    const filtered = all.filter((item) => {
      if (keyword && !(item.courseName.includes(keyword) || item.courseNo.includes(keyword))) {
        return false
      }
      if (q.status && stateOf(item) !== q.status) {
        return false
      }
      return true
    })
    const start = (q.page - 1) * q.size
    return {
      records: filtered.slice(start, start + q.size),
      total: filtered.length,
      page: q.page,
      size: q.size
    }
  }
})

const hasFilter = computed(() => Boolean(query.keyword) || query.status !== undefined)

/** 同一时刻只允许一个选课/退课请求（FR-IX-05 / FR-ENR-04）。 */
const workingCourseId = ref<number | null>(null)

function capacityLimit(row: EnrollableCourse): number {
  return row.capacity ?? 0
}

/** 容量进度文案：capacity 为 0 表示不限（PG-08/PG-10）。 */
function capacityText(row: EnrollableCourse): string {
  const selected = formatCount(row.selectedCount ?? 0)
  const cap = capacityLimit(row)
  return `已选 ${selected} / ${cap > 0 ? formatCount(cap) : '不限'}`
}

function capacityPercent(row: EnrollableCourse): number {
  const cap = capacityLimit(row)
  if (cap <= 0) {
    return 0
  }
  return Math.min(Math.round(((row.selectedCount ?? 0) / cap) * 100), 100)
}

/** 选课窗口：两端均未配置表示不限制；单端缺失按「—」呈现（FR-FMT-01）。 */
function windowText(row: EnrollableCourse): string {
  if (!row.enrollStart && !row.enrollEnd) {
    return '不限制'
  }
  return `${formatDateTime(row.enrollStart)} ~ ${formatDateTime(row.enrollEnd)}`
}

function courseTypeText(row: EnrollableCourse): string {
  return row.courseTypeLabel || dictLabel(COURSE_TYPE, row.courseType)
}

/**
 * 退课需要选课记录 id：`GET /enrollments/available` 返回的 `enrollmentId`
 * 即本人在该课程上的有效选课记录（为空表示未选）。
 */
function enrollmentIdOf(row: EnrollableCourse): number | null {
  const candidate = row.enrollmentId
  return typeof candidate === 'number' && candidate > 0 ? candidate : null
}

async function handleEnroll(row: EnrollableCourse): Promise<void> {
  if (workingCourseId.value !== null) {
    return
  }
  const ok = await confirmAction(`确认选择《${row.courseName}》？`, {
    title: '选课',
    confirmText: '选课',
    type: 'info'
  })
  if (!ok) {
    return
  }
  workingCourseId.value = row.courseId
  try {
    await enrollCourse(row.courseId)
    ElMessage.success('选课成功')
  } catch {
    // 失败原因（课程已满 / 时间冲突 / 选课已结束等）由请求层统一提示（FR-ENR-02）。
  } finally {
    workingCourseId.value = null
    // 无论成功或失败都刷新，保持容量与可选状态与最新一致（FR-ENR-04）。
    await load()
  }
}

async function handleDrop(row: EnrollableCourse): Promise<void> {
  if (workingCourseId.value !== null) {
    return
  }
  const ok = await confirmAction(`确认退选《${row.courseName}》？退课后名额将释放`, {
    title: '退选课程',
    confirmText: '退课'
  })
  if (!ok) {
    return
  }
  const enrollmentId = enrollmentIdOf(row)
  if (enrollmentId === null) {
    ElMessage.warning('未获取到选课记录编号，暂时无法退课，请刷新页面后重试或联系管理员')
    return
  }
  workingCourseId.value = row.courseId
  try {
    await dropEnrollment(enrollmentId)
    ElMessage.success('退课成功')
  } catch {
    // 失败原因由请求层统一提示。
  } finally {
    workingCourseId.value = null
    await load()
  }
}

onMounted(load)
</script>

<template>
  <div class="page-card">
    <PageHeader title="选课中心" description="查看面向你开放的可选课程，在线选课与退课；不可选原因以服务端判定为准。">
      <template #actions>
        <el-button :icon="'Refresh'" :loading="loading" @click="load">刷新</el-button>
      </template>
    </PageHeader>

    <div class="page-toolbar" role="search">
      <el-input
        v-model="query.keyword"
        class="toolbar-field"
        placeholder="按课程名称 / 编号搜索"
        clearable
        aria-label="按课程名称或编号搜索"
        :prefix-icon="'Search'"
        @keyup.enter="search"
        @clear="search"
      />
      <el-select
        v-model="query.status"
        class="toolbar-field-sm"
        placeholder="全部状态"
        clearable
        aria-label="按选课状态筛选"
      >
        <el-option label="可选" value="available" />
        <el-option label="已选" value="enrolled" />
        <el-option label="不可选" value="unavailable" />
      </el-select>
      <el-button type="primary" :icon="'Search'" @click="search">查询</el-button>
      <el-button :icon="'Refresh'" @click="reset">重置</el-button>
    </div>

    <AsyncBlock :error="error" @retry="load">
      <section class="table-scroll" role="region" aria-label="可选课程列表">
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column prop="courseName" label="课程名称" min-width="160" show-overflow-tooltip />
          <el-table-column label="课程编号" width="130">
            <template #default="{ row }">
              <span class="mono">{{ row.courseNo || DASH }}</span>
            </template>
          </el-table-column>
          <el-table-column label="任课教师" width="120">
            <template #default="{ row }">{{ row.teacherName || DASH }}</template>
          </el-table-column>
          <el-table-column label="学分" width="80" align="center">
            <template #default="{ row }">{{ row.credit ?? DASH }}</template>
          </el-table-column>
          <el-table-column label="学期" width="130">
            <template #default="{ row }">{{ row.semester || DASH }}</template>
          </el-table-column>
          <el-table-column label="类型" width="90">
            <template #default="{ row }">{{ courseTypeText(row) }}</template>
          </el-table-column>
          <el-table-column label="容量" min-width="170">
            <template #default="{ row }">
              <div class="capacity-cell">
                <el-progress
                  v-if="capacityLimit(row) > 0"
                  :percentage="capacityPercent(row)"
                  :stroke-width="10"
                  :show-text="false"
                  class="capacity-bar"
                  aria-hidden="true"
                />
                <span class="capacity-text mono">{{ capacityText(row) }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="选课窗口" min-width="220">
            <template #default="{ row }">{{ windowText(row) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="140">
            <template #default="{ row }">
              <el-tag :type="STATE_META[stateOf(row)].tagType" size="small" effect="plain">
                {{ STATE_META[stateOf(row)].label }}
              </el-tag>
              <div v-if="stateOf(row) === 'unavailable' && row.reason" class="state-reason">
                {{ row.reason }}
              </div>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="110" fixed="right" align="center">
            <template #default="{ row }">
              <el-button
                v-if="stateOf(row) === 'enrolled'"
                link
                type="danger"
                :loading="workingCourseId === row.courseId"
                :aria-label="`退选 ${row.courseName}`"
                @click="handleDrop(row)"
              >
                退课
              </el-button>
              <el-button
                v-else-if="stateOf(row) === 'available'"
                link
                type="primary"
                :loading="workingCourseId === row.courseId"
                :aria-label="`选择课程 ${row.courseName}`"
                @click="handleEnroll(row)"
              >
                选课
              </el-button>
              <el-button
                v-else
                link
                disabled
                :aria-label="`${row.courseName} 不可选：${row.reason || '不满足选课条件'}`"
              >
                选课
              </el-button>
            </template>
          </el-table-column>
          <template #empty>
            <TableEmpty
              :loading="loading"
              :filtered="hasFilter"
              empty-text="暂无可选课程"
              filtered-text="没有符合条件的课程"
              @clear="reset"
            />
          </template>
        </el-table>
      </section>
    </AsyncBlock>

    <div class="pagination-bar">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next, jumper"
        background
        aria-label="可选课程分页"
        @current-change="changePage"
        @size-change="changeSize"
      />
    </div>
  </div>
</template>

<style scoped>
.capacity-cell {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.capacity-bar {
  width: 100%;
}

.capacity-text {
  font-size: 12px;
  color: var(--sms-muted);
}

.state-reason {
  margin-top: 4px;
  font-size: 12px;
  color: var(--sms-muted);
}
</style>
