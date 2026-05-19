<template>
  <div class="billing-page">
    <el-row :gutter="20">
      <el-col :span="8">
        <el-card shadow="hover" class="wallet-card">
          <template #header>我的钱包</template>
          <div class="balance">{{ wallet.balance ?? 0 }}</div>
          <div class="balance-label">当前积分</div>
          <el-divider />
          <p v-if="wallet.pro">
            <el-tag type="warning">Pro 会员</el-tag>
            <span class="expire">到期：{{ wallet.expireAt || '—' }}</span>
          </p>
          <p v-else>
            <el-tag type="info">免费版</el-tag>
          </p>
          <p class="free-quota">
            今日免费次数：{{ wallet.freeRemaining ?? 0 }} / {{ wallet.freeTotal ?? 1 }}
          </p>
          <el-divider />
          <p class="redeem-label">卡密兑换</p>
          <el-input v-model="redeemCode" placeholder="XXXX-XXXX-XXXX-XXXX" />
          <el-button type="success" class="redeem-btn" :loading="redeeming" @click="handleRedeem">
            兑换积分
          </el-button>
        </el-card>
      </el-col>

      <el-col :span="16">
        <el-card shadow="hover">
          <template #header>充值与套餐</template>
          <el-row :gutter="16">
            <el-col v-for="p in products" :key="p.productId" :span="12" class="product-col">
              <el-card class="product-item" shadow="never">
                <h4>{{ p.title }}</h4>
                <p class="price">¥{{ p.priceYuan }}</p>
                <p v-if="p.credits" class="desc">含 {{ p.credits }} 积分</p>
                <p v-if="p.proDays" class="desc">
                  Pro {{ p.proDays }} 天 · 每日免费 {{ p.dailyFreeBonus }} 次
                </p>
                <el-button
                  type="primary"
                  @click="buy(p.productId)"
                  :loading="buying === p.productId"
                >
                  立即购买
                </el-button>
              </el-card>
            </el-col>
          </el-row>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="hover" class="cost-card">
      <template #header>
        <div class="cost-header">
          <span>积分消费说明</span>
          <el-button type="primary" link @click="$router.push('/dashboard/compare')">
            去竞品对比 →
          </el-button>
        </div>
      </template>
      <p class="cost-intro">
        每日免费次数用完后，以下功能将按次扣除积分；竞品对比为第七阶段新增能力，基于你上传的经营订单与竞品快照表格，由规则检索 + DeepSeek 生成解读（非爬虫）。
      </p>
      <el-table :data="creditCosts" size="small" stripe class="cost-table">
        <el-table-column prop="name" label="功能" min-width="140" />
        <el-table-column prop="cost" label="积分/次" width="100" align="center">
          <template #default="{ row }">
            <span class="cost-value">{{ row.cost }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="note" label="说明" min-width="200" show-overflow-tooltip />
      </el-table>
      <el-alert
        class="compare-tip"
        type="warning"
        :closable="false"
        show-icon
        title="竞品分析积分"
        description="完整对比报告（含双折线 + AI Markdown）：12 积分/次；竞品 Agent 问答：25 积分/次。竞品 CSV 上传与建档案不扣积分。失败将按规则退回积分。"
      />
    </el-card>

    <el-card shadow="hover" class="ledger-card">
      <template #header>积分流水</template>
      <el-table :data="ledger" stripe v-loading="loadingLedger">
        <el-table-column prop="createdAt" label="时间" width="180" />
        <el-table-column label="变动" width="100">
          <template #default="{ row }">
            <span :class="row.delta > 0 ? 'plus' : 'minus'">
              {{ row.delta > 0 ? '+' : '' }}{{ row.delta }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="balanceAfter" label="余额" width="100" />
        <el-table-column prop="bizType" label="类型" width="100" />
        <el-table-column prop="remark" label="说明" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { ref, inject, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getProducts, getWallet, getLedger, createOrder, redeemCode as submitRedeem } from '../api/billing'

const route = useRoute()
const router = useRouter()
const refreshPlan = inject('refreshPlan', () => Promise.resolve())
const wallet = ref({})
const products = ref([])
const ledger = ref([])
const loadingLedger = ref(false)
const buying = ref('')
const redeemCode = ref('')
const redeeming = ref(false)

/** 与 backend application.yml app.billing.credit-costs 保持一致 */
const creditCosts = [
  { name: '数据分析', cost: 10, note: '上传订单后 AI 分析' },
  { name: '运营日报', cost: 15, note: '生成 Markdown 日报' },
  { name: 'Agent 问答', cost: 25, note: '分析页智能问答' },
  { name: 'SQL Agent', cost: 20, note: '自然语言查订单' },
  { name: 'PDF 导出', cost: 5, note: '报告导出 PDF' },
  { name: '竞品 AI 对比', cost: 12, note: '规则匹配 + 双折线 + Markdown 报告，见竞品分析页' },
  { name: '竞品 Agent 问答', cost: 25, note: '竞品分析页基于对比结果的智能问答（与数据分析页 Agent 共用积分档）' }
]

async function handleRedeem() {
  if (!redeemCode.value?.trim()) return
  redeeming.value = true
  try {
    const res = await submitRedeem(redeemCode.value.trim())
    ElMessage.success(`兑换成功，到账 ${res.creditsAdded} 积分`)
    redeemCode.value = ''
    await refreshAll()
  } finally {
    redeeming.value = false
  }
}

async function load() {
  loadingLedger.value = true
  try {
    const [w, p, l] = await Promise.all([getWallet(), getProducts(), getLedger()])
    wallet.value = w
    products.value = p
    ledger.value = l
  } finally {
    loadingLedger.value = false
  }
}

async function refreshAll() {
  try {
    await refreshPlan()
  } catch {
    /* ignore */
  }
  await load()
  sessionStorage.removeItem('billing_need_refresh')
  if (route.query.paid) {
    router.replace({ path: '/dashboard/billing' })
  }
}

async function buy(productId) {
  buying.value = productId
  try {
    const order = await createOrder(productId)
    sessionStorage.setItem(`pay_order_${order.orderNo}`, JSON.stringify(order))
    router.push({ name: 'billing-pay', params: { orderNo: order.orderNo } })
  } finally {
    buying.value = ''
  }
}

onMounted(() => {
  if (sessionStorage.getItem('billing_need_refresh') || route.query.paid) {
    refreshAll()
  } else {
    load()
  }
})
</script>

<style scoped>
.billing-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
}
.wallet-card .balance {
  font-size: 36px;
  font-weight: 700;
  color: #409eff;
}
.balance-label {
  color: #909399;
  font-size: 14px;
}
.expire {
  margin-left: 8px;
  font-size: 13px;
  color: #606266;
}
.free-quota {
  margin-top: 8px;
  font-size: 13px;
  color: #606266;
}
.redeem-label {
  font-size: 13px;
  margin-bottom: 8px;
}
.redeem-btn {
  width: 100%;
  margin-top: 8px;
}
.product-col {
  margin-bottom: 16px;
}
.product-item h4 {
  margin: 0 0 8px;
}
.price {
  font-size: 22px;
  color: #e6a23c;
  font-weight: 600;
}
.desc {
  font-size: 13px;
  color: #909399;
  margin: 4px 0 12px;
}
.cost-card {
  margin-top: 0;
}
.cost-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.cost-intro {
  font-size: 13px;
  color: var(--color-fg-muted, #606266);
  line-height: 1.6;
  margin: 0 0 12px;
}
.cost-table {
  margin-bottom: 12px;
}
.cost-value {
  font-weight: 600;
  font-family: var(--font-mono);
  color: var(--el-color-primary);
}
.compare-tip {
  margin-top: 4px;
}
.ledger-card {
  margin-top: 4px;
}
.plus {
  color: #67c23a;
}
.minus {
  color: #f56c6c;
}
</style>
