import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { getToken } from '@/api/request'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { public: true, title: '登录' }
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
        meta: { title: '数据看板' }
      },
      {
        path: 'students',
        name: 'students',
        component: () => import('@/views/StudentView.vue'),
        meta: { title: '学生管理' }
      },
      {
        path: 'teachers',
        name: 'teachers',
        component: () => import('@/views/TeacherView.vue'),
        meta: { title: '教师管理' }
      },
      {
        path: 'classes',
        name: 'classes',
        component: () => import('@/views/ClazzView.vue'),
        meta: { title: '班级管理' }
      },
      {
        path: 'courses',
        name: 'courses',
        component: () => import('@/views/CourseView.vue'),
        meta: { title: '课程管理' }
      },
      {
        path: 'scores',
        name: 'scores',
        component: () => import('@/views/ScoreView.vue'),
        meta: { title: '成绩管理' }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/dashboard'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · 学生管理系统` : '学生管理系统'
  const loggedIn = Boolean(getToken())
  if (!to.meta.public && !loggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.name === 'login' && loggedIn) {
    return { name: 'dashboard' }
  }
  return true
})

export default router
