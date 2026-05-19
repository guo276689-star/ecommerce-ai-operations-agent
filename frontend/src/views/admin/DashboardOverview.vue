<template>
  <div v-loading="loading">
    <el-row :gutter="16" class="stat-row">
      <el-col :span="6" v-for="item in statCards" :key="item.label">
        <div class="stat-card">
          <div class="stat-value font-mono">{{ item.value }}</div>
          <div class="stat-label">{{ item.label }}</div>
        </div>
      </el-col>
    </el-row>

    <el-card class="chart-card" shadow="hover">
      <template #header>
        <div class="chart-header">
          <span>{{ chartTitle }}</span>
          <el-radio-group v-model="metric" size="small" @change="loadTrends">
            <el-radio-button value="registrations">注册量</el-radio-button>
            <el-radio-button value="revenue">收入</el-radio-button>
            <el-radio-button value="tokens">Token</el-radio-button>
          </el-radio-group>
        </div>
      </template>
      <div ref="chartRef" class="chart" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, computed } from 'vue'
import * as echarts from 'echarts'
import { getOverview, getTrends } from '../../api/admin'

const loading = ref(false)
const overview = ref({})
const metric = ref('registrations')
const chartRef = ref()
let chart

const chartTitle = computed(() => {
  const titles = {
    registrations: '近 7 日注册趋势',
    revenue: '近 7 日收入趋势（元）',
    tokens: '近 7 日 Token 用量'
  }
  return titles[metric.value] || titles.registrations
})

const statCards = computed(() => [
  { label: '总用户', value: overview.value.totalUsers ?? 0 },
  { label: '今日新增', value: overview.value.newUsersToday ?? 0 },
  { label: 'Pro 在期', value: overview.value.proUsers ?? 0 },
  { label: '今日收入(元)', value: ((overview.value.revenueTodayFen ?? 0) / 100).toFixed(2) },
  {
    label: '总 Token',
    value: (overview.value.totalPromptTokens ?? 0) + (overview.value.totalCompletionTokens ?? 0)
  },
  { label: '估算成本(元)', value: ((overview.value.estimatedCostFen ?? 0) / 100).toFixed(2) },
  { label: '今日付费单', value: overview.value.paidOrdersToday ?? 0 },
  { label: '平台积分余额', value: overview.value.totalCreditsBalance ?? 0 }
])

async function load() {
  loading.value = true
  try {
    overview.value = await getOverview('7d')
    await loadTrends()
  } finally {
    loading.value = false
  }
}

async function loadTrends() {
  const trend = await getTrends(metric.value, 7)
  renderChart(trend)
}

function chartValue(v) {
  const n = Number(v) || 0
  return metric.value === 'revenue' ? n / 100 : n
}

function renderChart(trend) {
  if (!chartRef.value) return
  if (!chart) chart = echarts.init(chartRef.value)
  const isRevenue = metric.value === 'revenue'
  chart.setOption({
    tooltip: {
      trigger: 'axis',
      formatter: (params) => {
        const p = params[0]
        if (!p) return ''
        const raw = trend[p.dataIndex]?.value ?? p.value
        const display = isRevenue
          ? `¥${(Number(raw) / 100).toFixed(2)}`
          : String(raw)
        return `${p.name}<br/>${p.seriesName}: ${display}`
      }
    },
    grid: { left: 50, right: 20, top: 20, bottom: 30 },
    xAxis: {
      type: 'category',
      data: trend.map((t) => t.date),
      axisLine: { lineStyle: { color: '#DBEAFE' } },
      axisLabel: { color: '#64748B', fontSize: 12 }
    },
    yAxis: {
      type: 'value',
      minInterval: isRevenue ? undefined : 1,
      axisLine: { show: false },
      axisTick: { show: false },
      splitLine: { lineStyle: { color: '#F1F5F9' } },
      axisLabel: isRevenue
        ? { color: '#64748B', formatter: (v) => `¥${v}` }
        : { color: '#64748B' }
    },
    series: [{
      name: chartTitle.value,
      type: 'line',
      smooth: true,
      data: trend.map((t) => chartValue(t.value)),
      lineStyle: { color: '#3B82F6', width: 2 },
      areaStyle: {
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: 'rgba(59, 130, 246, 0.2)' },
          { offset: 1, color: 'rgba(59, 130, 246, 0.02)' }
        ])
      },
      itemStyle: { color: '#1E40AF' },
      symbol: 'circle',
      symbolSize: 6
    }]
  })
}

onMounted(() => {
  load()
  window.addEventListener('resize', () => chart?.resize())
})

onUnmounted(() => chart?.dispose())
</script>

<style scoped>
.stat-row {
  margin-bottom: 16px;
}

/* Stat Cards */
.stat-card {
  background: var(--color-bg-card);
  border-radius: var(--radius-lg);
  padding: 20px;
  border: 1px solid var(--color-border);
  box-shadow: var(--shadow-sm);
  transition: box-shadow var(--transition), transform var(--transition);
  cursor: default;
  min-height: 100px;
}
.stat-card:hover {
  box-shadow: var(--shadow-md);
  transform: translateY(-1px);
}
.stat-value {
  font-size: 24px;
  font-weight: 700;
  color: var(--color-fg);
  font-family: var(--font-mono);
  font-variant-numeric: tabular-nums;
  margin-bottom: 4px;
}
.stat-label {
  font-size: 13px;
  color: var(--color-fg-muted);
}

/* Chart header */
.chart-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
  font-size: 15px;
}

/* Chart */
.chart-card {
  margin-top: 16px;
}
.chart {
  height: 320px;
}
</style>
