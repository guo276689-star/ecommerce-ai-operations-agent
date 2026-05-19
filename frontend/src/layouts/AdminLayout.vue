<template>
  <el-container class="admin-layout">
    <el-aside width="220px" class="aside">
      <div class="brand">
        <span class="brand-icon">&#9876;</span>
        运营监管台
      </div>
      <el-menu :default-active="activeMenu" router class="side-menu">
        <el-menu-item index="/admin/dashboard">
          <span>📊 数据概览</span>
        </el-menu-item>
        <el-menu-item index="/admin/users">
          <span>👥 用户管理</span>
        </el-menu-item>
        <el-menu-item index="/admin/ledger">
          <span>📋 积分流水</span>
        </el-menu-item>
        <el-menu-item index="/admin/products">
          <span>🛒 商品配置</span>
        </el-menu-item>
        <el-menu-item index="/admin/redemption">
          <span>🎫 积分卡密</span>
        </el-menu-item>
        <el-menu-item index="/admin/usage">
          <span>🔑 Token 监控</span>
        </el-menu-item>
        <el-menu-item index="/admin/orders">
          <span>💳 支付订单</span>
        </el-menu-item>
        <el-menu-item index="/admin/audit">
          <span>📝 操作审计</span>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container class="main-area">
      <el-header class="header">
        <div></div>
        <div class="user-bar">
          <span class="username">{{ username }}</span>
          <el-button link type="danger" @click="logout" class="logout-btn">退出</el-button>
        </div>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()
const activeMenu = computed(() => route.path)
const username = localStorage.getItem('username') || '管理员'

function logout() {
  localStorage.removeItem('token')
  localStorage.removeItem('username')
  localStorage.removeItem('role')
  router.push('/admin/login')
}
</script>

<style scoped>
.admin-layout {
  min-height: 100vh;
}

/* Sidebar */
.aside {
  background: var(--color-sidebar);
  overflow: hidden;
}
.brand {
  color: #f9fafb;
  font-size: 16px;
  font-weight: 700;
  padding: 20px 16px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  display: flex;
  align-items: center;
  gap: 10px;
}
.brand-icon {
  font-size: 18px;
  opacity: 0.7;
}
.side-menu {
  background: transparent !important;
  border-right: none !important;
  padding: 8px;
}
.aside :deep(.el-menu-item) {
  color: var(--color-sidebar-text);
  border-radius: var(--radius);
  margin-bottom: 2px;
  height: 42px;
  line-height: 42px;
  font-size: 13px;
  transition: background var(--transition-fast), color var(--transition-fast);
}
.aside :deep(.el-menu-item:hover) {
  background: var(--color-sidebar-hover);
  color: #fff;
}
.aside :deep(.el-menu-item.is-active) {
  background: var(--color-sidebar-active);
  color: var(--color-sidebar-text-active);
  font-weight: 500;
}

/* Header */
.main-area {
  flex-direction: column;
}
.header {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 12px;
  background: var(--color-bg-card);
  border-bottom: 1px solid var(--color-border);
  height: var(--header-h);
  padding: 0 24px;
  flex-shrink: 0;
}
.user-bar {
  display: flex;
  align-items: center;
  gap: 10px;
}
.username {
  font-size: 13px;
  color: var(--color-fg);
}
.logout-btn {
  font-size: 13px;
}

/* Main */
.main {
  background: var(--color-bg);
  padding: 20px 24px;
  min-height: 0;
}
</style>
