<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useUserStore } from '@/store/user'

interface MenuItem {
  path: string
  title: string
  icon: string
}

const menus: MenuItem[] = [
  { path: '/dashboard', title: '数据看板', icon: 'DataLine' },
  { path: '/students', title: '学生管理', icon: 'User' },
  { path: '/teachers', title: '教师管理', icon: 'Avatar' },
  { path: '/classes', title: '班级管理', icon: 'School' },
  { path: '/courses', title: '课程管理', icon: 'Reading' },
  { path: '/scores', title: '成绩管理', icon: 'Medal' }
]

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const collapsed = ref(false)

const activeMenu = computed(() => route.path)
const pageTitle = computed(() => (route.meta.title as string) || '')
const roleLabel = computed(() => (userStore.isAdmin ? '管理员' : '教师'))

onMounted(async () => {
  if (!userStore.user) {
    try {
      await userStore.fetchProfile()
    } catch {
      // 由请求拦截器统一处理未登录跳转
    }
  }
})

async function handleLogout(): Promise<void> {
  await ElMessageBox.confirm('确认退出登录？', '提示', { type: 'warning' })
  await userStore.logout()
  router.push({ name: 'login' })
}
</script>

<template>
  <el-container class="layout">
    <el-aside :width="collapsed ? '64px' : '220px'" class="aside">
      <div class="brand">
        <el-icon :size="22" color="#fff"><School /></el-icon>
        <span v-if="!collapsed" class="brand-text">学生管理系统</span>
      </div>
      <el-menu
        :default-active="activeMenu"
        :collapse="collapsed"
        :collapse-transition="false"
        router
        background-color="#1f2d3d"
        text-color="#c8d2e0"
        active-text-color="#ffffff"
        class="menu"
      >
        <el-menu-item v-for="item in menus" :key="item.path" :index="item.path">
          <el-icon><component :is="item.icon" /></el-icon>
          <template #title>{{ item.title }}</template>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="header-left">
          <el-icon class="collapse-btn" :size="20" @click="collapsed = !collapsed">
            <component :is="collapsed ? 'Expand' : 'Fold'" />
          </el-icon>
          <span class="header-title">{{ pageTitle }}</span>
        </div>
        <div class="header-right">
          <el-tag size="small" :type="userStore.isAdmin ? 'danger' : 'info'" effect="plain">
            {{ roleLabel }}
          </el-tag>
          <el-dropdown trigger="click">
            <span class="user-entry">
              <el-avatar :size="28" class="avatar">{{ userStore.displayName.slice(0, 1) }}</el-avatar>
              <span class="user-name">{{ userStore.displayName }}</span>
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>{{ userStore.user?.username }}</el-dropdown-item>
                <el-dropdown-item divided @click="handleLogout">
                  <el-icon><SwitchButton /></el-icon>退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="main">
        <RouterView />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.layout {
  height: 100vh;
}

.aside {
  background: #1f2d3d;
  transition: width 0.2s ease;
  overflow: hidden;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 60px;
  padding: 0 20px;
  color: #fff;
  font-weight: 600;
  font-size: 16px;
  white-space: nowrap;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
}

.brand-text {
  letter-spacing: 1px;
}

.menu {
  border-right: none;
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #e8ebf0;
  height: 60px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 14px;
}

.collapse-btn {
  cursor: pointer;
  color: #5a6779;
}

.header-title {
  font-size: 16px;
  font-weight: 600;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 14px;
}

.user-entry {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  outline: none;
}

.avatar {
  background: #2f6fed;
  color: #fff;
  font-size: 13px;
}

.user-name {
  font-size: 14px;
}

.main {
  background: var(--sms-bg);
  padding: 18px;
  overflow-y: auto;
}
</style>
