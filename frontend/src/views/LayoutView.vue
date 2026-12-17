<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import { activeMenuPath, menusForRole } from '@/config/menu'
import { roleLabel as toRoleLabel, roleTagType } from '@/config/roles'
import { confirmAction } from '@/composables/useConfirm'

const COLLAPSE_KEY = 'sms_nav_collapsed'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const collapsed = ref(readCollapsed())

const activeMenu = computed(() => activeMenuPath(route.path))
const pageTitle = computed(() => (route.meta.title as string) || '')
const roleText = computed(() => toRoleLabel(userStore.role))
const roleTag = computed(() => roleTagType(userStore.role))
const menus = computed(() => menusForRole(userStore.role))

function readCollapsed(): boolean {
  return localStorage.getItem(COLLAPSE_KEY) === '1'
}

/** 折叠状态：会话内持久化（Q-16）。侧栏 <1200 默认折叠由 CSS/JS 计算。 */
function toggleCollapse(): void {
  collapsed.value = !collapsed.value
  localStorage.setItem(COLLAPSE_KEY, collapsed.value ? '1' : '0')
  // 图表重绘由 BaseChart 的 ResizeObserver 观察容器尺寸变化（FR-RSP-03）。
}

/** 与 CSS 断点联动：<1200 默认折叠（若用户未显式展开）。 */
function applyResponsiveDefault(): void {
  const stored = localStorage.getItem(COLLAPSE_KEY)
  if (stored === null && window.innerWidth < 1200) {
    collapsed.value = true
  }
}

onMounted(async () => {
  applyResponsiveDefault()
  if (!userStore.user) {
    try {
      await userStore.fetchProfile()
    } catch {
      // 401 由请求层统一处理（跳登录并保留 redirect）
    }
  }
})


async function handleLogout(): Promise<void> {
  const ok = await confirmAction('确认退出登录？', { title: '退出登录', confirmText: '退出登录' })
  if (!ok) {
    return
  }
  await userStore.logout()
  router.push({ name: 'login' })
}
</script>

<template>
  <div class="layout">
    <a class="skip-link" href="#main-content">跳到主内容</a>

    <el-container class="layout-inner">
      <el-aside :width="collapsed ? '64px' : '220px'" class="aside">
        <div class="brand">
          <el-icon :size="22" color="#fff" aria-hidden="true"><School /></el-icon>
          <span v-if="!collapsed" class="brand-text">学生管理系统</span>
        </div>
        <nav id="app-nav" aria-label="主导航">
          <el-menu
            :default-active="activeMenu"
            :default-openeds="['/dorm']"
            :collapse="collapsed"
            :collapse-transition="false"
            router
            background-color="#1f2d3d"
            text-color="#c8d2e0"
            active-text-color="#ffffff"
            class="menu"
          >
            <template v-for="item in menus" :key="item.path">
              <el-sub-menu v-if="item.children?.length" :index="item.path">
                <template #title>
                  <el-icon aria-hidden="true"><component :is="item.icon" /></el-icon>
                  <span>{{ item.title }}</span>
                </template>
                <el-menu-item v-for="child in item.children" :key="child.path" :index="child.path">
                  <el-icon aria-hidden="true"><component :is="child.icon" /></el-icon>
                  <template #title>{{ child.title }}</template>
                </el-menu-item>
              </el-sub-menu>
              <el-menu-item v-else :index="item.path">
                <el-icon aria-hidden="true"><component :is="item.icon" /></el-icon>
                <template #title>{{ item.title }}</template>
              </el-menu-item>
            </template>
          </el-menu>
        </nav>
      </el-aside>

      <el-container class="layout-body">
        <el-header class="header">
          <div class="header-left">
            <button
              type="button"
              class="collapse-btn"
              :aria-label="collapsed ? '展开导航' : '收起导航'"
              :aria-expanded="!collapsed"
              aria-controls="app-nav"
              @click="toggleCollapse"
            >
              <el-icon :size="20" aria-hidden="true">
                <component :is="collapsed ? 'Expand' : 'Fold'" />
              </el-icon>
            </button>
            <span class="header-title">{{ pageTitle }}</span>
          </div>
          <div class="header-right">
            <el-tag size="small" :type="roleTag" effect="plain">{{ roleText }}</el-tag>
            <el-dropdown trigger="click">
              <button type="button" class="user-entry" :aria-label="`当前用户 ${userStore.displayName || '未知'}，打开用户菜单`">
                <el-avatar :size="28" class="avatar" aria-hidden="true">
                  {{ (userStore.displayName || '?').slice(0, 1) }}
                </el-avatar>
                <span class="user-name">{{ userStore.displayName }}</span>
                <el-icon aria-hidden="true"><ArrowDown /></el-icon>
              </button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item disabled>{{ userStore.user?.username }}</el-dropdown-item>
                  <el-dropdown-item divided @click="handleLogout">
                    <el-icon aria-hidden="true"><SwitchButton /></el-icon>退出登录
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </div>
        </el-header>

        <el-main id="main-content" class="main" tabindex="-1">
          <RouterView />
        </el-main>
      </el-container>
    </el-container>
  </div>
</template>

<style scoped>
.layout {
  height: 100vh;
}

.layout-inner {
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
  overflow: hidden;
}

.brand-text {
  letter-spacing: 1px;
}

.menu {
  border-right: none;
}

.layout-body {
  min-width: 0;
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #e8ebf0;
  height: 60px;
  padding: 0 16px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

/* 折叠按钮：原生 button，32×32 可点击目标，键盘可达（FR-A11Y-06 / FR-RSP-09）。 */
.collapse-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border: 1px solid transparent;
  background: transparent;
  border-radius: 6px;
  color: #5a6779;
  cursor: pointer;
}

.collapse-btn:hover {
  background: #f1f4f9;
}

.header-title {
  font-size: 16px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-shrink: 0;
}

.user-entry {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 4px 6px;
  border: none;
  background: transparent;
  border-radius: 6px;
  cursor: pointer;
  color: inherit;
  font: inherit;
}

.avatar {
  background: var(--sms-primary);
  color: #fff;
  font-size: 13px;
}

.user-name {
  font-size: 14px;
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.main {
  background: var(--sms-bg);
  padding: 18px;
  overflow-y: auto;
  max-width: 1440px;
  width: 100%;
  margin: 0 auto;
}

.main:focus {
  outline: none;
}

@media (max-width: 1023px) {
  .main {
    padding: 12px;
  }

  .header {
    padding: 0 12px;
  }
}
</style>
