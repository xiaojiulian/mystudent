/** 服务端统一响应结构：{ code, message, data }，code === 0 表示成功。 */
export interface ApiEnvelope<T> {
  code: number
  message: string
  data: T
}

/** 登录用户信息（UserInfoVO）。 */
export interface UserInfo {
  id: number | null
  username: string
  realName: string
  role: string
  /** 绑定档案 id：学生为 studentId，管理员为空。 */
  refId: number | null
}

/** 兼容别名（与 UserInfo 同构）。 */
export type SessionUser = UserInfo

/** 登录结果（LoginVO）。 */
export interface LoginResult {
  token: string
  tokenType: string
  /** 有效期秒数。 */
  expiresIn: number
  user: UserInfo
}

/** 考勤统计（AttendanceStatsVO，D-1 口径）。 */
export interface AttendanceStats {
  attend: number
  late: number
  leaveCount: number
  absent: number
  /** 应到 = 出勤 + 迟到 + 请假 + 缺勤。 */
  total: number
  /** 出勤率（%）；无数据为 null。 */
  rate: number | null
}

/** 考勤记录（AttendanceVO）。 */
export interface Attendance {
  id: number
  courseId: number | null
  courseName: string | null
  attendanceDate: string
  status: number | null
  statusLabel: string | null
  remark: string | null
}

/** 兼容别名。 */
export type AttendanceRecord = Attendance

/** 分页结果（PageResult）。 */
export interface PageResult<T> {
  records: T[]
  total: number
  page: number
  size: number
}

/** 成绩明细（ScoreVO）。 */
export interface Score {
  id: number
  courseId: number | null
  courseNo: string | null
  courseName: string | null
  credit: number | null
  score: number | null
  examTerm: string | null
  remark: string | null
}

/** 成绩单与 GPA（ScoreReportVO）。 */
export interface ScoreReport {
  gpa: number | null
  totalCredit: number | null
  scores: Score[]
}

/** 上课时间段（CourseScheduleVO）。 */
export interface CourseSchedule {
  weekday: number | null
  startSection: number | null
  endSection: number | null
}

/** 本人已选课程（MyCourseVO）。 */
export interface MyCourse {
  courseId: number
  courseNo: string | null
  courseName: string | null
  credit: number | null
  hours: number | null
  teacherId: number | null
  teacherName: string | null
  semester: string | null
  courseType: number | null
  courseTypeLabel: string | null
  enrollTime: string | null
  schedules: CourseSchedule[]
}
