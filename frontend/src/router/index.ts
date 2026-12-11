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
  }
}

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
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('@/views/DashboardView.vue'),
        meta: { title: '数据看板', roles: [ROLE.ADMIN, ROLE.TEACHER, ROLE.STUDENT] }
      },
      {
        path: 'students',
        name: 'students',
        component: () => import('@/views/StudentView.vue'),
        meta: { title: '学生管理', roles: [ROLE.ADMIN, ROLE.TEACHER] }
      },
      {
        path: 'teachers',
        name: 'teachers',
        component: () => import('@/views/TeacherView.vue'),
        meta: { title: '教师管理', roles: [ROLE.ADMIN] }
      },
      {
        path: 'classes',
        name: 'classes',
        component: () => import('@/views/ClazzView.vue'),
        meta: { title: '班级管理', roles: [ROLE.ADMIN, ROLE.TEACHER] }
      },
      {
        path: 'courses',
        name: 'courses',
        component: () => import('@/views/CourseView.vue'),
        meta: { title: '课程管理', roles: [ROLE.ADMIN, ROLE.TEACHER] }
      },
      {
        path: 'scores',
        name: 'scores',
        component: () => import('@/views/ScoreView.vue'),
        meta: { title: '成绩管理', roles: [ROLE.ADMIN, ROLE.TEACHER] }
      }
    ]
  },
  {
    // 未匹配路径渲染 404 页，不再静默跳看板（FR-NAV-03）。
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

  // 已登录但角色不符：渲染 403 页，不静默跳看板（FR-NAV-02）。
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
