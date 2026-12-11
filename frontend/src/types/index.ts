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
