<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { createClass, deleteClass, pageClasses, updateClass } from '@/api/clazz'
import { teacherOptions } from '@/api/teacher'
import { useUserStore } from '@/store/user'
import type { Clazz, ClazzForm, OptionItem } from '@/types'

const userStore = useUserStore()

const loading = ref(false)
const list = ref<Clazz[]>([])
const total = ref(0)
const teachers = ref<OptionItem[]>([])

const query = reactive({
  page: 1,
  size: 10,
  keyword: '',
  grade: undefined as number | undefined
})

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()

const emptyForm = (): ClazzForm => ({
  classNo: '',
  className: '',
  major: '',
  grade: new Date().getFullYear(),
  headTeacherId: undefined
})

const form = reactive<ClazzForm>(emptyForm())

const rules: FormRules = {
  classNo: [{ required: true, message: '请输入班级编号', trigger: 'blur' }],
  className: [{ required: true, message: '请输入班级名称', trigger: 'blur' }],
  major: [{ required: true, message: '请输入专业', trigger: 'blur' }],
  grade: [{ required: true, message: '请输入入学年份', trigger: 'change' }]
}

const gradeOptions = Array.from({ length: 6 }, (_, index) => new Date().getFullYear() - index)

async function loadList(): Promise<void> {
  loading.value = true
  try {
    const result = await pageClasses({
      page: query.page,
      size: query.size,
      keyword: query.keyword || undefined,
      grade: query.grade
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
  query.grade = undefined
  query.page = 1
  loadList()
}

function openCreate(): void {
  editingId.value = null
  Object.assign(form, emptyForm())
  formRef.value?.clearValidate()
  dialogVisible.value = true
}

function openEdit(row: Clazz): void {
  editingId.value = row.id
  Object.assign(form, {
    classNo: row.classNo,
    className: row.className,
    major: row.major,
    grade: row.grade,
    headTeacherId: row.headTeacherId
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
      await updateClass(editingId.value, { ...form })
      ElMessage.success('修改成功')
    } else {
      await createClass({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    await loadList()
  } finally {
    saving.value = false
  }
}

async function handleDelete(row: Clazz): Promise<void> {
  await ElMessageBox.confirm(`确认删除班级「${row.className}」？`, '删除确认', { type: 'warning' })
  await deleteClass(row.id)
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
        placeholder="按班级名称 / 编号 / 专业搜索"
        clearable
        style="width: 260px"
        :prefix-icon="'Search'"
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      />
      <el-select v-model="query.grade" placeholder="全部年级" clearable style="width: 140px">
        <el-option v-for="year in gradeOptions" :key="year" :label="`${year} 级`" :value="year" />
      </el-select>
      <el-button type="primary" :icon="'Search'" @click="handleSearch">查询</el-button>
      <el-button :icon="'Refresh'" @click="handleReset">重置</el-button>
      <div class="spacer"></div>
      <el-button type="primary" :icon="'Plus'" @click="openCreate">新增班级</el-button>
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column prop="classNo" label="班级编号" width="120" />
      <el-table-column prop="className" label="班级名称" min-width="150" />
      <el-table-column prop="major" label="专业" min-width="180" show-overflow-tooltip />
      <el-table-column label="年级" width="90" align="center">
        <template #default="{ row }">{{ row.grade }} 级</template>
      </el-table-column>
      <el-table-column prop="headTeacherName" label="班主任" width="110" />
      <el-table-column label="学生人数" width="100" align="center">
        <template #default="{ row }">
          <el-tag type="info" size="small" effect="plain">{{ row.studentCount }} 人</el-tag>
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
      :title="editingId ? '编辑班级' : '新增班级'"
      width="560px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="班级编号" prop="classNo">
          <el-input v-model="form.classNo" placeholder="如 C2401" />
        </el-form-item>
        <el-form-item label="班级名称" prop="className">
          <el-input v-model="form.className" placeholder="如 计算机2401班" />
        </el-form-item>
        <el-form-item label="专业" prop="major">
          <el-input v-model="form.major" placeholder="如 计算机科学与技术" />
        </el-form-item>
        <el-form-item label="入学年份" prop="grade">
          <el-date-picker
            v-model="form.grade"
            type="year"
            value-format="YYYY"
            format="YYYY"
            placeholder="选择入学年份"
            style="width: 100%"
            @change="(value: string) => (form.grade = Number(value))"
          />
        </el-form-item>
        <el-form-item label="班主任">
          <el-select v-model="form.headTeacherId" placeholder="请选择班主任" clearable style="width: 100%">
            <el-option v-for="item in teachers" :key="item.id" :label="item.label" :value="item.id">
              <span>{{ item.label }}</span>
              <span class="text-muted" style="float: right; font-size: 12px">{{ item.extra }}</span>
            </el-option>
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>
