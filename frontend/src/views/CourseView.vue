<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { createCourse, deleteCourse, pageCourses, updateCourse } from '@/api/course'
import { teacherOptions } from '@/api/teacher'
import { useUserStore } from '@/store/user'
import { useListPage } from '@/composables/useListPage'
import { confirmAction } from '@/composables/useConfirm'
import { COURSE_TYPE, dictItem } from '@/utils/constants'
import { formatDateTime, errorMessage } from '@/utils/format'
import { focusFirstInvalidField } from '@/utils/a11y'
import PageHeader from '@/components/PageHeader.vue'
import FormDialog from '@/components/FormDialog.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import type { Course, CourseForm, CourseQuery, CourseSchedule, OptionItem } from '@/types'

const router = useRouter()
const userStore = useUserStore()

const teachers = ref<OptionItem[]>([])

const emptyForm = (): CourseForm => ({
  courseNo: '',
  courseName: '',
  credit: 3,
  hours: 48,
  teacherId: undefined,
  semester: '',
  courseType: 1,
  capacity: 0,
  enrollStart: undefined,
  enrollEnd: undefined,
  openGrades: '',
  schedules: []
})

const { query, list, total, loading, error, load, search, reset, changePage, changeSize, afterRemove } =
  useListPage<Course, CourseQuery>({
    createQuery: () => ({
      page: 1,
      size: 10,
      keyword: '',
      semester: '',
      teacherId: undefined,
      courseType: undefined
    }),
    fetcher: (q) =>
      pageCourses({
        page: q.page,
        size: q.size,
        keyword: q.keyword || undefined,
        semester: q.semester || undefined,
        teacherId: q.teacherId,
        courseType: q.courseType
      })
  })

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()
const form = reactive<CourseForm>(emptyForm())
let snapshot = JSON.stringify(form)

const dirty = computed(() => JSON.stringify(form) !== snapshot)
const hasFilter = computed(
  () =>
    Boolean(query.keyword) ||
    Boolean(query.semester) ||
    query.teacherId !== undefined ||
    query.courseType !== undefined
)

const rules: FormRules = {
  courseNo: [{ required: true, message: '请输入课程编号', trigger: 'blur' }],
  courseName: [{ required: true, message: '请输入课程名称', trigger: 'blur' }],
  credit: [{ required: true, message: '请输入学分', trigger: 'blur' }],
  hours: [{ required: true, message: '请输入学时', trigger: 'blur' }],
  semester: [{ required: true, message: '请选择学期', trigger: 'change' }],
  enrollEnd: [
    {
      validator: (_rule: unknown, value: string, callback: (error?: string | Error) => void) => {
        if (!value || !form.enrollStart) {
          callback()
          return
        }
        if (value <= form.enrollStart) {
          callback(new Error('结束时间必须晚于开始时间'))
          return
        }
        callback()
      },
      trigger: 'change'
    }
  ]
}

const semesterOptions = ['2024-2025-1', '2024-2025-2', '2025-2026-1', '2025-2026-2']

/** 开放年级候选：近 6 个入学年份（D-2，界面称「20xx 级」）。 */
const currentYear = new Date().getFullYear()
const gradeOptions = Array.from({ length: 6 }, (_, index) => currentYear - index)

const WEEKDAY_LABELS = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']

/**
 * 开放年级：表单以逗号分隔字符串存储（CourseForm.openGrades），此处用多选数字年份双向转换。
 */
const openGradesModel = computed<number[]>({
  get: () =>
    (form.openGrades ?? '')
      .split(',')
      .map((item) => Number(item.trim()))
      .filter((year) => Number.isFinite(year) && year > 0),
  set: (years: number[]) => {
    form.openGrades = years.length ? years.join(',') : ''
  }
})

/** 上课时间段（表单内可增删行）。 */
const scheduleRows = computed<CourseSchedule[]>(() => form.schedules ?? [])

function addSchedule(): void {
  const rows = form.schedules ?? (form.schedules = [])
  rows.push({ weekday: 1, startSection: 1, endSection: 2 })
}

function removeSchedule(index: number): void {
  if (form.schedules) {
    form.schedules.splice(index, 1)
  }
}

/** 多段上课时间展示文本：「周一 第1-2节」形式。 */
function scheduleText(list?: CourseSchedule[]): string {
  if (!list || !list.length) {
    return '未设置'
  }
  return list
    .map((item) => `${WEEKDAY_LABELS[item.weekday - 1] ?? `周${item.weekday}`} 第${item.startSection}-${item.endSection}节`)
    .join('、')
}

/** 容量 / 已选展示：capacity 为 0 表示不限。 */
function capacityText(row: Course): string {
  if (!row.capacity) {
    return '不限'
  }
  return `${row.selectedCount ?? 0}/${row.capacity}`
}

/** 选课窗口展示：两端都为空视为不限制。 */
function enrollWindowText(row: Course): string {
  if (!row.enrollStart && !row.enrollEnd) {
    return '不限制'
  }
  return `${formatDateTime(row.enrollStart)} ~ ${formatDateTime(row.enrollEnd)}`
}

/** 开放年级展示：空 = 全部年级。 */
function openGradesText(row: Course): string {
  const years = (row.openGrades ?? '').split(',').map((item) => item.trim()).filter(Boolean)
  return years.length ? years.map((year) => `${year} 级`).join('、') : '全部年级'
}

/** 上课时间段本地校验：开始 ≤ 结束，且同星期时间段不得重叠（FR-CRS-03 / E-04）。 */
function validateSchedules(): string | null {
  const rows = form.schedules ?? []
  for (const row of rows) {
    if (row.startSection > row.endSection) {
      return `上课时间：${WEEKDAY_LABELS[row.weekday - 1] ?? `周${row.weekday}`} 的开始节次不能大于结束节次`
    }
  }
  for (let i = 0; i < rows.length; i += 1) {
    for (let j = i + 1; j < rows.length; j += 1) {
      const a = rows[i]
      const b = rows[j]
      if (a.weekday === b.weekday && a.startSection <= b.endSection && b.startSection <= a.endSection) {
        return `上课时间冲突：${WEEKDAY_LABELS[a.weekday - 1] ?? `周${a.weekday}`} 存在重叠的节次`
      }
    }
  }
  return null
}

function openEnrollments(row: Course): void {
  router.push({ name: 'course-enrollments', params: { id: row.id } })
}

async function loadTeachers(): Promise<void> {
  try {
    teachers.value = await teacherOptions()
  } catch {
    // 选项失败不阻断列表
  }
}

function openCreate(): void {
  editingId.value = null
  Object.assign(form, emptyForm())
  formRef.value?.clearValidate()
  snapshot = JSON.stringify(form)
  dialogVisible.value = true
}

function openEdit(row: Course): void {
  editingId.value = row.id
  Object.assign(form, {
    courseNo: row.courseNo,
    courseName: row.courseName,
    credit: row.credit,
    hours: row.hours,
    teacherId: row.teacherId,
    semester: row.semester,
    courseType: row.courseType,
    capacity: row.capacity ?? 0,
    enrollStart: row.enrollStart,
    enrollEnd: row.enrollEnd,
    openGrades: row.openGrades ?? '',
    schedules: (row.schedules ?? []).map((item) => ({ ...item }))
  })
  formRef.value?.clearValidate()
  snapshot = JSON.stringify(form)
  dialogVisible.value = true
}

async function handleSubmit(): Promise<void> {
  if (!formRef.value || saving.value) {
    return
  }
  // 同步加锁：双击 / 回车连发时第二次进入即被拦截，避免重复提交（FR-IX-05 / AC-3）。
  saving.value = true
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    saving.value = false
    focusFirstInvalidField('.el-overlay-dialog')
    return
  }
  // 多段上课时间：本地校验（开始 ≤ 结束、同星期不重叠），失败就地提示（FR-CRS-03 / E-04）。
  const scheduleError = validateSchedules()
  if (scheduleError) {
    saving.value = false
    ElMessage.error(scheduleError)
    return
  }
  try {
    if (editingId.value) {
      await updateCourse(editingId.value, { ...form })
      ElMessage.success('修改成功')
    } else {
      await createCourse({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    await load()
  } catch {
    // 服务端原因已提示，保留弹窗
  } finally {
    saving.value = false
  }
}

async function handleDelete(row: Course): Promise<void> {
  const ok = await confirmAction(
    `确认删除课程「${row.courseName}」？已有成绩或选课的课程无法删除。`,
    { title: '删除课程', confirmText: '删除' }
  )
  if (!ok) {
    return
  }
  try {
    await deleteCourse(row.id)
    ElMessage.success('删除成功')
    await afterRemove()
  } catch (err) {
    ElMessage.error(errorMessage(err, '删除失败'))
  }
}

onMounted(async () => {
  await Promise.all([load(), loadTeachers()])
})
</script>

<template>
  <div class="page-card">
    <PageHeader title="课程管理" description="维护课程信息、学分学时与任课教师。">
      <template #actions>
        <el-button v-if="userStore.isAdmin" type="primary" :icon="'Plus'" @click="openCreate">
          新增课程
        </el-button>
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
      <el-select v-model="query.semester" class="toolbar-field-sm" placeholder="全部学期" clearable aria-label="按学期筛选">
        <el-option v-for="item in semesterOptions" :key="item" :label="item" :value="item" />
      </el-select>
      <el-select
        v-model="query.teacherId"
        class="toolbar-field-sm"
        placeholder="全部教师"
        clearable
        filterable
        aria-label="按任课教师筛选"
      >
        <el-option v-for="item in teachers" :key="item.id" :label="item.label" :value="item.id" />
      </el-select>
      <el-select v-model="query.courseType" class="toolbar-field-sm" placeholder="全部类型" clearable aria-label="按课程类型筛选">
        <el-option v-for="item in COURSE_TYPE" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-button type="primary" :icon="'Search'" @click="search">查询</el-button>
      <el-button :icon="'Refresh'" @click="reset">重置</el-button>
    </div>

    <AsyncBlock :error="error" @retry="load">
      <section class="table-scroll" role="region" aria-label="课程列表">
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column prop="courseNo" label="课程编号" width="120">
            <template #default="{ row }">
              <span class="mono">{{ row.courseNo }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="courseName" label="课程名称" min-width="160" show-overflow-tooltip />
          <el-table-column prop="credit" label="学分" width="80" align="center" />
          <el-table-column prop="hours" label="学时" width="80" align="center" />
          <el-table-column prop="teacherName" label="任课教师" width="110" />
          <el-table-column prop="semester" label="学期" width="130" />
          <el-table-column label="类型" width="90" align="center">
            <template #default="{ row }">
              <el-tag :type="dictItem(COURSE_TYPE, row.courseType)?.tagType ?? 'info'" size="small" effect="plain">
                {{ dictItem(COURSE_TYPE, row.courseType)?.label ?? '—' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="容量 / 已选" width="120" align="center">
            <template #default="{ row }">
              <span class="mono">{{ capacityText(row) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="选课窗口" width="230">
            <template #default="{ row }">{{ enrollWindowText(row) }}</template>
          </el-table-column>
          <el-table-column label="开放年级" min-width="140" show-overflow-tooltip>
            <template #default="{ row }">{{ openGradesText(row) }}</template>
          </el-table-column>
          <el-table-column label="上课时间" min-width="160" show-overflow-tooltip>
            <template #default="{ row }">{{ scheduleText(row.schedules) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="200" fixed="right" align="center">
            <template #default="{ row }">
              <el-button link type="primary" :aria-label="`查看 ${row.courseName} 的选课名单`" @click="openEnrollments(row)">
                名单
              </el-button>
              <el-button v-if="userStore.isAdmin" link type="primary" :aria-label="`编辑 ${row.courseName}`" @click="openEdit(row)">
                编辑
              </el-button>
              <el-button
                v-if="userStore.isAdmin"
                link
                type="danger"
                :aria-label="`删除 ${row.courseName}`"
                @click="handleDelete(row)"
              >
                删除
              </el-button>
            </template>
          </el-table-column>
          <template #empty>
            <TableEmpty
              :loading="loading"
              :filtered="hasFilter"
              empty-text="暂无课程数据"
              filtered-text="没有符合条件的课程"
              :create-text="userStore.isAdmin ? '新增课程' : undefined"
              @clear="reset"
              @create="openCreate"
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
        aria-label="课程列表分页"
        @current-change="changePage"
        @size-change="changeSize"
      />
    </div>

    <FormDialog
      v-model="dialogVisible"
      :title="editingId ? '编辑课程' : '新增课程'"
      :design-width="720"
      :dirty="dirty"
      :saving="saving"
      @confirm="handleSubmit"
    >
      <el-form ref="formRef" v-form-a11y :model="form" :rules="rules" label-width="90px">
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="课程编号" prop="courseNo">
              <el-input v-model="form.courseNo" placeholder="如 CS101" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="课程名称" prop="courseName">
              <el-input v-model="form.courseName" placeholder="如 数据结构" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="学分" prop="credit">
              <el-input-number v-model="form.credit" :min="0.5" :max="20" :step="0.5" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="学时" prop="hours">
              <el-input-number v-model="form.hours" :min="1" :max="300" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="任课教师">
              <el-select v-model="form.teacherId" placeholder="请选择教师" clearable filterable style="width: 100%">
                <el-option v-for="item in teachers" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="学期" prop="semester">
              <el-select v-model="form.semester" filterable allow-create style="width: 100%">
                <el-option v-for="item in semesterOptions" :key="item" :label="item" :value="item" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="课程类型">
              <el-radio-group v-model="form.courseType">
                <el-radio v-for="item in COURSE_TYPE" :key="item.value" :value="item.value">
                  {{ item.label }}
                </el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="选课容量">
              <el-input-number v-model="form.capacity" :min="0" :max="999" style="width: 100%" />
              <span class="field-hint text-muted">0 或留空表示不限</span>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="开放年级">
              <el-select
                v-model="openGradesModel"
                multiple
                clearable
                placeholder="不选表示全部年级"
                style="width: 100%"
              >
                <el-option v-for="year in gradeOptions" :key="year" :label="`${year} 级`" :value="year" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="选课开始">
              <el-date-picker
                v-model="form.enrollStart"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="不限"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="选课结束" prop="enrollEnd">
              <el-date-picker
                v-model="form.enrollEnd"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="不限"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="上课时间">
              <div class="schedule-editor">
                <div v-for="(item, index) in scheduleRows" :key="index" class="schedule-row">
                  <el-select v-model="item.weekday" :aria-label="`第 ${index + 1} 段星期`" style="width: 110px">
                    <el-option
                      v-for="(label, idx) in WEEKDAY_LABELS"
                      :key="label"
                      :label="label"
                      :value="idx + 1"
                    />
                  </el-select>
                  <span class="text-muted">第</span>
                  <el-input-number
                    v-model="item.startSection"
                    :min="1"
                    :max="12"
                    :aria-label="`第 ${index + 1} 段开始节次`"
                    style="width: 110px"
                  />
                  <span class="text-muted">-</span>
                  <el-input-number
                    v-model="item.endSection"
                    :min="1"
                    :max="12"
                    :aria-label="`第 ${index + 1} 段结束节次`"
                    style="width: 110px"
                  />
                  <span class="text-muted">节</span>
                  <el-button
                    link
                    type="danger"
                    :aria-label="`删除第 ${index + 1} 段上课时间`"
                    @click="removeSchedule(index)"
                  >
                    删除
                  </el-button>
                </div>
                <el-button :icon="'Plus'" @click="addSchedule">添加上课时间</el-button>
              </div>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    </FormDialog>
  </div>
</template>

<style scoped>
.field-hint {
  display: block;
  font-size: 12px;
  line-height: 1.4;
}

.schedule-editor {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
}

.schedule-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}
</style>
