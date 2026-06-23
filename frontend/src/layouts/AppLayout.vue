<template>
  <el-container class="app-layout">
    <el-aside width="232px" class="sidebar">
      <div class="brand">
        <div class="brand-mark">
          <el-icon><Lightning /></el-icon>
        </div>
        <div>
          <strong>振坤 AI 能效体检系统</strong>
        </div>
      </div>
      <el-scrollbar>
        <el-menu router :default-active="$route.path" background-color="transparent" text-color="#c9d8ef" active-text-color="#ffffff">
          <template v-for="route in menuRoutes" :key="route.path">
            <el-sub-menu v-if="route.children?.length" :index="route.path">
              <template #title>
                <el-icon><component :is="route.meta?.icon" /></el-icon>
                <span>{{ route.meta?.title }}</span>
              </template>
              <el-menu-item v-for="child in route.children" :key="`${route.path}/${child.path}`" :index="`${route.path}/${child.path}`">
                {{ child.meta?.title }}
              </el-menu-item>
            </el-sub-menu>
            <el-menu-item v-else :index="route.path">
              <el-icon><component :is="route.meta?.icon" /></el-icon>
              <span>{{ route.meta?.title }}</span>
            </el-menu-item>
          </template>
        </el-menu>
      </el-scrollbar>
    </el-aside>

    <el-container>
      <el-header class="topbar">
        <div class="top-left">
          <el-button class="collapse-btn" text :icon="Fold" />
          <el-breadcrumb separator="/">
            <el-breadcrumb-item>首页</el-breadcrumb-item>
            <el-breadcrumb-item>{{ $route.meta.title }}</el-breadcrumb-item>
          </el-breadcrumb>
        </div>
        <div class="top-actions">
          <el-input class="top-search" placeholder="搜索客户、建筑、设备、测点等" :suffix-icon="Search" />
          <el-badge :value="12">
            <el-button text circle :icon="Bell" />
          </el-badge>
          <el-button text circle :icon="QuestionFilled" />
          <el-avatar :size="38" class="engineer-avatar">工</el-avatar>
          <span class="welcome">欢迎您，{{ user.name }}</span>
          <el-dropdown>
            <el-button type="primary" size="small">
              {{ user.role }}<el-icon class="el-icon--right"><ArrowDown /></el-icon>
            </el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item>个人中心</el-dropdown-item>
                <el-dropdown-item divided @click="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import { ArrowDown, Bell, Fold, Lightning, QuestionFilled, Search } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import { menuRoutes } from '@/router'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const user = useUserStore()

const logout = () => {
  user.logout()
  router.push('/login')
}
</script>

<style scoped>
.app-layout {
  min-height: 100vh;
}

.sidebar {
  background: linear-gradient(180deg, var(--zk-sidebar), var(--zk-sidebar-deep));
  color: #fff;
}

.brand {
  height: 72px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 16px;
  border-bottom: 1px solid rgb(255 255 255 / 10%);
}

.brand-mark {
  flex: 0 0 38px;
  width: 38px;
  height: 38px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: linear-gradient(135deg, #12c8df, #0b64d8);
  font-size: 22px;
}

.brand strong {
  display: block;
  max-width: 146px;
  overflow: hidden;
  font-size: 14px;
  letter-spacing: 0;
  line-height: 1.35;
  white-space: nowrap;
  text-overflow: ellipsis;
}

:deep(.el-menu) {
  border-right: 0;
  padding: 10px;
}

:deep(.el-menu-item),
:deep(.el-sub-menu__title) {
  height: 42px;
  border-radius: 6px;
}

:deep(.el-menu-item.is-active) {
  background: #0b64d8;
}

.topbar {
  height: 58px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid var(--zk-border);
  background: #fff;
}

.top-left {
  display: flex;
  align-items: center;
  gap: 14px;
}

.collapse-btn {
  color: #102449;
  font-size: 18px;
}

.top-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.top-search {
  width: 360px;
}

.welcome {
  color: #33445f;
  font-size: 13px;
}

.engineer-avatar {
  background: linear-gradient(135deg, #cde6ff, #0b64d8);
  color: #fff;
  font-weight: 700;
}

.main {
  padding: 18px 20px;
  background: var(--zk-bg);
}
</style>
