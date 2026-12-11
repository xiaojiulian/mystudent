<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import {
  createScore,
  deleteScore,
  downloadScoreTemplate,
  importScores,
  pageScores,
  scoreLogs,
  scoreTerms,
  scoresByStudent,
  updateScore
} from '@/api/score'
import { studentOptions } from '@/api/student'
import { courseOptions } from '@/api/course'
import { classOptions } from '@/api/clazz'
import { useUserStore } from '@/store/user'
import { useListPage } from '@/composables/useListPage'
import { confirmAction } from '@/composables/useConfirm'
import { formatAverage, formatDateTime, formatScore, errorMessage, DASH } from '@/utils/format'
import { focusFirstInvalidField } from '@/utils/a11y'
import { scoreLevel } from '@/utils/constants'
import PageHeader from '@/components/PageHeader.vue'
import FormDialog from '@/components/FormDialog.vue'
import ImportDialog from '@/components/ImportDialog.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import type { OptionItem, Score, ScoreForm, ScoreLog, ScoreQuery } from '@/types'

const userStore = useUserStore()
const router = useRouter()

const courseList = ref<OptionItem[]>([])
const clazzList = ref<OptionItem[]>([])
const terms = ref<string[]>([])
const studentLoading = ref(false)
const studentList = ref<OptionItem[]>([])

const emptyForm = (): ScoreForm => ({
  studentId: undefined,
  courseId: undefined,
  score: undefined,
  examTerm: '',
  remark: ''
})

const { query, list, total, loading, error, load, search, reset, changePage, changeSize, afterRemove } =
  useListPage<Score, ScoreQuery>({
    createQuery: () => ({
      page: 1,
      size: 10,
      keyword: '',
      courseId: undefined,
      examTerm: '',
      clazzId: undefined
    }),
    fetcher: (q) =>
      pageScores({
        page: q.page,
        size: q.size,
        keyword: q.keyword || undefined,
        courseId: q.courseId,
        examTerm: q.examTerm || undefined,
        clazzId: q.clazzId
      })
  })

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()
const form = reactive<ScoreForm>(emptyForm())
let snapshot = JSON.stringify(form)

const dirty = computed(() => JSON.stringify(form) !== snapshot)
const hasFilter = computed(
  () =>
    Boolean(query.keyword) ||
    query.courseId !== undefined ||
    Boolean(query.examTerm) ||
    query.clazzId !== undefined
)

const transcriptVisible = ref(false)
const transcriptLoading = ref(false)
const transcriptError = ref('')
const transcriptStudent = ref<Score | null>(null)
const transcriptList = ref<Score[]>([])

// 成绩导入（PG-14）
const importVisible = ref(false)

// 变更留痕（PG-12 / BR-4）
const logVisible = ref(false)
const logLoading = ref(false)
const logError = ref('')
const logTarget = ref<Score | null>(null)
const logList = ref<ScoreLog[]>([])

const rules: FormRules = {
  studentId: [{ required: true, message: '请选择学生', trigger: 'change' }],
  courseId: [{ required: true, message: '请选择课程', trigger: 'change' }],
  score: [
    { required: true, message: '请输入成绩', trigger: 'blur' },
    { type: 'number', min: 0, max: 100, message: '成绩必须在 0–100 之间', trigger: 'blur' }
  ],
  examTerm: [{ required: true, message: '请选择考试学期', trigger: 'change' }]
}

const creditSum = computed(() =>
  transcriptList.value
    .filter((item) => Number(item.score) >= 60)
    .reduce((sum, item) => sum + Number(item.credit ?? 0), 0)
)

const averageScore = computed(() => {
  if (!transcriptList.value.length) {
    return DASH
  }
  const sum = transcriptList.value.reduce((acc, item) => acc + Number(item.score), 0)
  return formatAverage(sum / transcriptList.value.length)
})

async function loadRefs(): Promise<void> {
  try {
    const [courses, clazzes, termList] = await Promise.all([courseOptions(), classOptions(), scoreTerms()])
    courseList.value = courses
    clazzList.value = clazzes
    terms.value = termList
  } catch {
    // 选项失败不阻断列表
  }
}

async function searchStudents(keyword: string): Promise<void> {
  studentLoading.value = true
  try {
    studentList.value = await studentOptions(keyword || undefined)
  } catch {
    studentList.value = []
  } finally {
    studentLoading.value = false
  }
}

function openCreate(): void {
  editingId.value = null
  Object.assign(form, emptyForm())
  form.examTerm = terms.value[0] ?? ''
  searchStudents('')
  formRef.value?.clearValidate()
  snapshot = JSON.stringify(form)
  dialogVisible.value = true
}

function openEdit(row: Score): void {
  editingId.value = row.id
  studentList.value = [{ id: row.studentId, label: row.studentName ?? '', extra: row.studentNo }]
  Object.assign(form, {
    studentId: row.studentId,
    courseId: row.courseId,
    // 保留「未录入」与 0 分的区别：空值不预填为 0（FR-SCO-08）。
    score: row.score === null || row.score === undefined ? undefined : Number(row.score),
    examTerm: row.examTerm,
    remark: row.remark ?? ''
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
      await updateScore(editingId.value, { ...form })
      ElMessage.success('修改成功')
    } else {
      await createScore({ ...form })
      ElMessage.success('录入成功')
    }
    dialogVisible.value = false
    await Promise.all([load(), refreshTerms()])
  } catch {
    // 服务端原因已提示，保留弹窗与已填内容
  } finally {
    saving.value = false
  }
}

async function refreshTerms(): Promise<void> {
  try {
    terms.value = await scoreTerms()
  } catch {
    // 忽略：学期列表刷新失败不影响主流程
  }
}

async function handleDelete(row: Score): Promise<void> {
  const ok = await confirmAction(
    `确认作废「${row.studentName}」的「${row.courseName}」成绩记录？作废后不计入统计与成绩单，历史记录保留可追溯。`,
    { title: '作废成绩', confirmText: '作废' }
  )
  if (!ok) {
    return
  }
  try {
    await deleteScore(row.id)
    ElMessage.success('已作废')
    await afterRemove()
  } catch (err) {
    ElMessage.error(errorMessage(err, '作废失败'))
  }
}

async function openTranscript(row: Score): Promise<void> {
  transcriptStudent.value = row
  transcriptVisible.value = true
  transcriptLoading.value = true
  transcriptError.value = ''
  try {
    transcriptList.value = await scoresByStudent(row.studentId)
  } catch (err) {
    transcriptError.value = errorMessage(err, '成绩单加载失败')
    transcriptList.value = []
  } finally {
    transcriptLoading.value = false
  }
}

/** 变更留痕（只读时间线，BR-4 / FR-SCO-07）。 */
async function reloadLogs(): Promise<void> {
  const target = logTarget.value
  if (!target) {
    return
  }
  logLoading.value = true
  logError.value = ''
  try {
    logList.value = await scoreLogs(target.id)
  } catch (err) {
    logError.value = errorMessage(err, '变更记录加载失败')
    logList.value = []
  } finally {
    logLoading.value = false
  }
}

async function openLogs(row: Score): Promise<void> {
  logTarget.value = row
  logVisible.value = true
  await reloadLogs()
}

function goStats(): void {
  void router.push('/scores/stats')
}

async function handleImported(): Promise<void> {
  await Promise.all([load(), refreshTerms()])
}

onMounted(async () => {
  await Promise.all([load(), loadRefs()])
})
</script>

<template>
  <div class="page-card">
    <PageHeader title="成绩管理" description="检索、录入与修改学生成绩（百分制，0–100）。">
      <template #actions>
        <el-button type="primary" :icon="'Plus'" @click="openCreate">录入成绩</el-button>
      </template>
    </PageHeader>

    <div class="page-toolbar" role="search">
      <el-input
        v-model="query.keyword"
        class="toolbar-field"
        placeholder="按学生姓名 / 学号搜索"
        clearable
        aria-label="按学生姓名或学号搜索"
        :prefix-icon="'Search'"
        @keyup.enter="search"
        @clear="search"
      />
      <el-select v-model="query.clazzId" class="toolbar-field-sm" placeholder="全部班级" clearable aria-label="按班级筛选">
        <el-option v-for="item in clazzList" :key="item.id" :label="item.label" :value="item.id" />
      </el-select>
      <el-select
        v-model="query.courseId"
        class="toolbar-field-sm"
        placeholder="全部课程"
        clearable
        filterable
        aria-label="按课程筛选"
      >
        <el-option v-for="item in courseList" :key="item.id" :label="item.label" :value="item.id" />
      </el-select>
      <el-select v-model="query.examTerm" class="toolbar-field-sm" placeholder="全部学期" clearable aria-label="按考试学期筛选">
        <el-option v-for="item in terms" :key="item" :label="item" :value="item" />
      </el-select>
      <el-button type="primary" :icon="'Search'" @click="search">查询</el-button>
      <el-button :icon="'Refresh'" @click="reset">重置</el-button>
      <span class="spacer" />
      <el-button :icon="'DataAnalysis'" @click="goStats">成绩统计</el-button>
      <el-button :icon="'Upload'" @click="importVisible = true">导入</el-button>
    </div>

    <AsyncBlock :error="error" @retry="load">
      <section class="table-scroll" role="region" aria-label="成绩列表">
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column prop="studentNo" label="学号" width="130">
            <template #default="{ row }">
              <span class="mono">{{ row.studentNo }}</span>
            </template>
          </el-table-column>
          <el-table-column label="学生" width="120">
            <template #default="{ row }">
              <el-button link type="primary" :aria-label="`查看 ${row.studentName} 的成绩单`" @click="openTranscript(row)">
                {{ row.studentName }}
              </el-button>
            </template>
          </el-table-column>
          <el-table-column prop="courseNo" label="课程编号" width="120" />
          <el-table-column prop="courseName" label="课程名称" min-width="150" show-overflow-tooltip />
          <el-table-column prop="credit" label="学分" width="80" align="center" />
          <el-table-column label="成绩" width="150" align="center">
            <template #default="{ row }">
              <span class="score-cell">
                <span class="mono">{{ formatScore(row.score) }}</span>
                <el-tag :type="scoreLevel(row.score).tagType" size="small" effect="plain">
                  {{ scoreLevel(row.score).label }}
                </el-tag>
              </span>
            </template>
          </el-table-column>
          <el-table-column prop="examTerm" label="学期" width="130" />
          <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
          <el-table-column label="操作" width="220" fixed="right" align="center">
            <template #default="{ row }">
              <el-button link type="primary" :aria-label="`编辑 ${row.studentName} 的 ${row.courseName} 成绩`" @click="openEdit(row)">
                编辑
              </el-button>
              <el-button link :aria-label="`查看 ${row.studentName} 的 ${row.courseName} 成绩变更记录`" @click="openLogs(row)">
                留痕
              </el-button>
              <el-button
                v-if="userStore.isAdmin"
                link
                type="danger"
                :aria-label="`作废 ${row.studentName} 的 ${row.courseName} 成绩`"
                @click="handleDelete(row)"
              >
                作废
              </el-button>
            </template>
          </el-table-column>
          <template #empty>
            <TableEmpty
              :loading="loading"
              :filtered="hasFilter"
              empty-text="暂无成绩数据"
              filtered-text="没有符合条件的成绩"
              create-text="录入成绩"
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
        aria-label="成绩列表分页"
        @current-change="changePage"
        @size-change="changeSize"
      />
    </div>

    <FormDialog
      v-model="dialogVisible"
      :title="editingId ? '编辑成绩' : '录入成绩'"
      :design-width="560"
      :dirty="dirty"
      :saving="saving"
      @confirm="handleSubmit"
    >
      <el-form ref="formRef" v-form-a11y :model="form" :rules="rules" label-width="90px">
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
    </FormDialog>

    <el-drawer
      v-model="transcriptVisible"
      size="min(620px, 100vw)"
      :title="`${transcriptStudent?.studentName ?? ''} 的成绩单`"
      destroy-on-close
    >
      <AsyncBlock :loading="transcriptLoading" :error="transcriptError" min-height="200px">
        <el-descriptions :column="3" border size="small" style="margin-bottom: 16px">
          <el-descriptions-item label="学号">
            <span class="mono">{{ transcriptStudent?.studentNo ?? DASH }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="平均分">{{ averageScore }}</el-descriptions-item>
          <el-descriptions-item label="已获学分">{{ creditSum }}</el-descriptions-item>
        </el-descriptions>
        <section class="table-scroll" role="region" aria-label="学生成绩单">
          <el-table :data="transcriptList" border stripe size="small">
            <el-table-column prop="courseNo" label="课程编号" width="110" />
            <el-table-column prop="courseName" label="课程名称" min-width="140" show-overflow-tooltip />
            <el-table-column prop="credit" label="学分" width="70" align="center" />
            <el-table-column label="成绩" width="140" align="center">
              <template #default="{ row }">
                <span class="score-cell">
                  <span class="mono">{{ formatScore(row.score) }}</span>
                  <el-tag :type="scoreLevel(row.score).tagType" size="small" effect="plain">
                    {{ scoreLevel(row.score).label }}
                  </el-tag>
                </span>
              </template>
            </el-table-column>
            <el-table-column prop="examTerm" label="学期" width="120" />
            <template #empty>
              <TableEmpty empty-text="暂无成绩记录" />
            </template>
          </el-table>
        </section>
      </AsyncBlock>
    </el-drawer>

    <el-drawer
      v-model="logVisible"
      size="min(620px, 100vw)"
      :title="`${logTarget?.studentName ?? ''} · ${logTarget?.courseName ?? ''} 变更记录`"
      destroy-on-close
    >
      <AsyncBlock :loading="logLoading" :error="logError" min-height="200px" @retry="reloadLogs">
        <el-timeline v-if="logList.length">
          <el-timeline-item
            v-for="item in logList"
            :key="item.id"
            :timestamp="formatDateTime(item.createdAt)"
            placement="top"
          >
            <p class="log-change">
              成绩：<span class="mono">{{ formatScore(item.beforeValue) }}</span>
              →
              <span class="mono">{{ formatScore(item.afterValue) }}</span>
            </p>
            <p class="log-operator text-muted">操作人：{{ item.operatorName || DASH }}</p>
          </el-timeline-item>
        </el-timeline>
        <TableEmpty v-else empty-text="暂无变更记录" />
      </AsyncBlock>
    </el-drawer>

    <ImportDialog
      v-model="importVisible"
      title="成绩导入"
      :load-template="() => downloadScoreTemplate()"
      template-filename="成绩导入模板"
      :upload="importScores"
      :max-rows="2000"
      @imported="handleImported"
    />
  </div>
</template>

<style scoped>
.score-cell {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.log-change {
  margin: 0 0 4px;
}

.log-operator {
  margin: 0;
  font-size: 12px;
}
</style>
