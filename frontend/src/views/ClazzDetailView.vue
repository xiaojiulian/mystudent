<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { assignStudentsToClass, getClass, listClazzStudents, updateClass } from '@/api/clazz'
import { classAttendanceStats } from '@/api/attendance'
import { studentOptions } from '@/api/student'
import { teacherOptions } from '@/api/teacher'
import { useUserStore } from '@/store/user'
import { confirmAction } from '@/composables/useConfirm'
import { GENDER, STUDENT_STATUS, dictItem } from '@/utils/constants'
import { DASH, errorMessage, formatCount, formatRate } from '@/utils/format'
import { focusFirstInvalidField } from '@/utils/a11y'
import PageHeader from '@/components/PageHeader.vue'
import FormDialog from '@/components/FormDialog.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import type { AttendanceStats, Clazz, ClazzForm, OptionItem, Student } from '@/types'

/**
 * 班级详情（PG-07）。
 * - 班级信息卡 + 学生名单（A/T 只读）；
 * - 调班入口（仅管理员，二次确认）；
 * - 班级考勤汇总（同页折叠区块，D-1 口径，rate 为空渲染「—」）；
 * - 编辑班级信息（仅管理员）。
 */
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const clazzId = computed(() => {
  const raw = route.params.id
  const id = Number(Array.isArray(raw) ? raw[0] : raw)
  return Number.isFinite(id) && id > 0 ? id : null
})

const clazz = ref<Clazz | null>(null)
const clazzLoading = ref(false)
const clazzError = ref('')

const students = ref<Student[]>([])
const studentsLoading = ref(false)
const studentsError = ref('')

const attendance = ref<AttendanceStats | null>(null)
const attendanceOpen = ref(false)
const attendanceLoading = ref(false)
const attendanceError = ref('')

const teachers = ref<OptionItem[]>([])

const currentYear = new Date().getFullYear()
const gradeOptions = Array.from({ length: 6 }, (_, index) => currentYear - index)

/* ---- 编辑班级信息（仅管理员） ---- */
const editVisible = ref(false)
const saving = ref(false)
const editFormRef = ref<FormInstance>()
const editForm = reactive<ClazzForm>({
  classNo: '',
  className: '',
  major: '',
  grade: currentYear,
  headTeacherId: undefined
})
let editSnapshot = JSON.stringify(editForm)
const editDirty = computed(() => JSON.stringify(editForm) !== editSnapshot)

const editRules: FormRules = {
  classNo: [{ required: true, message: '请输入班级编号', trigger: 'blur' }],
  className: [{ required: true, message: '请输入班级名称', trigger: 'blur' }],
  major: [{ required: true, message: '请输入专业', trigger: 'blur' }],
  grade: [{ required: true, message: '请选择入学年份', trigger: 'change' }]
}

/* ---- 调班（仅管理员） ---- */
const assignVisible = ref(false)
const assigning = ref(false)
const assignFormRef = ref<FormInstance>()
const assignForm = reactive<{ studentIds: number[] }>({ studentIds: [] })
const assignRules: FormRules = {
  studentIds: [
    { type: 'array', required: true, min: 1, message: '请至少选择一名学生', trigger: 'change' }
  ]
}
const assignDirty = computed(() => assignForm.studentIds.length > 0)
const studentOptionsList = ref<OptionItem[]>([])
const studentSearching = ref(false)

/** 学籍状态标签（文字 + 颜色双通道）；未命中字典时回退「—」。 */
function statusItem(status: number) {
  return dictItem(STUDENT_STATUS, status)
}

/** 考勤汇总项；rate 为空渲染「—」（D-1 / FR-FBK-01）。 */
const attendanceItems = computed(() => {
  const stats = attendance.value
  if (!stats) {
    return []
  }
  return [
    { label: '应到（人次）', value: formatCount(stats.total) },
    { label: '出勤', value: formatCount(stats.attend) },
    { label: '迟到', value: formatCount(stats.late) },
    { label: '请假', value: formatCount(stats.leaveCount) },
    { label: '缺勤', value: formatCount(stats.absent) },
    { label: '出勤率', value: formatRate(stats.rate) }
  ]
})

async function loadClazz(): Promise<void> {
  const id = clazzId.value
  if (id === null) {
    clazzError.value = '缺少班级标识，请从班级列表进入'
    return
  }
  clazzLoading.value = true
  clazzError.value = ''
  try {
    clazz.value = await getClass(id)
  } catch (err) {
    clazzError.value = errorMessage(err, '班级信息加载失败，请重试')
    clazz.value = null
  } finally {
    clazzLoading.value = false
  }
}

async function loadStudents(): Promise<void> {
  const id = clazzId.value
  if (id === null) {
    return
  }
  studentsLoading.value = true
  studentsError.value = ''
  try {
    students.value = await listClazzStudents(id)
  } catch (err) {
    studentsError.value = errorMessage(err, '学生名单加载失败，请重试')
    students.value = []
  } finally {
    studentsLoading.value = false
  }
}

async function loadTeachers(): Promise<void> {
  try {
    teachers.value = await teacherOptions()
  } catch {
    // 选项加载失败不阻断详情展示
  }
}

async function loadAttendance(): Promise<void> {
  const id = clazzId.value
  if (id === null) {
    return
  }
  attendanceLoading.value = true
  attendanceError.value = ''
  try {
    attendance.value = await classAttendanceStats({ clazzId: id })
  } catch (err) {
    attendanceError.value = errorMessage(err, '考勤汇总加载失败，请重试')
    attendance.value = null
  } finally {
    attendanceLoading.value = false
  }
}

function toggleAttendance(): void {
  attendanceOpen.value = !attendanceOpen.value
  if (attendanceOpen.value && !attendance.value && !attendanceLoading.value) {
    void loadAttendance()
  }
}

function openEdit(): void {
  const current = clazz.value
  if (!current) {
    return
  }
  Object.assign(editForm, {
    classNo: current.classNo,
    className: current.className,
    major: current.major,
    grade: current.grade,
    headTeacherId: current.headTeacherId
  })
  editFormRef.value?.clearValidate()
  editSnapshot = JSON.stringify(editForm)
  editVisible.value = true
}

async function submitEdit(): Promise<void> {
  const id = clazzId.value
  if (!id || !editFormRef.value || saving.value) {
    return
  }
  saving.value = true
  const valid = await editFormRef.value.validate().catch(() => false)
  if (!valid) {
    saving.value = false
    focusFirstInvalidField('.el-overlay-dialog')
    return
  }
  try {
    await updateClass(id, { ...editForm })
    ElMessage.success('修改成功')
    editVisible.value = false
    await loadClazz()
  } catch {
    // 服务端原因（如编号重复）由请求层提示，保留弹窗与已填内容
  } finally {
    saving.value = false
  }
}

async function searchStudents(keyword: string): Promise<void> {
  studentSearching.value = true
  try {
    studentOptionsList.value = await studentOptions(keyword || undefined)
  } catch {
    // 远程搜索失败不阻断弹窗，保留已有选项
  } finally {
    studentSearching.value = false
  }
}

function openAssign(): void {
  assignForm.studentIds = []
  assignFormRef.value?.clearValidate()
  assignVisible.value = true
  void searchStudents('')
}

async function submitAssign(): Promise<void> {
  const id = clazzId.value
  if (!id || !assignFormRef.value || assigning.value) {
    return
  }
  assigning.value = true
  const valid = await assignFormRef.value.validate().catch(() => false)
  if (!valid) {
    assigning.value = false
    focusFirstInvalidField('.el-overlay-dialog')
    return
  }
  const count = assignForm.studentIds.length
  const ok = await confirmAction(
    `确认将选中的 ${count} 名学生调入本班？调入后其原班级归属将更新。`,
    { title: '调入学生', confirmText: '调入' }
  )
  if (!ok) {
    assigning.value = false
    return
  }
  try {
    const moved = await assignStudentsToClass(id, [...assignForm.studentIds])
    ElMessage.success(`已调入 ${formatCount(moved)} 名学生`)
    assignVisible.value = false
    await Promise.all([loadClazz(), loadStudents()])
  } catch {
    // 失败原因由请求层提示，保留弹窗
  } finally {
    assigning.value = false
  }
}

function goBack(): void {
  router.back()
}

function goAttendance(): void {
  router.push('/attendance')
}

onMounted(async () => {
  await Promise.all([loadClazz(), loadStudents(), loadTeachers()])
})
</script>

<template>
  <div class="page-card">
    <PageHeader title="班级详情" description="查看班级信息、学生名单与考勤汇总。">
      <template #actions>
        <el-button :icon="'Back'" @click="goBack">返回</el-button>
        <el-button v-if="userStore.isAdmin && clazz" type="primary" :icon="'Edit'" @click="openEdit">
          编辑班级
        </el-button>
      </template>
    </PageHeader>

    <AsyncBlock :error="clazzError" :loading="clazzLoading" min-height="120px" @retry="loadClazz">
      <section v-if="clazz" aria-labelledby="clazz-info-heading">
        <h2 id="clazz-info-heading" class="section-title">班级信息</h2>
        <dl class="info-grid">
          <div class="info-item">
            <dt>班级编号</dt>
            <dd><span class="mono">{{ clazz.classNo }}</span></dd>
          </div>
          <div class="info-item">
            <dt>班级名称</dt>
            <dd>{{ clazz.className }}</dd>
          </div>
          <div class="info-item">
            <dt>专业</dt>
            <dd>{{ clazz.major || DASH }}</dd>
          </div>
          <div class="info-item">
            <dt>入学年份</dt>
            <dd>{{ clazz.grade }} 级</dd>
          </div>
          <div class="info-item">
            <dt>班主任</dt>
            <dd>{{ clazz.headTeacherName || '未分配' }}</dd>
          </div>
          <div class="info-item">
            <dt>人数</dt>
            <dd>{{ formatCount(clazz.studentCount) }} 人</dd>
          </div>
        </dl>
      </section>
    </AsyncBlock>

    <div class="section-toolbar">
      <h2 class="section-title">考勤汇总</h2>
      <div class="section-actions">
        <el-button
          :icon="attendanceOpen ? 'ArrowUp' : 'DataAnalysis'"
          :aria-expanded="attendanceOpen"
          @click="toggleAttendance"
        >
          {{ attendanceOpen ? '收起考勤汇总' : '班级考勤汇总' }}
        </el-button>
      </div>
    </div>

    <section v-if="attendanceOpen" class="attendance-panel" aria-label="班级考勤汇总">
      <div class="attendance-head">
        <span class="text-muted">口径：应到 = 出勤 + 迟到 + 请假 + 缺勤；出勤率 =（出勤 + 迟到）/ 应到。</span>
        <el-button link type="primary" @click="goAttendance">查看明细</el-button>
      </div>
      <AsyncBlock :loading="attendanceLoading" :error="attendanceError" @retry="loadAttendance">
        <dl v-if="attendanceItems.length" class="info-grid attendance-grid">
          <div v-for="item in attendanceItems" :key="item.label" class="info-item">
            <dt>{{ item.label }}</dt>
            <dd class="mono">{{ item.value }}</dd>
          </div>
        </dl>
        <p v-else class="text-muted">暂无考勤记录。</p>
      </AsyncBlock>
    </section>

    <div class="section-toolbar">
      <h2 class="section-title">学生名单</h2>
      <div class="section-actions">
        <el-button v-if="userStore.isAdmin" type="primary" :icon="'Plus'" @click="openAssign">
          调入学生
        </el-button>
      </div>
    </div>

    <AsyncBlock :error="studentsError" @retry="loadStudents">
      <section class="table-scroll" role="region" aria-label="班级学生名单">
        <el-table v-loading="studentsLoading" :data="students" border stripe>
          <el-table-column prop="studentNo" label="学号" width="140">
            <template #default="{ row }">
              <span class="mono">{{ row.studentNo }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="name" label="姓名" width="120" />
          <el-table-column label="性别" width="90" align="center">
            <template #default="{ row }">{{ dictItem(GENDER, row.gender)?.label ?? DASH }}</template>
          </el-table-column>
          <el-table-column prop="phone" label="联系方式" width="150">
            <template #default="{ row }">{{ row.phone || DASH }}</template>
          </el-table-column>
          <el-table-column label="学籍状态" width="120" align="center">
            <template #default="{ row }">
              <el-tag v-if="statusItem(row.status)" :type="statusItem(row.status)?.tagType" size="small">
                {{ statusItem(row.status)?.label }}
              </el-tag>
              <span v-else>{{ DASH }}</span>
            </template>
          </el-table-column>
          <template #empty>
            <TableEmpty
              :loading="studentsLoading"
              empty-text="本班暂无学生"
              filtered-text="本班暂无学生"
            />
          </template>
        </el-table>
      </section>
    </AsyncBlock>

    <FormDialog
      v-model="editVisible"
      title="编辑班级"
      :design-width="560"
      :dirty="editDirty"
      :saving="saving"
      @confirm="submitEdit"
    >
      <el-form ref="editFormRef" v-form-a11y :model="editForm" :rules="editRules" label-width="90px">
        <el-form-item label="班级编号" prop="classNo">
          <el-input v-model="editForm.classNo" placeholder="如 C2401" />
        </el-form-item>
        <el-form-item label="班级名称" prop="className">
          <el-input v-model="editForm.className" placeholder="如 计算机2401班" />
        </el-form-item>
        <el-form-item label="专业" prop="major">
          <el-input v-model="editForm.major" placeholder="如 计算机科学与技术" />
        </el-form-item>
        <el-form-item label="入学年份" prop="grade">
          <el-select v-model="editForm.grade" placeholder="选择入学年份" style="width: 100%">
            <el-option v-for="year in gradeOptions" :key="year" :label="`${year} 级`" :value="year" />
          </el-select>
        </el-form-item>
        <el-form-item label="班主任">
          <el-select v-model="editForm.headTeacherId" placeholder="请选择班主任" clearable filterable style="width: 100%">
            <el-option v-for="item in teachers" :key="item.id" :label="item.label" :value="item.id" />
          </el-select>
        </el-form-item>
      </el-form>
    </FormDialog>

    <FormDialog
      v-model="assignVisible"
      title="调入学生"
      :design-width="560"
      :dirty="assignDirty"
      :saving="assigning"
      confirm-text="调入"
      @confirm="submitAssign"
    >
      <el-form ref="assignFormRef" v-form-a11y :model="assignForm" :rules="assignRules" label-width="90px">
        <el-form-item label="选择学生" prop="studentIds">
          <el-select
            v-model="assignForm.studentIds"
            multiple
            filterable
            remote
            reserve-keyword
            :remote-method="searchStudents"
            :loading="studentSearching"
            placeholder="输入姓名或学号搜索"
            style="width: 100%"
          >
            <el-option v-for="item in studentOptionsList" :key="item.id" :label="item.label" :value="item.id">
              <span>{{ item.label }}</span>
              <span v-if="item.extra" class="text-muted" style="float: right; font-size: 12px">{{ item.extra }}</span>
            </el-option>
          </el-select>
        </el-form-item>
      </el-form>
    </FormDialog>
  </div>
</template>

<style scoped>
.section-title {
  margin: 0 0 10px;
  font-size: 15px;
  font-weight: 600;
}

.section-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  justify-content: space-between;
  margin: 22px 0 12px;
}

.section-toolbar .section-title {
  margin: 0;
}

.section-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.attendance-panel {
  border: 1px solid var(--sms-border);
  border-radius: var(--sms-radius);
  padding: 14px 16px;
  margin-bottom: 16px;
}

.attendance-head {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  justify-content: space-between;
}

.attendance-head .section-title {
  margin: 0;
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
  gap: 12px 20px;
  margin: 0;
}

.attendance-grid {
  grid-template-columns: repeat(auto-fill, minmax(130px, 1fr));
}

.info-item {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.info-item dt {
  color: var(--sms-muted);
  font-size: 12px;
}

.info-item dd {
  margin: 0;
  font-size: 14px;
}

.rate-hint {
  margin: 10px 0 0;
  font-size: 12px;
}
</style>
