export interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface PageResult<T> {
  records: T[]
  total: number
  page: number
  size: number
}

export interface UserInfo {
  id: number
  username: string
  realName: string
  /** ADMIN / TEACHER / STUDENT */
  role: string
  /** 角色绑定主体 id（教师/学生档案 id），IF-1；当前后端未返回时为空。 */
  refId?: number | null
}

export interface LoginPayload {
  username: string
  password: string
  captchaId: string
  captchaCode: string
}

export interface LoginResult {
  token: string
  tokenType: string
  expiresIn: number
  user: UserInfo
}

export interface Captcha {
  captchaId: string
  image: string
  expireSeconds: number
}

export interface OptionItem {
  id: number
  label: string
  extra?: string
}

export interface ChartItem {
  name: string
  value: number
}

export interface DashboardOverview {
  studentCount: number
  teacherCount: number
  courseCount: number
  clazzCount: number
  scoreCount: number
  averageScore: number
  passRate: number
  /** 今日出勤率（%），无数据为 null（FR-DASH-01，空值渲染「—」）。 */
  todayAttendanceRate?: number | null
  /** 数据范围：SCHOOL（全校）/ TEACHER（所授课程）/ STUDENT（本人）。 */
  scope?: string
}

export interface Student {
  id: number
  studentNo: string
  name: string
  gender: number
  birthday?: string
  clazzId?: number
  clazzName?: string
  phone?: string
  email?: string
  enrollmentDate?: string
  status: number
  address?: string
  createdAt?: string
}

export interface StudentForm {
  studentNo: string
  name: string
  gender: number
  birthday?: string
  clazzId?: number
  phone?: string
  email?: string
  enrollmentDate?: string
  status: number
  address?: string
}

export interface StudentQuery {
  page: number
  size: number
  keyword?: string
  clazzId?: number
  status?: number
}

export interface Teacher {
  id: number
  teacherNo: string
  name: string
  gender: number
  title?: string
  department?: string
  phone?: string
  email?: string
  createdAt?: string
}

export interface TeacherForm {
  teacherNo: string
  name: string
  gender: number
  title?: string
  department?: string
  phone?: string
  email?: string
}

export interface TeacherQuery {
  page: number
  size: number
  keyword?: string
  department?: string
}

export interface Clazz {
  id: number
  classNo: string
  className: string
  major: string
  grade: number
  headTeacherId?: number
  headTeacherName?: string
  studentCount: number
  createdAt?: string
}

export interface ClazzForm {
  classNo: string
  className: string
  major: string
  grade: number
  headTeacherId?: number
}

export interface ClazzQuery {
  page: number
  size: number
  keyword?: string
  grade?: number
}

export interface Course {
  id: number
  courseNo: string
  courseName: string
  credit: number
  hours: number
  teacherId?: number
  teacherName?: string
  semester: string
  courseType: number
  courseTypeLabel?: string
  /** 选课容量，0/空表示不限（PG-08）。 */
  capacity?: number
  /** 已选人数（PG-08 容量进度）。 */
  selectedCount?: number
  /** 选课窗口（PG-08/PG-10）。 */
  enrollStart?: string
  enrollEnd?: string
  /** 开放年级（入学年份，逗号分隔；空=全部年级，D-2）。 */
  openGrades?: string
  /** 上课时间段（PG-09）。 */
  schedules?: CourseSchedule[]
  createdAt?: string
}

export interface CourseForm {
  courseNo: string
  courseName: string
  credit: number
  hours: number
  teacherId?: number
  semester: string
  courseType: number
  capacity?: number
  enrollStart?: string
  enrollEnd?: string
  openGrades?: string
  schedules?: CourseSchedule[]
}

export interface CourseQuery {
  page: number
  size: number
  keyword?: string
  semester?: string
  teacherId?: number
  courseType?: number
}

export interface Score {
  id: number
  studentId: number
  studentNo?: string
  studentName?: string
  courseId: number
  courseNo?: string
  courseName?: string
  credit?: number
  score: number
  examTerm: string
  remark?: string
  createdAt?: string
}

export interface ScoreForm {
  studentId?: number
  courseId?: number
  score?: number
  examTerm: string
  remark?: string
}

export interface ScoreQuery {
  page: number
  size: number
  keyword?: string
  courseId?: number
  examTerm?: string
  clazzId?: number
}

/* ==========================================================================
 * 前端域需求 v2.0 / design.md v2.0 §5.2（PG-01..PG-25）所需的类型扩展
 * ========================================================================== */

/** 上课时间段（PG-09 课程编辑、PG-10 选课中心冲突提示）。 */
export interface CourseSchedule {
  weekday: number
  startSection: number
  endSection: number
}

/** 选课中心可选课程（PG-10，服务端裁决可选择性并给出原因）。 */
export interface EnrollableCourse {
  courseId: number
  courseNo: string
  courseName: string
  credit: number
  hours: number
  teacherId?: number
  teacherName?: string
  semester: string
  courseType: number
  courseTypeLabel?: string
  capacity?: number
  selectedCount?: number
  enrollStart?: string
  enrollEnd?: string
  openGrades?: string
  /** 本人该课程的选课记录 id；为空表示未选（退课入口据此判断，PG-10）。 */
  enrollmentId?: number | null
  enrollable: boolean
  reason?: string
}

/** 选课记录（PG-11 选课名单）。 */
export interface Enrollment {
  id: number
  studentId: number
  studentNo?: string
  studentName?: string
  clazzName?: string
  courseId: number
  courseNo?: string
  courseName?: string
  enrollTime?: string
  status: number
  statusLabel?: string
}

/** 考勤记录（PG-17 点名 / PG-18 记录与统计 / 我的考勤）。 */
export interface Attendance {
  id: number
  studentId: number
  studentNo?: string
  studentName?: string
  courseId?: number
  courseName?: string
  attendanceDate?: string
  status: number
  statusLabel?: string
  remark?: string
  createdAt?: string
}

/** 考勤统计（D-1 口径；rate 为空表示无数据，须渲染「—」）。 */
export interface AttendanceStats {
  attend: number
  late: number
  leaveCount: number
  absent: number
  total: number
  rate?: number | null
  trend?: ChartItem[]
}

export interface AttendanceTakeItem {
  studentId: number
  status: number
  remark?: string
}

export interface AttendanceTakeForm {
  courseId: number
  attendanceDate: string
  records: AttendanceTakeItem[]
}

export interface AttendanceQuery {
  page: number
  size: number
  courseId?: number
  studentId?: number
  clazzId?: number
  status?: number
  start?: string
  end?: string
}

/** 请假申请（PG-19 审批 / PG-20 我的请假）。 */
export interface Leave {
  id: number
  studentId: number
  studentNo?: string
  studentName?: string
  clazzName?: string
  courseId?: number
  courseName?: string
  startTime?: string
  endTime?: string
  reason?: string
  status: number
  statusLabel?: string
  approverName?: string
  approveRemark?: string
  approvedAt?: string
  createdAt?: string
}

export interface LeaveForm {
  courseId?: number
  startTime: string
  endTime: string
  reason: string
}

export interface LeaveQuery {
  page: number
  size: number
  status?: number
  studentId?: number
  clazzId?: number
}

/** 公告（PG-21 列表 / PG-22 详情）。 */
export interface Announcement {
  id: number
  title: string
  content: string
  publisherId?: number
  publisherName?: string
  publishedAt?: string
  status: number
  statusLabel?: string
  read: boolean
  readCount: number
}

export interface AnnouncementForm {
  title: string
  content: string
}

export interface AnnouncementQuery {
  page: number
  size: number
  keyword?: string
  status?: number
}

/** 账号（PG-23 账号管理）。 */
export interface Account {
  id: number
  username: string
  realName: string
  role: string
  roleLabel?: string
  status: number
  teacherId?: number
  teacherName?: string
  studentId?: number
  studentName?: string
  createdAt?: string
}

export interface AccountForm {
  username: string
  password?: string
  realName: string
  role: string
  status: number
  teacherId?: number
  studentId?: number
}

export interface AccountQuery {
  page: number
  size: number
  keyword?: string
  role?: string
  status?: number
}

/** 成绩变更留痕（PG-12 留痕入口）。 */
export interface ScoreLog {
  id: number
  scoreId: number
  beforeValue?: number | null
  afterValue?: number | null
  operatorId?: number
  operatorName?: string
  createdAt?: string
}

/** 我的成绩与 GPA（PG-15；gpa/totalCredit 为空表示无数据）。 */
export interface ScoreReport {
  gpa?: number | null
  totalCredit?: number | null
  scores: Score[]
}

/** 成绩统计（PG-16）。 */
export interface ScoreStats {
  average?: number | null
  passRate?: number | null
  total: number
  passed: number
  distribution: ChartItem[]
  ranking: ScoreRankItem[]
}

export interface ScoreRankItem {
  studentId: number
  studentNo?: string
  studentName?: string
  score?: number
  rank: number
}

/** 导入结果（PG-05 / PG-14；逐行错误）。 */
export interface ImportError {
  row: number
  field?: string
  value?: string
  reason: string
}

export interface ImportResult {
  total: number
  success: number
  failed: number
  errors: ImportError[]
}

/** 修改密码（PG-24）。 */
export interface PasswordForm {
  oldPassword: string
  newPassword: string
}

// ---------------------------------------------------------------- 宿舍管理

export interface DormBuilding {
  id: number
  buildingNo: string
  name: string
  gender: number
  genderLabel?: string
  floors: number
  status: number
  statusLabel?: string
  remark?: string
  createdAt?: string
}

export interface DormBuildingForm {
  buildingNo: string
  name: string
  gender: number
  floors: number
  remark?: string
}

export interface DormBuildingQuery {
  page: number
  size: number
  keyword?: string
  gender?: number
  status?: number
}

export interface DormRoom {
  id: number
  buildingId: number
  buildingNo?: string
  buildingName?: string
  roomNo: string
  floor: number
  capacity: number
  bedCount: number
  occupiedCount: number
  gender: number
  genderLabel?: string
  status: number
  statusLabel?: string
  remark?: string
  createdAt?: string
}

export interface DormRoomForm {
  buildingId: number
  roomNo: string
  floor: number
  capacity: number
  remark?: string
}

export interface DormRoomQuery {
  page: number
  size: number
  buildingId?: number
  floor?: number
  status?: number
  keyword?: string
}

export interface DormBed {
  id: number
  roomId: number
  bedNo: string
  status: number
  statusLabel?: string
  assignmentId?: number | null
  studentId?: number | null
  studentNo?: string | null
  studentName?: string | null
  clazzName?: string | null
  checkInAt?: string | null
}

export interface DormRoomDetail {
  room: DormRoom
  beds: DormBed[]
}

export interface DormAssignment {
  id: number
  studentId: number
  studentNo?: string
  studentName?: string
  gender?: number
  genderLabel?: string
  clazzId?: number
  clazzName?: string
  buildingId?: number
  buildingNo?: string
  buildingName?: string
  roomId?: number
  roomNo?: string
  bedId?: number
  bedNo?: string
  bedLabel?: string
  checkInAt?: string
  checkOutAt?: string | null
  status: number
  statusLabel?: string
  operatorName?: string
  studentDeleted?: boolean
  createdAt?: string
}

export interface DormAssignmentQuery {
  page: number
  size: number
  studentKeyword?: string
  buildingId?: number
  roomId?: number
  status?: number
}

export interface DormStudentAssign {
  studentId: number
  studentNo: string
  studentName: string
  gender: number
  genderLabel?: string
  clazzId?: number
  clazzName?: string
  studentStatus: number
  studentStatusLabel?: string
  assigned: boolean
  assignmentId?: number | null
  bedId?: number | null
  buildingNo?: string | null
  roomNo?: string | null
  bedNo?: string | null
  bedLabel?: string | null
}

export interface DormStudentQuery {
  page: number
  size: number
  keyword?: string
  clazzId?: number
  onlyUnassigned?: boolean
}

export interface DormInResidenceOption {
  studentId: number
  studentNo: string
  studentName: string
  clazzName?: string
  gender: number
  bedId: number
  bedLabel?: string
}

export interface DormTransfer {
  id: number
  studentId: number
  studentNo?: string
  studentName?: string
  clazzName?: string
  fromBedId?: number
  fromBedLabel?: string
  toBedId?: number
  toBedLabel?: string
  reason?: string
  status: number
  statusLabel?: string
  applicantId?: number
  applicantName?: string
  createdAt?: string
  approverId?: number | null
  approverName?: string | null
  approveRemark?: string | null
  approvedAt?: string | null
}

export interface DormTransferQuery {
  page: number
  size: number
  status?: number
  studentKeyword?: string
  studentId?: number
}

export interface DormTransferCreateForm {
  studentId: number
  toBedId: number
  reason: string
}

export interface DormStudentHistory {
  studentId: number
  studentNo: string
  studentName: string
  gender: number
  genderLabel?: string
  clazzName?: string
  studentStatus: number
  studentStatusLabel?: string
  studentDeleted?: boolean
  assignments: DormAssignment[]
  transfers: DormTransfer[]
}
