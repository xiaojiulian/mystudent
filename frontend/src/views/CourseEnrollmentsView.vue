<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getCourse, listCourseEnrollments } from '@/api/course'
import { dropEnrollment } from '@/api/enrollment'
import { useUserStore } from '@/store/user'
import { confirmAction } from '@/composables/useConfirm'
import { DASH, errorMessage, formatCount, formatDateTime } from '@/utils/format'
import { saveBlob, timestampedName } from '@/utils/download'
import PageHeader from '@/components/PageHeader.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import type { Course, Enrollment } from '@/types'

/**
 * 选课名单（PG-11，design §7.5.2）。
 * - 统计头：容量 / 已选人数 / 剩余名额（capacity 为 0 表示不限）；
 * - 名单筛选（关键字 / 班级 / 状态）在前端按接口返回数据过滤；
 * - 导出名单：后端无该接口，前端生成 CSV（附 BOM，Excel 可直接打开）；
 * - 管理员可「代退」（二次确认，确认按钮文案「退课」）。
 */
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const courseId = computed(() => {
  const raw = route.params.id
  const id = Number(Array.isArray(raw) ? raw[0] : raw)
  return Number.isFinite(id) && id > 0 ? id : null
})

const course = ref<Course | null>(null)
const enrollments = ref<Enrollment[]>([])
const loading = ref(false)
const error = ref('')

const keyword = ref('')
const clazzFilter = ref<string | undefined>(undefined)
const statusFilter = ref<number | undefined>(undefined)

const page = ref(1)
const size = ref(10)

const description = computed(() => {
  const current = course.value
  if (!current) {
    return '查看课程的选课学生名单，可筛选与导出。'
  }
  return `课程「${current.courseName}」（${current.courseNo}）的选课学生名单。`
})

/** 状态中文名：优先取服务端 statusLabel，回退本地映射（1 已选 / 2 已退）。 */
function statusLabel(row: Enrollment): string {
  if (row.statusLabel) {
    return row.statusLabel
  }
  return row.status === 2 ? '已退' : '已选'
}

function statusTagType(row: Enrollment): 'success' | 'info' {
  return row.status === 2 ? 'info' : 'success'
}

const hasFilter = computed(
  () => Boolean(keyword.value) || clazzFilter.value !== undefined || statusFilter.value !== undefined
)

/** 班级筛选选项：取自接口返回名单中的班级名（去重）。 */
const clazzNames = computed(() =>
  Array.from(
    new Set(enrollments.value.map((item) => item.clazzName).filter((name): name is string => Boolean(name)))
  )
)

const filtered = computed(() =>
  enrollments.value.filter((item) => {
    const kw = keyword.value.trim()
    if (kw) {
      const hit = (item.studentName ?? '').includes(kw) || (item.studentNo ?? '').includes(kw)
      if (!hit) {
        return false
      }
    }
    if (clazzFilter.value !== undefined && item.clazzName !== clazzFilter.value) {
      return false
    }
    if (statusFilter.value !== undefined && item.status !== statusFilter.value) {
      return false
    }
    return true
  })
)

const paged = computed(() => filtered.value.slice((page.value - 1) * size.value, page.value * size.value))

const capacity = computed(() => course.value?.capacity ?? 0)
// 已选人数优先取课程返回的 selectedCount，缺失时按名单中「已选」状态兜底统计。
const selectedCount = computed(
  () => course.value?.selectedCount ?? enrollments.value.filter((item) => item.status === 1).length
)
const capacityText = computed(() => (capacity.value > 0 ? formatCount(capacity.value) : '不限'))
const remainingText = computed(() => {
  if (capacity.value <= 0) {
    return '不限'
  }
  return formatCount(Math.max(capacity.value - selectedCount.value, 0))
})

async function load(): Promise<void> {
  const id = courseId.value
  if (id === null) {
    error.value = '缺少课程标识，请从课程列表进入'
    return
  }
  loading.value = true
  error.value = ''
  try {
    const [detail, list] = await Promise.all([getCourse(id), listCourseEnrollments(id)])
    course.value = detail
    enrollments.value = list
    if (page.value > 1 && paged.value.length === 0) {
      page.value = 1
    }
  } catch (err) {
    error.value = errorMessage(err, '选课名单加载失败，请重试')
    course.value = null
    enrollments.value = []
  } finally {
    loading.value = false
  }
}

function resetFilters(): void {
  keyword.value = ''
  clazzFilter.value = undefined
  statusFilter.value = undefined
}

function handleSizeChange(): void {
  page.value = 1
}

/** 导出名单：后端未提供该接口，此处由前端拼 CSV（含 BOM）。 */
function exportCsv(): void {
  const rows = filtered.value
  if (!rows.length) {
    ElMessage.warning('当前条件下没有可导出的数据')
    return
  }
  const header = ['学号', '姓名', '班级', '选课时间', '状态'].join(',')
  const escape = (value: unknown) => `"${String(value ?? '').replace(/"/g, '""')}"`
  const lines = rows.map((row) =>
    [row.studentNo ?? '', row.studentName ?? '', row.clazzName ?? '', row.enrollTime ?? '', statusLabel(row)]
      .map(escape)
      .join(',')
  )
  const csv = `﻿${[header, ...lines].join('\r\n')}`
  saveBlob(new Blob([csv], { type: 'text/csv;charset=utf-8' }), timestampedName('选课名单', 'csv'))
  ElMessage.success(`已导出 ${formatCount(rows.length)} 条记录`)
}

async function handleDrop(row: Enrollment): Promise<void> {
  const name = row.studentName ?? row.studentNo ?? ''
  const ok = await confirmAction(`确认将「${name}」从本课程退课？退课后名额将释放。`, {
    title: '代退选课',
    confirmText: '退课'
  })
  if (!ok) {
    return
  }
  try {
    await dropEnrollment(row.id)
    ElMessage.success('已退课')
    await load()
  } catch {
    // 失败原因由请求层提示
  }
}

function goBack(): void {
  router.back()
}

watch([keyword, clazzFilter, statusFilter], () => {
  page.value = 1
})

onMounted(load)
</script>

<template>
  <div class="page-card">
    <PageHeader title="选课名单" :description="description">
      <template #actions>
        <el-button :icon="'Back'" @click="goBack">返回</el-button>
        <el-button :icon="'Download'" :disabled="!filtered.length" @click="exportCsv">导出名单</el-button>
      </template>
    </PageHeader>

    <AsyncBlock :error="error" :loading="loading" min-height="220px" @retry="load">
      <div v-if="course">
        <dl class="stats-row">
          <div class="stat-item">
            <dt>选课容量</dt>
            <dd class="mono">{{ capacityText }}</dd>
          </div>
          <div class="stat-item">
            <dt>已选人数</dt>
            <dd class="mono">{{ formatCount(selectedCount) }}</dd>
          </div>
          <div class="stat-item">
            <dt>剩余名额</dt>
            <dd class="mono">{{ remainingText }}</dd>
          </div>
        </dl>

        <div class="page-toolbar" role="search">
          <el-input
            v-model="keyword"
            class="toolbar-field"
            placeholder="按姓名 / 学号搜索"
            clearable
            aria-label="按学生姓名或学号搜索"
            :prefix-icon="'Search'"
          />
          <el-select
            v-model="clazzFilter"
            class="toolbar-field-sm"
            placeholder="全部班级"
            clearable
            aria-label="按班级筛选"
          >
            <el-option v-for="name in clazzNames" :key="name" :label="name" :value="name" />
          </el-select>
          <el-select
            v-model="statusFilter"
            class="toolbar-field-sm"
            placeholder="全部状态"
            clearable
            aria-label="按选课状态筛选"
          >
            <el-option label="已选" :value="1" />
            <el-option label="已退" :value="2" />
          </el-select>
          <el-button v-if="hasFilter" :icon="'Refresh'" @click="resetFilters">重置</el-button>
        </div>

        <section class="table-scroll" role="region" aria-label="选课名单">
          <el-table :data="paged" border stripe>
            <el-table-column prop="studentNo" label="学号" width="140">
              <template #default="{ row }">
                <span class="mono">{{ row.studentNo || DASH }}</span>
              </template>
            </el-table-column>
            <el-table-column label="姓名" width="120">
              <template #default="{ row }">{{ row.studentName || DASH }}</template>
            </el-table-column>
            <el-table-column label="班级" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ row.clazzName || '未分班' }}</template>
            </el-table-column>
            <el-table-column label="选课时间" width="170">
              <template #default="{ row }">{{ formatDateTime(row.enrollTime) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="100" align="center">
              <template #default="{ row }">
                <el-tag :type="statusTagType(row)" size="small" effect="plain">{{ statusLabel(row) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column v-if="userStore.isAdmin" label="操作" width="110" fixed="right" align="center">
              <template #default="{ row }">
                <el-button
                  link
                  type="danger"
                  :disabled="row.status === 2"
                  :aria-label="`代退 ${row.studentName || row.studentNo}`"
                  @click="handleDrop(row)"
                >
                  代退
                </el-button>
              </template>
            </el-table-column>
            <template #empty>
              <TableEmpty
                :filtered="hasFilter"
                empty-text="本课程暂无选课记录"
                filtered-text="没有符合条件的选课记录"
                @clear="resetFilters"
              />
            </template>
          </el-table>
        </section>

        <div class="pagination-bar">
          <el-pagination
            v-model:current-page="page"
            v-model:page-size="size"
            :total="filtered.length"
            :page-sizes="[10, 20, 50]"
            layout="total, sizes, prev, pager, next"
            background
            aria-label="选课名单分页"
            @size-change="handleSizeChange"
          />
        </div>
      </div>
    </AsyncBlock>
  </div>
</template>

<style scoped>
.stats-row {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: 12px 20px;
  margin: 0 0 16px;
  padding: 12px 14px;
  background: var(--sms-bg);
  border-radius: var(--sms-radius);
}

.stat-item {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.stat-item dt {
  color: var(--sms-muted);
  font-size: 12px;
}

.stat-item dd {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
}

.table-scroll + .pagination-bar {
  margin-top: 16px;
}
</style>
