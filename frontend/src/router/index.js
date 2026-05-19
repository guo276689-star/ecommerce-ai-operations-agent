import { createRouter, createWebHistory } from 'vue-router'
import Login from '../views/Login.vue'
import MainLayout from '../layouts/MainLayout.vue'
import HomeDashboard from '../views/HomeDashboard.vue'
import UploadPage from '../views/UploadPage.vue'
import ReportsPage from '../views/ReportsPage.vue'
import AccountPage from '../views/AccountPage.vue'
import AccountSettings from '../views/AccountSettings.vue'
import Analysis from '../views/Analysis.vue'
import BillingPage from '../views/BillingPage.vue'
import BillingPayPage from '../views/BillingPayPage.vue'
import ShopsPage from '../views/ShopsPage.vue'
import CompetitorAnalysisPage from '../views/CompetitorAnalysisPage.vue'
import AdminLayout from '../layouts/AdminLayout.vue'
import AdminLogin from '../views/admin/AdminLogin.vue'
import DashboardOverview from '../views/admin/DashboardOverview.vue'
import UserManage from '../views/admin/UserManage.vue'
import RedemptionCodes from '../views/admin/RedemptionCodes.vue'
import TokenMonitor from '../views/admin/TokenMonitor.vue'
import PaymentOrders from '../views/admin/PaymentOrders.vue'
import AuditLogs from '../views/admin/AuditLogs.vue'
import ProductManage from '../views/admin/ProductManage.vue'
import CreditLedger from '../views/admin/CreditLedger.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/login' },
    { path: '/login', component: Login },
    {
      path: '/dashboard',
      component: MainLayout,
      meta: { requiresAuth: true },
      children: [
        { path: '', component: HomeDashboard },
        { path: 'shops', component: ShopsPage },
        { path: 'compare', component: CompetitorAnalysisPage },
        { path: 'upload', component: UploadPage },
        { path: 'reports', component: ReportsPage },
        { path: 'account', component: AccountPage },
        { path: 'settings', component: AccountSettings },
        { path: 'billing', component: BillingPage },
        {
          path: 'billing/pay/:orderNo',
          name: 'billing-pay',
          component: BillingPayPage
        }
      ]
    },
    {
      path: '/analysis/:fileId',
      component: Analysis,
      meta: { requiresAuth: true }
    },
    { path: '/admin/login', component: AdminLogin },
    {
      path: '/admin',
      component: AdminLayout,
      meta: { requiresAdmin: true },
      redirect: '/admin/dashboard',
      children: [
        { path: 'dashboard', component: DashboardOverview },
        { path: 'users', component: UserManage },
        { path: 'ledger', component: CreditLedger },
        { path: 'products', component: ProductManage },
        { path: 'redemption', component: RedemptionCodes },
        { path: 'usage', component: TokenMonitor },
        { path: 'orders', component: PaymentOrders },
        { path: 'audit', component: AuditLogs }
      ]
    }
  ]
})

router.beforeEach((to) => {
  if (to.meta.requiresAuth && !localStorage.getItem('token')) {
    return '/login'
  }
  if (to.meta.requiresAdmin) {
    if (!localStorage.getItem('token')) {
      return '/admin/login'
    }
    if (localStorage.getItem('role') !== 'ADMIN') {
      return '/admin/login'
    }
  }
  return true
})

export default router
