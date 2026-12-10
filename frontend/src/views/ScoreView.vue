<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import {
  createScore,
  deleteScore,
  pageScores,
  scoreTerms,
  scoresByStudent,
  updateScore
} from '@/api/score'
import { studentOptions } from '@/api/student'
import { courseOptions } from '@/api/course'
import { classOptions } from '@/api/clazz'
import { useUserStore } from '@/store/user'
import type { OptionItem, Score, ScoreForm } from '@/types'

const userStore = useUserStore()

const loading = ref(false)
const list = ref<Score[]>([])
const total = ref(0)

const courseList = ref<OptionItem[]>([])
const clazzList = ref<OptionItem[]>([])
const terms = ref<string[]>([])
const studentLoading = ref(false)
const studentList = ref<OptionItem[]>([])

const query = reactive({
  page: 1,
  size: 10,
  keyword: '',
  courseId: undefined as number | undefined,
  examTerm: '',
  clazzId: undefined as number | undefined
})

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()

const transcriptVisible = ref(false)
const transcriptLoading = ref(false)
const transcriptStudent = ref<Score | null>(null)
const transcriptList = ref<Score[]>([])

const emptyForm = (): ScoreForm => ({
  studentId: undefined,
  courseId: undefined,
  score: 60,
  examTerm: '2024-2025-1',
  remark: ''
})

const form = reactive<ScoreForm>(emptyForm())

const rules: FormRules = {
  studentId: [{ required: true, message: '请选择学生', trigger: 'change' }],
  courseId: [{ required: true, message: '请选择课程', trigger: 'change' }],
  score: [{ required: true, message: '请输入成绩', trigger: 'blur' }],
  examTerm: [{ required: true, message: '请选择考试学期', trigger: 'change' }]
}

const creditSum = computed(() =>
  transcriptList.value
    .filter((item) => item.score >= 60)
    .reduce((sum, item) => sum + Number(item.credit ?? 0), 0)
)

const averageScore = computed(() => {
  if (!transcriptList.value.length) {
    return 0
  }
  const sum = transcriptList.value.reduce((acc, item) => acc + Number(item.score), 0)
  return (sum / transcriptList.value.length).toFixed(2)
})

function scoreTag(score: number): 'success' | 'warning' | 'danger' | 'info' {
  if (score >= 90) return 'success'
  if (score >= 80) return 'info'
  if (score >= 60) return 'warning'
  return 'danger'
}

async function loadList(): Promise<void> {
  loading.value = true
  try {
    const result = await pageScores({
      page: query.page,
      size: query.size,
      keyword: query.keyword || undefined,
      courseId: query.courseId,
      examTerm: query.examTerm || undefined,
      clazzId: query.clazzId
    })
    list.value = result.records
    total.value = result.total
  } finally {
    loading.value = false
  }
}

async function loadRefs(): Promise<void> {
  const [courses, clazzes, termList] = await Promise.all([courseOptions(), classOptions(), scoreTerms()])
  courseList.value = courses
  clazzList.value = clazzes
  terms.value = termList
}

async function searchStudents(keyword: string): Promise<void> {
  studentLoading.value = true
  try {
    studentList.value = await studentOptions(keyword || undefined)
  } finally {
    studentLoading.value = false
  }
}

function handleSearch(): void {
  query.page = 1
  loadList()
}

function handleReset(): void {
  query.keyword = ''
  query.courseId = undefined
  query.examTerm = ''
  query.clazzId = undefined
  query.page = 1
  loadList()
}

function openCreate(): void {
  editingId.value = null
  Object.assign(form, emptyForm())
  form.examTerm = terms.value[0] ?? '2024-2025-1'
  searchStudents('')
  formRef.value?.clearValidate()
  dialogVisible.value = true
}

function openEdit(row: Score): void {
  editingId.value = row.id
  studentList.value = [{ id: row.studentId, label: row.studentName ?? '', extra: row.studentNo }]
  Object.assign(form, {
    studentId: row.studentId,
    courseId: row.courseId,
    score: Number(row.score),
    examTerm: row.examTerm,
    remark: row.remark ?? ''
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
      await updateScore(editingId.value, { ...form })
      ElMessage.success('修改成功')
    } else {
      await createScore({ ...form })
      ElMessage.success('录入成功')
    }
    dialogVisible.value = false
    await Promise.all([loadList(), refreshTerms()])
  } finally {
    saving.value = false
  }
}

async function refreshTerms(): Promise<void> {
  terms.value = await scoreTerms()
}

async function handleDelete(row: Score): Promise<void> {
  await ElMessageBox.confirm(
    `确认删除「${row.studentName}」的「${row.courseName}」成绩记录？`,
    '删除确认',
    { type: 'warning' }
  )
  await deleteScore(row.id)
  ElMessage.success('删除成功')
  if (list.value.length === 1 && query.page > 1) {
    query.page -= 1
  }
  await loadList()
}

async function openTranscript(row: Score): Promise<void> {
  transcriptStudent.value = row
  transcriptVisible.value = true
  transcriptLoading.value = true
  try {
    transcriptList.value = await scoresByStudent(row.studentId)
  } finally {
    transcriptLoading.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadList(), loadRefs()])
})
</script>

<template>
  <div class="page-card">
    <div class="page-toolbar">
      <el-input
        v-model="query.keyword"
        placeholder="按学生姓名 / 学号搜索"
        clearable
        style="width: 220px"
        :prefix-icon="'Search'"
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      />
      <el-select v-model="query.clazzId" placeholder="全部班级" clearable style="width: 180px">
        <el-option v-for="item in clazzList" :key="item.id" :label="item.label" :value="item.id" />
      </el-select>
      <el-select v-model="query.courseId" placeholder="全部课程" clearable filterable style="width: 180px">
        <el-option v-for="item in courseList" :key="item.id" :label="item.label" :value="item.id" />
      </el-select>
      <el-select v-model="query.examTerm" placeholder="全部学期" clearable style="width: 150px">
        <el-option v-for="item in terms" :key="item" :label="item" :value="item" />
      </el-select>
      <el-button type="primary" :icon="'Search'" @click="handleSearch">查询</el-button>
      <el-button :icon="'Refresh'" @click="handleReset">重置</el-button>
      <div class="spacer"></div>
      <el-button type="primary" :icon="'Plus'" @click="openCreate">录入成绩</el-button>
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column prop="studentNo" label="学号" width="120" />
      <el-table-column label="学生" width="110">
        <template #default="{ row }">
          <el-button link type="primary" @click="openTranscript(row)">{{ row.studentName }}</el-button>
        </template>
      </el-table-column>
      <el-table-column prop="courseNo" label="课程编号" width="110" />
      <el-table-column prop="courseName" label="课程名称" min-width="150" />
      <el-table-column prop="credit" label="学分" width="80" align="center" />
      <el-table-column label="成绩" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="scoreTag(Number(row.score))" size="small">{{ Number(row.score).toFixed(1) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="examTerm" label="学期" width="130" />
      <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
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
      :title="editingId ? '编辑成绩' : '录入成绩'"
      width="560px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="学生" prop="studentId">
          <el-select
            v-model="form.studentId"
            placeholder="搜索学生姓名 / 学号"
            filterable
            remote
            :remote-method="searchStudents"
            :loading="studentLoading"
            style="width: 100%"
          >
            <el-option v-for="item in studentList" :key="item.id" :label="item.label" :value="item.id">
              <span>{{ item.label }}</span>
              <span class="text-muted" style="float: right; font-size: 12px">{{ item.extra }}</span>
            </el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="课程" prop="courseId">
          <el-select v-model="form.courseId" placeholder="请选择课程" filterable style="width: 100%">
            <el-option v-for="item in courseList" :key="item.id" :label="item.label" :value="item.id">
              <span>{{ item.label }}</span>
              <span class="text-muted" style="float: right; font-size: 12px">{{ item.extra }}</span>
            </el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="成绩" prop="score">
          <el-input-number v-model="form.score" :min="0" :max="100" :precision="1" :step="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="考试学期" prop="examTerm">
          <el-select v-model="form.examTerm" filterable allow-create style="width: 100%">
            <el-option v-for="item in terms" :key="item" :label="item" :value="item" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="transcriptVisible" size="620px" :title="`${transcriptStudent?.studentName ?? ''} 的成绩单`">
      <div v-loading="transcriptLoading">
        <el-descriptions :column="3" border size="small" style="margin-bottom: 16px">
          <el-descriptions-item label="学号">{{ transcriptStudent?.studentNo }}</el-descriptions-item>
          <el-descriptions-item label="平均分">{{ averageScore }}</el-descriptions-item>
          <el-descriptions-item label="已获学分">{{ creditSum }}</el-descriptions-item>
        </el-descriptions>
        <el-table :data="transcriptList" border stripe size="small">
          <el-table-column prop="courseNo" label="课程编号" width="100" />
          <el-table-column prop="courseName" label="课程名称" min-width="140" />
          <el-table-column prop="credit" label="学分" width="70" align="center" />
          <el-table-column label="成绩" width="80" align="center">
            <template #default="{ row }">
              <el-tag :type="scoreTag(Number(row.score))" size="small">{{ Number(row.score).toFixed(1) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="examTerm" label="学期" width="120" />
        </el-table>
        <el-empty v-if="!transcriptLoading && !transcriptList.length" description="暂无成绩记录" />
      </div>
    </el-drawer>
  </div>
</template>
