import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { clearToken, getToken } from '@/api/request'
import { useUserStore } from '@/store/user'
import { ROLE } from '@/config/roles'

declare module 'vue-router' {
  interface RouteMeta {
    /** 无需登录即可访问。 */
    public?: boolean
    /** 页面标题（写入 document.title 与页内 h1 的基准）。 */
    title?: string
    /** 允许访问的角色；缺省表示登录即可访问（FR-NAV-02）。 */
    roles?: string[]
    /** 该路由仅展示当前登录主体本人数据（如学生本人档案 /students/me）。 */
    selfOnly?: boolean
  }
}

const A = ROLE.ADMIN
const T = ROLE.TEACHER
const S = ROLE.STUDENT

/**
 * 路由表（对齐 design.md v2.0 §5.2「页面清单 PG-01..PG-25」）。
 *
 * 受保护路由一律声明 `meta.roles`；缺角色访问渲染 403 页而非静默跳看板（FR-NAV-02/03）。
 * 注意子路由顺序：`students/me` 必须在 `students/:id` 之前，否则 "me" 会被当作 id。
 */
const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { public: true, title: '登录' }
  },
  {
    path: '/403',
    name: 'forbidden',
    component: () => import('@/views/ForbiddenView.vue'),
    meta: { public: true, title: '无权访问' }
  },
  {
    path: '/',
    component: () => import('@/views/LayoutView.vue'),
    redirect: '/dashboard',
    children: [
      // PG-02 数据看板
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('@/views/DashboardView.vue'),
        meta: { title: '数据看板', roles: [A, T, S] }
      },
      // PG-03 学生列表
      {
        path: 'students',
        name: 'students',
        component: () => import('@/views/StudentView.vue'),
        meta: { title: '学籍管理', roles: [A, T] }
      },
      // PG-04 学生档案（学生本人，D-3）
      {
        path: 'students/me',
        name: 'student-profile-self',
        component: () => import('@/views/StudentDetailView.vue'),
        meta: { title: '我的档案', roles: [S], selfOnly: true }
      },
      // PG-04 学生档案（A/T 查看指定学生）
      {
        path: 'students/:id',
        name: 'student-detail',
        component: () => import('@/views/StudentDetailView.vue'),
        meta: { title: '学生档案', roles: [A, T] }
      },
      // PG-06 班级列表
      {
        path: 'classes',
        name: 'classes',
        component: () => import('@/views/ClazzView.vue'),
        meta: { title: '班级管理', roles: [A, T] }
      },
      // PG-07 班级详情
      {
        path: 'classes/:id',
        name: 'clazz-detail',
        component: () => import('@/views/ClazzDetailView.vue'),
        meta: { title: '班级详情', roles: [A, T] }
      },
      // 教师管理（既有页面，A）
      {
        path: 'teachers',
        name: 'teachers',
        component: () => import('@/views/TeacherView.vue'),
        meta: { title: '教师管理', roles: [A] }
      },
      // PG-08 课程列表
      {
        path: 'courses',
        name: 'courses',
        component: () => import('@/views/CourseView.vue'),
        meta: { title: '课程管理', roles: [A, T] }
      },
      // PG-11 选课名单
      {
        path: 'courses/:id/enrollments',
        name: 'course-enrollments',
        component: () => import('@/views/CourseEnrollmentsView.vue'),
        meta: { title: '选课名单', roles: [A, T] }
      },
      // PG-10 选课中心（学生）
      {
        path: 'enrollment',
        name: 'enrollment',
        component: () => import('@/views/EnrollmentView.vue'),
        meta: { title: '选课中心', roles: [S] }
      },
      // PG-12 成绩管理
      {
        path: 'scores',
        name: 'scores',
        component: () => import('@/views/ScoreView.vue'),
        meta: { title: '成绩管理', roles: [A, T] }
      },
      // PG-16 成绩统计
      {
        path: 'scores/stats',
        name: 'score-stats',
        component: () => import('@/views/ScoreStatsView.vue'),
        meta: { title: '成绩统计', roles: [A, T] }
      },
      // PG-15 我的成绩（学生）
      {
        path: 'my/scores',
        name: 'my-scores',
        component: () => import('@/views/MyScoresView.vue'),
        meta: { title: '我的成绩', roles: [S] }
      },
      // PG-18 考勤记录与统计
      {
        path: 'attendance',
        name: 'attendance',
        component: () => import('@/views/AttendanceView.vue'),
        meta: { title: '考勤管理', roles: [A, T] }
      },
      // PG-17 点名
      {
        path: 'attendance/take',
        name: 'attendance-take',
        component: () => import('@/views/AttendanceTakeView.vue'),
        meta: { title: '考勤点名', roles: [A, T] }
      },
      // 我的考勤（学生）
      {
        path: 'my/attendance',
        name: 'my-attendance',
        component: () => import('@/views/MyAttendanceView.vue'),
        meta: { title: '我的考勤', roles: [S] }
      },
      // PG-19 请假审批
      {
        path: 'leaves',
        name: 'leaves',
        component: () => import('@/views/LeaveView.vue'),
        meta: { title: '请假审批', roles: [A, T] }
      },
      // PG-20 我的请假（学生）
      {
        path: 'my/leaves',
        name: 'my-leaves',
        component: () => import('@/views/MyLeaveView.vue'),
        meta: { title: '我的请假', roles: [S] }
      },
      // PG-21 公告列表
      {
        path: 'announcements',
        name: 'announcements',
        component: () => import('@/views/AnnouncementView.vue'),
        meta: { title: '通知公告', roles: [A, T, S] }
      },
      // PG-22 公告详情/编辑
      {
        path: 'announcements/:id',
        name: 'announcement-detail',
        component: () => import('@/views/AnnouncementDetailView.vue'),
        meta: { title: '公告详情', roles: [A, T, S] }
      },
      // PG-23 账号管理
      {
        path: 'accounts',
        name: 'accounts',
        component: () => import('@/views/AccountView.vue'),
        meta: { title: '账号管理', roles: [A] }
      },
      // 宿舍管理（仅 ADMIN）
      {
        path: 'dorm/rooms',
        name: 'dorm-rooms',
        component: () => import('@/views/DormRoomView.vue'),
        meta: { title: '宿舍房间与床位', roles: [A] }
      },
      {
        path: 'dorm/assign',
        name: 'dorm-assign',
        component: () => import('@/views/DormAssignView.vue'),
        meta: { title: '宿舍分配', roles: [A] }
      },
      {
        path: 'dorm/transfers',
        name: 'dorm-transfers',
        component: () => import('@/views/DormTransferView.vue'),
        meta: { title: '调宿申请', roles: [A] }
      },
      // PG-24 个人中心
      {
        path: 'profile',
        name: 'profile',
        component: () => import('@/views/ProfileView.vue'),
        meta: { title: '个人中心', roles: [A, T, S] }
      }
    ]
  },
  {
    // PG-25：未匹配路径渲染 404 页，不再静默跳看板（FR-NAV-03 / FR-ERR-02）。
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/views/NotFoundView.vue'),
    meta: { public: true, title: '页面不存在' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior() {
    return { top: 0 }
  }
})

/** 仅允许站内路径作为 redirect 目标，避免开放重定向（FR-LOGIN-05）。 */
export function safeRedirect(raw: unknown, fallback = '/dashboard'): string {
  if (typeof raw !== 'string' || !raw.startsWith('/') || raw.startsWith('//')) {
    return fallback
  }
  return raw
}

router.beforeEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · 学生管理系统` : '学生管理系统'
  const loggedIn = Boolean(getToken())

  if (!to.meta.public && !loggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  if (to.name === 'login' && loggedIn) {
    const redirect = safeRedirect(to.query.redirect)
    return redirect === '/dashboard' ? { name: 'dashboard' } : redirect
  }

  // 已登录但角色不符：渲染 403 页，不静默跳看板（FR-NAV-02 / FR-ERR-01）。
  const allowed = to.meta.roles
  if (loggedIn && allowed && allowed.length > 0) {
    // 角色唯一来源为 store（与登录/资料刷新一致），不再单独解析 localStorage 造成双数据源。
    const role = useUserStore().role
    if (!role) {
      // 有 token 但无用户信息（本地会话被清理/损坏）：若渲染 403，其「返回看板」仍会命中
      // 带 roles 的路由 → 形成 403 回环。此处清会话并回登录页重新认证（FR-LOGIN-06 / D-12）。
      clearToken()
      return { name: 'login', query: { redirect: to.fullPath } }
    }
    if (!allowed.includes(role)) {
      return { name: 'forbidden', query: { from: to.fullPath } }
    }
  }

  return true
})

/**
 * 路由切换后把焦点移到页面主标题（h1），便于键盘与读屏用户感知页面已变化（FR-NAV-05 / FR-A11Y-02）。
 * 使用 requestAnimationFrame 等待新页面渲染完成。
 */
router.afterEach(() => {
  requestAnimationFrame(() => {
    const heading = document.querySelector<HTMLElement>('main [data-page-heading]')
      ?? document.querySelector<HTMLElement>('main h1')
    if (heading) {
      heading.setAttribute('tabindex', '-1')
      heading.focus({ preventScroll: true })
    }
  })
})

export default router
