<template>
  <div class="pay-page">
    <el-card shadow="hover" class="pay-card">
      <template #header>
        <div class="header-row">
          <span>扫码支付</span>
          <el-button link @click="$router.push('/dashboard/billing')">返回账单</el-button>
        </div>
      </template>

      <p class="title">{{ order.title || '订单支付' }}</p>
      <p class="amount">¥{{ amountYuan }}</p>
      <p class="order-no">订单号：{{ orderNo }}</p>

      <div class="qr-wrap">
        <canvas ref="qrCanvas"></canvas>
      </div>
      <p class="hint">请使用微信扫一扫完成支付</p>

      <el-alert
        v-if="order.mockPayEnabled"
        type="info"
        :closable="false"
        show-icon
        class="mock-alert"
        title="开发模式：微信支付未启用，可使用下方按钮模拟支付成功"
      />

      <div class="actions">
        <el-button
          v-if="order.mockPayEnabled"
          type="success"
          :loading="paying"
          @click="doMockPay"
        >
          模拟支付成功（开发）
        </el-button>
        <el-button :loading="polling" @click="checkOnce">刷新支付状态</el-button>
      </div>

      <p v-if="status === 'PAID'" class="paid">支付成功，正在跳转…</p>
      <p v-else-if="expired" class="expired">订单已超时，请返回重新下单</p>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, inject, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import QRCode from 'qrcode'
import { getOrder, mockPay } from '../api/billing'

const route = useRoute()
const router = useRouter()
const refreshPlan = inject('refreshPlan', () => Promise.resolve())
const orderNo = computed(() => route.params.orderNo)
const order = ref({})
const status = ref('PENDING')
const polling = ref(false)
const paying = ref(false)
const expired = ref(false)
const qrCanvas = ref(null)
let timer = null
const startAt = Date.now()
const TIMEOUT_MS = 5 * 60 * 1000

const amountYuan = computed(() => {
  const fen = order.value.amountFen || 0
  return (fen / 100).toFixed(2)
})

async function renderQr() {
  if (!qrCanvas.value || !order.value.codeUrl) return
  await QRCode.toCanvas(qrCanvas.value, order.value.codeUrl, { width: 220, margin: 2 })
}

async function handlePaymentSuccess(message) {
  status.value = 'PAID'
  clearInterval(timer)
  sessionStorage.removeItem(`pay_order_${orderNo.value}`)
  sessionStorage.setItem('billing_need_refresh', '1')
  ElMessage.success(message)
  try {
    await refreshPlan()
  } catch {
    /* ignore */
  }
  setTimeout(() => {
    router.replace({ path: '/dashboard/billing', query: { paid: Date.now() } })
  }, 600)
}

async function checkOnce() {
  polling.value = true
  try {
    const data = await getOrder(orderNo.value)
    status.value = data.status
    if (data.status === 'PAID') {
      await handlePaymentSuccess('支付成功')
    }
  } finally {
    polling.value = false
  }
}

async function doMockPay() {
  paying.value = true
  try {
    const data = await mockPay(orderNo.value)
    status.value = data.status
    if (data.status === 'PAID') {
      await handlePaymentSuccess('模拟支付成功')
    }
  } finally {
    paying.value = false
  }
}

onMounted(async () => {
  const cached = sessionStorage.getItem(`pay_order_${orderNo.value}`)
  if (cached) {
    order.value = JSON.parse(cached)
  } else {
    order.value = await getOrder(orderNo.value)
  }
  status.value = order.value.status || 'PENDING'
  await renderQr()

  timer = setInterval(() => {
    if (Date.now() - startAt > TIMEOUT_MS) {
      expired.value = true
      clearInterval(timer)
      return
    }
    if (status.value !== 'PAID') {
      checkOnce()
    }
  }, 2000)
})

onUnmounted(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
.pay-page {
  max-width: 480px;
  margin: 0 auto;
}
.header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.title {
  font-size: 18px;
  font-weight: 600;
  text-align: center;
}
.amount {
  font-size: 32px;
  color: #e6a23c;
  text-align: center;
  font-weight: 700;
  margin: 8px 0;
}
.order-no {
  text-align: center;
  color: #909399;
  font-size: 13px;
}
.qr-wrap {
  display: flex;
  justify-content: center;
  margin: 20px 0;
}
.hint {
  text-align: center;
  color: #606266;
  font-size: 14px;
}
.mock-alert {
  margin: 16px 0;
}
.actions {
  display: flex;
  justify-content: center;
  gap: 12px;
  margin-top: 16px;
}
.paid {
  text-align: center;
  color: #67c23a;
  margin-top: 12px;
}
.expired {
  text-align: center;
  color: #f56c6c;
  margin-top: 12px;
}
</style>
