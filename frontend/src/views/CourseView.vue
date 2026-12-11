<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { createCourse, deleteCourse, pageCourses, updateCourse } from '@/api/course'
import { teacherOptions } from '@/api/teacher'
import { useUserStore } from '@/store/user'
import { useListPage } from '@/composables/useListPage'
import { confirmAction } from '@/composables/useConfirm'
import { COURSE_TYPE, dictItem } from '@/utils/constants'
import { errorMessage } from '@/utils/format'
import { focusFirstInvalidField } from '@/utils/a11y'
import PageHeader from '@/components/PageHeader.vue'
import FormDialog from '@/components/FormDialog.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import type { Course, CourseForm, CourseQuery, OptionItem } from '@/types'

const userStore = useUserStore()

const teachers = ref<OptionItem[]>([])

const emptyForm = (): CourseForm => ({
  courseNo: '',
  courseName: '',
  credit: 3,
  hours: 48,
  teacherId: undefined,
  semester: '',
  courseType: 1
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
  semester: [{ required: true, message: '请选择学期', trigger: 'change' }]
}

const semesterOptions = ['2024-2025-1', '2024-2025-2', '2025-2026-1', '2025-2026-2']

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
    courseType: row.courseType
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
          <el-table-column label="操作" width="160" fixed="right" align="center">
            <template #default="{ row }">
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
      :design-width="600"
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
        </el-row>
      </el-form>
    </FormDialog>
  </div>
</template>
