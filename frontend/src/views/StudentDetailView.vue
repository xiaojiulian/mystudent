<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { attendanceStats, studentAttendanceStats } from '@/api/attendance'
import { getMyStudentProfile, getStudent } from '@/api/student'
import { scoresByStudent } from '@/api/score'
import { GENDER, STUDENT_STATUS, dictItem, scoreLevel } from '@/utils/constants'
import { DASH, errorMessage, formatCount, formatDate, formatRate, formatScore } from '@/utils/format'
import PageHeader from '@/components/PageHeader.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import type { AttendanceStats, Score, Student } from '@/types'

/**
 * 学生档案（PG-04）。
 *
 * 同一组件服务两条路由（由路由 meta 区分，见 router/index.ts）：
 * - `/students/me`（学生本人，meta.selfOnly）：调 `getMyStudentProfile()`；
 * - `/students/:id`（A/T）：按 `route.params.id` 调 `getStudent()`。
 *
 * 学生本人视图**不渲染任何管理操作入口**（FR-STU-09 / D-3）；「成绩」「考勤」两个摘要
 * 区块各自独立加载与失败（FR-DASH-03）。
 */
const route = useRoute()
const router = useRouter()

const isSelf = computed(
  () => route.meta.selfOnly === true || route.name === 'student-profile-self'
)

const title = computed(() => (isSelf.value ? '我的档案' : '学生档案'))
const description = computed(() =>
  isSelf.value
    ? '查看本人基本信息、学籍状态，以及成绩与考勤摘要。'
    : '查看学生基本信息、学籍状态，以及成绩与考勤摘要。'
)

const targetId = computed<number | null>(() => {
  if (isSelf.value) {
    return null
  }
  const raw = route.params.id
  const id = Number(Array.isArray(raw) ? raw[0] : raw)
  return Number.isFinite(id) && id > 0 ? id : null
})

const student = ref<Student | null>(null)
const loading = ref(false)
const error = ref('')

const scores = ref<Score[]>([])
const scoreLoading = ref(false)
const scoreError = ref('')

const attendance = ref<AttendanceStats | null>(null)
const attendanceLoading = ref(false)
const attendanceError = ref('')

/** 学籍状态标签（文字 + 颜色双通道，BR-11 / FR-A11Y-09）；未命中字典时不臆造状态。 */
const statusItem = computed(() =>
  student.value ? dictItem(STUDENT_STATUS, student.value.status) : undefined
)

/** 最近成绩（按学期倒序取前 5 条）。 */
const recentScores = computed(() =>
  [...scores.value]
    .sort((a, b) => String(b.examTerm ?? '').localeCompare(String(a.examTerm ?? '')))
    .slice(0, 5)
)

/** 考勤摘要项；rate 为空渲染「—」，不把未统计显示为 0（D-1 / FR-DASH-04）。 */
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

async function loadScores(studentId: number): Promise<void> {
  scoreLoading.value = true
  scoreError.value = ''
  try {
    scores.value = await scoresByStudent(studentId)
  } catch (err) {
    scoreError.value = errorMessage(err, '成绩摘要加载失败，请重试')
    scores.value = []
  } finally {
    scoreLoading.value = false
  }
}

async function loadAttendance(studentId: number): Promise<void> {
  attendanceLoading.value = true
  attendanceError.value = ''
  try {
    // 本人使用独立统计接口（D-3）；A/T 查看指定学生时复用学生维度统计。
    attendance.value = isSelf.value
      ? await studentAttendanceStats({ studentId })
      : await attendanceStats({ studentId })
  } catch (err) {
    attendanceError.value = errorMessage(err, '考勤摘要加载失败，请重试')
    attendance.value = null
  } finally {
    attendanceLoading.value = false
  }
}

async function loadStudent(): Promise<void> {
  loading.value = true
  error.value = ''
  student.value = null
  scores.value = []
  attendance.value = null
  try {
    let current: Student
    if (isSelf.value) {
      current = await getMyStudentProfile()
    } else {
      const id = targetId.value
      if (id === null) {
        error.value = '缺少学生标识，请从学生列表进入该档案'
        return
      }
      current = await getStudent(id)
    }
    student.value = current
    // 两个摘要区块各自独立加载：任一失败不影响另一块（FR-DASH-03）。
    void loadScores(current.id)
    void loadAttendance(current.id)
  } catch (err) {
    error.value = errorMessage(err, '档案加载失败，请重试')
    student.value = null
  } finally {
    loading.value = false
  }
}

function goBack(): void {
  router.back()
}

onMounted(loadStudent)
</script>

<template>
  <div class="page-card">
    <PageHeader :title="title" :description="description">
      <template #actions>
        <el-button :icon="'Back'" @click="goBack">返回</el-button>
      </template>
    </PageHeader>

    <AsyncBlock :error="error" :loading="loading" min-height="240px" @retry="loadStudent">
      <div v-if="student" class="detail-sections">
        <section aria-labelledby="detail-basic-heading">
          <h2 id="detail-basic-heading" class="section-title">基本信息</h2>
          <dl class="info-grid">
            <div class="info-item">
              <dt>学号</dt>
              <dd><span class="mono">{{ student.studentNo }}</span></dd>
            </div>
            <div class="info-item">
              <dt>姓名</dt>
              <dd>{{ student.name }}</dd>
            </div>
            <div class="info-item">
              <dt>性别</dt>
              <dd>{{ dictItem(GENDER, student.gender)?.label ?? DASH }}</dd>
            </div>
            <div class="info-item">
              <dt>出生日期</dt>
              <dd>{{ formatDate(student.birthday) }}</dd>
            </div>
            <div class="info-item">
              <dt>联系方式</dt>
              <dd>{{ student.phone || DASH }}</dd>
            </div>
            <div class="info-item">
              <dt>邮箱</dt>
              <dd>{{ student.email || DASH }}</dd>
            </div>
            <div class="info-item info-item-wide">
              <dt>地址</dt>
              <dd class="ellipsis" :title="student.address || undefined">{{ student.address || DASH }}</dd>
            </div>
          </dl>
        </section>

        <section aria-labelledby="detail-enroll-heading">
          <h2 id="detail-enroll-heading" class="section-title">学籍信息</h2>
          <dl class="info-grid">
            <div class="info-item">
              <dt>班级</dt>
              <dd>{{ student.clazzName || '未分班' }}</dd>
            </div>
            <div class="info-item">
              <dt>入学日期</dt>
              <dd>{{ formatDate(student.enrollmentDate) }}</dd>
            </div>
            <div class="info-item">
              <dt>学籍状态</dt>
              <dd>
                <el-tag v-if="statusItem" :type="statusItem.tagType" size="small">
                  {{ statusItem.label }}
                </el-tag>
                <span v-else>{{ DASH }}</span>
              </dd>
            </div>
          </dl>
        </section>

        <section aria-labelledby="detail-score-heading">
          <h2 id="detail-score-heading" class="section-title">成绩摘要</h2>
          <AsyncBlock :loading="scoreLoading" :error="scoreError" @retry="student && loadScores(student.id)">
            <p v-if="!recentScores.length" class="text-muted section-empty">暂无成绩记录。</p>
            <div v-else class="table-scroll" role="region" aria-label="最近成绩">
              <el-table :data="recentScores" border stripe size="small">
                <el-table-column prop="examTerm" label="学期" width="140" />
                <el-table-column prop="courseName" label="课程" min-width="160" show-overflow-tooltip />
                <el-table-column label="学分" width="80" align="center">
                  <template #default="{ row }">{{ row.credit ?? DASH }}</template>
                </el-table-column>
                <el-table-column label="成绩" width="100" align="center">
                  <template #default="{ row }">
                    <span class="mono">{{ formatScore(row.score) }}</span>
                  </template>
                </el-table-column>
                <el-table-column label="结果" width="100" align="center">
                  <template #default="{ row }">
                    <el-tag :type="scoreLevel(row.score).tagType" size="small" effect="plain">
                      {{ scoreLevel(row.score).label }}
                    </el-tag>
                  </template>
                </el-table-column>
              </el-table>
            </div>
          </AsyncBlock>
        </section>

        <section aria-labelledby="detail-attendance-heading">
          <h2 id="detail-attendance-heading" class="section-title">考勤摘要</h2>
          <AsyncBlock
            :loading="attendanceLoading"
            :error="attendanceError"
            @retry="student && loadAttendance(student.id)"
          >
            <dl v-if="attendanceItems.length" class="info-grid attendance-grid">
              <div v-for="item in attendanceItems" :key="item.label" class="info-item">
                <dt>{{ item.label }}</dt>
                <dd class="mono">{{ item.value }}</dd>
              </div>
            </dl>
            <p v-else class="text-muted section-empty">暂无考勤记录。</p>
            <p class="text-muted rate-hint">口径：应到 = 出勤 + 迟到 + 请假 + 缺勤；出勤率 =（出勤 + 迟到）/ 应到。</p>
          </AsyncBlock>
        </section>
      </div>

      <div v-else>
        <p class="text-muted section-empty">未找到学生档案。</p>
      </div>
    </AsyncBlock>
  </div>
</template>

<style scoped>
.detail-sections {
  display: flex;
  flex-direction: column;
  gap: 22px;
}

.section-title {
  margin: 0 0 10px;
  font-size: 15px;
  font-weight: 600;
}

.section-empty {
  margin: 0;
}

.rate-hint {
  margin: 10px 0 0;
  font-size: 12px;
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 12px 20px;
  margin: 0;
}

.attendance-grid {
  grid-template-columns: repeat(auto-fill, minmax(140px, 1fr));
}

.info-item {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.info-item-wide {
  grid-column: 1 / -1;
}

.info-item dt {
  color: var(--sms-muted);
  font-size: 12px;
}

.info-item dd {
  margin: 0;
  font-size: 14px;
  min-width: 0;
}
</style>
