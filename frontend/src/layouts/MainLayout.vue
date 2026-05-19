<template>
  <el-container class="layout">
    <el-aside width="220px" class="aside">
      <div class="brand">
        <span class="brand-dot"></span>
        电商运营 Agent
      </div>
      <el-menu :default-active="activeMenu" router class="side-menu">
        <el-menu-item index="/dashboard">
          <el-icon><Odometer /></el-icon>
          <span>运营工作台</span>
        </el-menu-item>
        <el-menu-item index="/dashboard/shops">
          <el-icon><Shop /></el-icon>
          <span>我的店铺</span>
        </el-menu-item>
        <el-menu-item index="/dashboard/compare">
          <el-icon><TrendCharts /></el-icon>
          <span>竞品分析</span>
        </el-menu-item>
        <el-menu-item index="/dashboard/upload">
          <el-icon><UploadFilled /></el-icon>
          <span>数据分析</span>
        </el-menu-item>
        <el-menu-item index="/dashboard/reports">
          <el-icon><Document /></el-icon>
          <span>历史报告</span>
        </el-menu-item>
        <el-menu-item index="/dashboard/account" @click="guardPro($event, '/dashboard/account')">
          <el-icon><User /></el-icon>
          <span>用户画像</span>
          <el-icon v-if="!isPro" class="lock"><Lock /></el-icon>
        </el-menu-item>
        <el-menu-item index="/dashboard/billing">
          <el-icon><Wallet /></el-icon>
          <span>账单充值</span>
        </el-menu-item>
        <el-menu-item index="/dashboard/settings">
          <el-icon><Setting /></el-icon>
          <span>账户设置</span>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container class="main-area">
      <el-header class="header">
        <span class="page-title">{{ pageTitle }}</span>
        <div class="user-bar">
          <el-tag :type="isPro ? 'warning' : ''" effect="plain" size="small" round>{{ planLabel }}</el-tag>
          <span class="credits">{{ balance }} 积分</span>
          <span class="quota">免费 {{ remaining }}/{{ freeTotal }}</span>
          <span class="username">{{ username }}</span>
          <el-button type="primary" size="small" @click="goBilling" round>充值</el-button>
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
import { ref, computed, onMounted, provide } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Odometer,
  UploadFilled,
  Document,
  User,
  Setting,
  Lock,
  Wallet,
  Shop,
  TrendCharts
} from '@element-plus/icons-vue'
import request from '../api/request'

const route = useRoute()
const router = useRouter()
const username = computed(() => localStorage.getItem('username') || '用户')
const planInfo = ref({
  planType: 'free',
  planLabel: '免费版',
  remaining: 1,
  freeTotal: 1,
  balance: 0,
  pro: false
})

const isPro = computed(() => planInfo.value.pro === true)
const planLabel = computed(() => planInfo.value.planLabel || '免费版')
const remaining = computed(() => planInfo.value.freeRemaining ?? planInfo.value.remaining ?? 0)
const freeTotal = computed(() => planInfo.value.freeTotal ?? 1)
const balance = computed(() => planInfo.value.balance ?? 0)
const activeMenu = computed(() => route.path)
const pageTitle = computed(() => {
  const map = {
    '/dashboard': '运营工作台',
    '/dashboard/shops': '我的店铺',
    '/dashboard/compare': '竞品分析',
    '/dashboard/upload': '数据分析',
    '/dashboard/reports': '历史报告',
    '/dashboard/account': '用户画像',
    '/dashboard/settings': '账户设置',
    '/dashboard/billing': '账单充值'
  }
  return map[route.path] || '电商运营 Agent'
})

async function loadPlan() {
  try {
    const data = await request.get('/user/me')
    planInfo.value = {
      planType: data.planType || 'free',
      planLabel: data.planLabel || '免费版',
      remaining: data.remaining ?? 0,
      freeRemaining: data.freeRemaining ?? data.remaining ?? 0,
      freeTotal: data.freeTotal ?? 1,
      balance: data.balance ?? 0,
      expireAt: data.expireAt,
      pro: data.pro === true
    }
  } catch {
    /* ignore */
  }
}

function goBilling() {
  router.push('/dashboard/billing')
}

function showUpgrade() {
  ElMessageBox.confirm(
    '购买 Pro 套餐可使用多 Agent、SQL 查询、PDF 导出与每日自动日报；也可充值积分按次使用。',
    '开通 Pro / 充值',
    { confirmButtonText: '前往账单页', cancelButtonText: '取消', type: 'warning' }
  )
    .then(() => goBilling())
    .catch(() => {})
}

function guardPro(event, path) {
  if (!isPro.value) {
    event.preventDefault()
    showUpgrade()
    return
  }
  router.push(path)
}

async function logout() {
  try {
    await request.post('/auth/logout')
  } catch {
    /* ignore */
  }
  localStorage.removeItem('token')
  localStorage.removeItem('username')
  localStorage.removeItem('role')
  router.push('/login')
}

provide('planInfo', planInfo)
provide('refreshPlan', loadPlan)
provide('showUpgrade', showUpgrade)

onMounted(loadPlan)
</script>

<style scoped>
.layout {
  min-height: 100vh;
}

/* Sidebar */
.aside {
  background: var(--color-sidebar);
  color: #fff;
  overflow: hidden;
}
.brand {
  padding: 20px 16px;
  font-weight: 700;
  font-size: 15px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  display: flex;
  align-items: center;
  gap: 10px;
}
.brand-dot {
  width: 8px; height: 8px; border-radius: 50%;
  background: var(--color-secondary);
  box-shadow: 0 0 8px rgba(59, 130, 246, 0.6);
  flex-shrink: 0;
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
.aside :deep(.el-menu-item .el-icon) {
  font-size: 18px;
}

/* Header */
.main-area {
  flex-direction: column;
}
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: var(--color-bg-card);
  border-bottom: 1px solid var(--color-border);
  height: var(--header-h);
  padding: 0 24px;
  flex-shrink: 0;
}
.page-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--color-fg);
}
.user-bar {
  display: flex;
  align-items: center;
  gap: 10px;
}
.credits {
  font-size: 13px;
  color: var(--color-secondary);
  font-weight: 600;
  font-family: var(--font-mono);
}
.quota {
  font-size: 12px;
  color: var(--color-fg-muted);
}
.username {
  font-size: 13px;
  color: var(--color-fg);
}
.logout-btn {
  font-size: 13px;
}
.lock {
  margin-left: auto;
  font-size: 14px;
  opacity: 0.5;
}

/* Main */
.main {
  background: var(--color-bg);
  padding: 20px 24px;
  min-height: 0;
}
</style>
