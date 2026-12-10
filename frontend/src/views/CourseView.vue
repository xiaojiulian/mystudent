<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { createCourse, deleteCourse, pageCourses, updateCourse } from '@/api/course'
import { teacherOptions } from '@/api/teacher'
import { useUserStore } from '@/store/user'
import type { Course, CourseForm, OptionItem } from '@/types'

const userStore = useUserStore()

const loading = ref(false)
const list = ref<Course[]>([])
const total = ref(0)
const teachers = ref<OptionItem[]>([])

const query = reactive({
  page: 1,
  size: 10,
  keyword: '',
  semester: '',
  teacherId: undefined as number | undefined,
  courseType: undefined as number | undefined
})

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()

const emptyForm = (): CourseForm => ({
  courseNo: '',
  courseName: '',
  credit: 3,
  hours: 48,
  teacherId: undefined,
  semester: '2024-2025-1',
  courseType: 1
})

const form = reactive<CourseForm>(emptyForm())

const rules: FormRules = {
  courseNo: [{ required: true, message: '请输入课程编号', trigger: 'blur' }],
  courseName: [{ required: true, message: '请输入课程名称', trigger: 'blur' }],
  credit: [{ required: true, message: '请输入学分', trigger: 'blur' }],
  hours: [{ required: true, message: '请输入学时', trigger: 'blur' }],
  semester: [{ required: true, message: '请输入学期', trigger: 'blur' }]
}

const semesterOptions = ['2024-2025-1', '2024-2025-2', '2025-2026-1', '2025-2026-2']
const typeOptions = [
  { value: 1, label: '必修' },
  { value: 2, label: '选修' }
]

async function loadList(): Promise<void> {
  loading.value = true
  try {
    const result = await pageCourses({
      page: query.page,
      size: query.size,
      keyword: query.keyword || undefined,
      semester: query.semester || undefined,
      teacherId: query.teacherId,
      courseType: query.courseType
    })
    list.value = result.records
    total.value = result.total
  } finally {
    loading.value = false
  }
}

async function loadTeachers(): Promise<void> {
  teachers.value = await teacherOptions()
}

function handleSearch(): void {
  query.page = 1
  loadList()
}

function handleReset(): void {
  query.keyword = ''
  query.semester = ''
  query.teacherId = undefined
  query.courseType = undefined
  query.page = 1
  loadList()
}

function openCreate(): void {
  editingId.value = null
  Object.assign(form, emptyForm())
  formRef.value?.clearValidate()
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
  dialogVisible.value = true
}

async function handleSubmit(): Promise<void> {
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  saving.value = true
  try {
    if (editingId.value) {
      await updateCourse(editingId.value, { ...form })
      ElMessage.success('修改成功')
    } else {
      await createCourse({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    await loadList()
  } finally {
    saving.value = false
  }
}

async function handleDelete(row: Course): Promise<void> {
  await ElMessageBox.confirm(`确认删除课程「${row.courseName}」？`, '删除确认', { type: 'warning' })
  await deleteCourse(row.id)
  ElMessage.success('删除成功')
  if (list.value.length === 1 && query.page > 1) {
    query.page -= 1
  }
  await loadList()
}

onMounted(async () => {
  await Promise.all([loadList(), loadTeachers()])
})
</script>

<template>
  <div class="page-card">
    <div class="page-toolbar">
      <el-input
        v-model="query.keyword"
        placeholder="按课程名称 / 编号搜索"
        clearable
        style="width: 230px"
        :prefix-icon="'Search'"
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      />
      <el-select v-model="query.semester" placeholder="全部学期" clearable style="width: 160px">
        <el-option v-for="item in semesterOptions" :key="item" :label="item" :value="item" />
      </el-select>
      <el-select v-model="query.teacherId" placeholder="全部教师" clearable filterable style="width: 170px">
        <el-option v-for="item in teachers" :key="item.id" :label="item.label" :value="item.id" />
      </el-select>
      <el-select v-model="query.courseType" placeholder="全部类型" clearable style="width: 130px">
        <el-option v-for="item in typeOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-button type="primary" :icon="'Search'" @click="handleSearch">查询</el-button>
      <el-button :icon="'Refresh'" @click="handleReset">重置</el-button>
      <div class="spacer"></div>
      <el-button type="primary" :icon="'Plus'" @click="openCreate">新增课程</el-button>
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column prop="courseNo" label="课程编号" width="110" />
      <el-table-column prop="courseName" label="课程名称" min-width="160" />
      <el-table-column prop="credit" label="学分" width="80" align="center" />
      <el-table-column prop="hours" label="学时" width="80" align="center" />
      <el-table-column prop="teacherName" label="授课教师" width="110" />
      <el-table-column prop="semester" label="学期" width="130" />
      <el-table-column label="类型" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="row.courseType === 1 ? 'primary' : 'warning'" size="small" effect="plain">
            {{ row.courseType === 1 ? '必修' : '选修' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="150" fixed="right" align="center">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-if="userStore.isAdmin" link type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-bar">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next, jumper"
        background
        @current-change="loadList"
        @size-change="handleSearch"
      />
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑课程' : '新增课程'"
      width="600px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="课程编号" prop="courseNo">
              <el-input v-model="form.courseNo" placeholder="如 CS101" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="课程名称" prop="courseName">
              <el-input v-model="form.courseName" placeholder="如 数据结构" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="学分" prop="credit">
              <el-input-number v-model="form.credit" :min="0.5" :max="20" :step="0.5" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="学时" prop="hours">
              <el-input-number v-model="form.hours" :min="1" :max="300" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="授课教师">
              <el-select v-model="form.teacherId" placeholder="请选择教师" clearable filterable style="width: 100%">
                <el-option v-for="item in teachers" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="学期" prop="semester">
              <el-select v-model="form.semester" filterable allow-create style="width: 100%">
                <el-option v-for="item in semesterOptions" :key="item" :label="item" :value="item" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="课程类型">
              <el-radio-group v-model="form.courseType">
                <el-radio v-for="item in typeOptions" :key="item.value" :value="item.value">
                  {{ item.label }}
                </el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>
