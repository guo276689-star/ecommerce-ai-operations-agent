<template>
  <div v-loading="loading">
    <div class="toolbar">
      <span class="toolbar-label">自营店铺</span>
      <el-select v-model="ownShopId" placeholder="选择店铺" style="width: 220px" @change="reload">
        <el-option v-for="s in ownShops" :key="s.id" :label="s.name" :value="s.id" />
      </el-select>
      <el-radio-group v-model="metric" size="small" @change="loadTrends">
        <el-radio-button value="gmv">GMV</el-radio-button>
        <el-radio-button value="sales">销量</el-radio-button>
      </el-radio-group>
    </div>

    <el-row :gutter="16" class="stats-row">
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-icon">📈</div>
          <div class="stat-value">¥{{ formatMoney(overview.gmv7d) }}</div>
          <div class="stat-label">{{ overview.statsScope === 'all_uploaded_orders' ? '已上传订单 GMV' : '近7天 GMV' }}</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-icon">📦</div>
          <div class="stat-value">{{ overview.sales7d ?? 0 }}</div>
          <div class="stat-label">近7天销量</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-icon">🪙</div>
          <div class="stat-value">{{ overview.creditBalance ?? 0 }}</div>
          <div class="stat-label">积分余额</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-icon">🔔</div>
          <div class="stat-value">{{ overview.unreadSignals ?? 0 }}</div>
          <div class="stat-label">未读信号</div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16" style="margin-top: 16px">
      <el-col :span="14">
        <el-card shadow="hover">
          <template #header><span class="card-header-title">近 7 天经营趋势</span></template>
          <div ref="chartRef" class="chart" />
        </el-card>
      </el-col>
      <el-col :span="10">
        <el-card shadow="hover">
          <template #header><span class="card-header-title">站内消息</span></template>
          <div v-for="n in notifications" :key="n.id" class="msg-item">
            <div class="msg-title">{{ n.title }}</div>
            <div class="msg-body">{{ n.body }}</div>
          </div>
          <el-empty v-if="!notifications.length" description="暂无消息" :image-size="64" />
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="hover" style="margin-top: 16px">
      <template #header><span class="card-header-title">最近信号</span></template>
      <el-table :data="signals" size="small" stripe>
        <el-table-column prop="level" label="等级" width="80">
          <template #default="{ row }">
            <el-tag
              :type="row.level === 'high' ? 'danger' : row.level === 'warning' ? 'warning' : 'info'"
              size="small"
            >
              {{ row.level }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="title" label="标题" min-width="160" />
        <el-table-column prop="content" label="内容" min-width="200" show-overflow-tooltip />
        <el-table-column prop="createdAt" label="时间" width="170">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!signals.length" description="上传订单或运行竞品对比后显示信号" />
    </el-card>

    <el-row :gutter="16" style="margin-top: 16px">
      <el-col :span="24">
        <el-card shadow="hover">
          <template #header><span class="card-header-title">最近一次 AI 分析摘要</span></template>
          <p v-if="overview.lastSummary" class="summary">{{ overview.lastSummary }}</p>
          <el-empty v-else description="暂无分析，请上传经营订单" />
          <el-button
            v-if="overview.latestFileId"
            type="primary"
            link
            @click="$router.push(`/analysis/${overview.latestFileId}`)"
          >
            查看完整分析 →
          </el-button>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import * as echarts from 'echarts'
import { listShops } from '../api/shops'
import {
  getWorkbenchOverview,
  getWorkbenchTrends,
  getWorkbenchSignals,
  getWorkbenchNotifications
} from '../api/workbench'

const loading = ref(true)
const overview = ref({})
const ownShops = ref([])
const ownShopId = ref(null)
const metric = ref('gmv')
const signals = ref([])
const notifications = ref([])
const chartRef = ref()
let chart

function formatMoney(v) {
  const n = Number(v) || 0
  return n.toLocaleString('zh-CN', { minimumFractionDigits: 0, maximumFractionDigits: 2 })
}

function formatTime(t) {
  if (!t) return ''
  return new Date(t).toLocaleString('zh-CN')
}

function renderChart(trend) {
  if (!chartRef.value) return
  if (!chart) chart = echarts.init(chartRef.value)
  chart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 50, right: 20, top: 20, bottom: 30 },
    xAxis: { type: 'category', data: (trend || []).map((p) => p.date) },
    yAxis: { type: 'value' },
    series: [
      {
        name: metric.value === 'sales' ? '销量' : 'GMV',
        type: 'line',
        smooth: true,
        data: (trend || []).map((p) => Number(p.value) || 0),
        areaStyle: { opacity: 0.08 }
      }
    ]
  })
}

async function loadTrends() {
  const trend = await getWorkbenchTrends(7, metric.value, ownShopId.value)
  renderChart(trend || [])
}

async function reload() {
  loading.value = true
  try {
    overview.value = await getWorkbenchOverview(7, ownShopId.value)
    const sig = await getWorkbenchSignals(1, 15)
    signals.value = sig.records || []
    const msg = await getWorkbenchNotifications(1, 8)
    notifications.value = msg.records || []
    await loadTrends()
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  ownShops.value = (await listShops('OWN')) || []
  if (ownShops.value.length) ownShopId.value = ownShops.value[0].id
  await reload()
  window.addEventListener('resize', () => chart?.resize())
})

onUnmounted(() => chart?.dispose())
</script>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}
.toolbar-label {
  font-size: 14px;
  color: var(--color-fg-muted);
}
.stat-card {
  background: var(--color-bg-card);
  border-radius: var(--radius-lg);
  padding: 20px;
  border: 1px solid var(--color-border);
  min-height: 120px;
}
.stat-icon {
  font-size: 22px;
  margin-bottom: 8px;
}
.stat-value {
  font-size: 28px;
  font-weight: 700;
  font-family: var(--font-mono);
}
.stat-label {
  font-size: 13px;
  color: var(--color-fg-muted);
}
.card-header-title {
  font-weight: 600;
}
.chart {
  height: 280px;
}
.summary {
  line-height: 1.8;
  color: var(--color-fg-muted);
}
.msg-item {
  padding: 8px 0;
  border-bottom: 1px solid var(--color-border);
}
.msg-title {
  font-weight: 600;
}
.msg-body {
  font-size: 13px;
  color: var(--color-fg-muted);
}
</style>
