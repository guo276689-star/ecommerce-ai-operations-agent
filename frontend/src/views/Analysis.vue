<template>
  <div class="page">
    <header class="header">
      <el-button @click="$router.push('/dashboard')">← 返回首页</el-button>
      <h2>数据分析</h2>
      <span class="file-id">fileId: {{ fileId }}</span>
    </header>

    <el-card v-loading="loading" class="summary-card">
      <h3>AI 分析摘要</h3>
      <p class="summary">{{ result?.summary || '正在分析...' }}</p>
      <div v-if="suggestions.length" class="suggestions">
        <h4>运营建议</h4>
        <ul>
          <li v-for="(s, i) in suggestions" :key="i">{{ s }}</li>
        </ul>
      </div>
    </el-card>

    <el-card class="agent-card" :class="{ 'pro-locked': !isPro }">
      <h3>
        多 Agent 智能问答
        <el-icon v-if="!isPro" class="pro-lock"><Lock /></el-icon>
      </h3>
      <p class="hint">例如：最近销量为什么下降？</p>
      <div class="agent-input">
        <el-input
          v-model="agentQuestion"
          placeholder="输入自然语言问题，由 Master Agent 调度分析"
          clearable
          @keyup.enter="runAgentQuery"
        />
        <el-button type="primary" :loading="agentLoading" @click="runAgentQuery">
          开始分析
        </el-button>
      </div>
      <div v-if="agentError" style="margin-top: 12px">
        <el-alert type="error" :title="agentError" show-icon closable @close="agentError = ''" />
      </div>

      <div v-if="userProfile" class="user-profile">
        <h4>用户画像分布</h4>
        <el-row :gutter="12">
          <el-col :span="6">
            <div class="stat-box">
              <div class="stat-label">总用户</div>
              <div class="stat-value">{{ userProfile.total_users ?? 0 }}</div>
            </div>
          </el-col>
          <el-col :span="6">
            <div class="stat-box">
              <div class="stat-label">新用户</div>
              <div class="stat-value">{{ userProfile.new_users ?? 0 }}</div>
            </div>
          </el-col>
          <el-col :span="6">
            <div class="stat-box">
              <div class="stat-label">回购用户</div>
              <div class="stat-value">{{ userProfile.returning_users ?? 0 }}</div>
            </div>
          </el-col>
          <el-col :span="6">
            <div class="stat-box warn">
              <div class="stat-label">流失用户</div>
              <div class="stat-value">{{ userProfile.churn_users ?? 0 }}</div>
            </div>
          </el-col>
        </el-row>
        <p v-if="userProfile.retention_rate != null" class="sub-stat">
          复购率 {{ (userProfile.retention_rate * 100).toFixed(1) }}% ·
          流失率 {{ ((userProfile.churn_rate || 0) * 100).toFixed(1) }}%
        </p>
      </div>

      <div v-if="insightAlerts.length" class="insights">
        <h4>异常与预警（Insight Agent）</h4>
        <el-alert
          v-for="(a, i) in insightAlerts"
          :key="i"
          :type="a.level === 'high' ? 'error' : 'warning'"
          :title="a.message"
          show-icon
          style="margin-bottom: 8px"
        />
        <ul v-if="priorityIssues.length" class="priority-list">
          <li v-for="(p, i) in priorityIssues" :key="i">{{ p }}</li>
        </ul>
      </div>

      <div v-if="agentReport" class="agent-report" v-html="renderMarkdown(agentReport)" />
    </el-card>

    <el-card class="sql-card" :class="{ 'pro-locked': !isPro }">
      <h3>
        SQL Agent 自然语言查询
        <el-icon v-if="!isPro" class="pro-lock"><Lock /></el-icon>
      </h3>
      <p class="hint">
        基于当前上传文件同步到数据库后查询。例如：销量最高的 5 个商品、数据范围内最近一周销量 Top5
      </p>
      <p v-if="sqlDataRange" class="hint sql-range">已入库 {{ sqlDataRange }}</p>
      <div class="agent-input">
        <el-input
          v-model="sqlQuestion"
          placeholder="用自然语言描述查询需求"
          clearable
          @keyup.enter="runSqlQuery"
        />
        <el-button :loading="sqlLoading" @click="runSqlQuery">执行查询</el-button>
      </div>
      <div v-if="sqlResult" class="sql-result">
        <p><strong>SQL：</strong><code>{{ sqlResult.sql }}</code></p>
        <p v-if="sqlResult.explanation">{{ sqlResult.explanation }}</p>
        <el-table :data="sqlTableRows" border size="small" style="margin-top: 12px">
          <el-table-column
            v-for="col in sqlResult.columns || []"
            :key="col"
            :prop="col"
            :label="col"
            min-width="120"
          />
        </el-table>
      </div>
    </el-card>

    <el-row :gutter="16" class="charts">
      <el-col :span="24">
        <el-card>
          <h3>销量趋势（近30天）</h3>
          <div ref="lineRef" class="chart"></div>
        </el-card>
      </el-col>
      <el-col :span="24" style="margin-top: 16px">
        <el-card>
          <h3>各商品 GMV 对比</h3>
          <div ref="barRef" class="chart"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-card class="report-card">
      <div class="report-header">
        <h3>AI 运营日报</h3>
        <div class="report-actions">
          <el-button
            type="primary"
            :loading="reportLoading"
            @click="generateReport"
          >
            {{ report ? '重新生成报告' : '生成报告' }}
          </el-button>
          <el-button
            v-if="report?.reportId"
            :loading="pdfLoading"
            :disabled="!isPro"
            @click="exportPdf"
          >
            <el-icon v-if="!isPro"><Lock /></el-icon>
            导出 PDF
          </el-button>
        </div>
      </div>

      <div v-if="reportError" style="margin-top: 12px">
        <el-alert type="error" :title="reportError" show-icon closable @close="reportError = ''" />
      </div>

      <div v-if="report" class="report-body" v-html="renderMarkdown(report.content)" />
      <div v-else-if="!reportLoading" class="report-placeholder">
        点击「生成报告」按钮，AI 将根据当前数据生成一份 Markdown 运营日报。
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, nextTick } from 'vue'
import { useRoute } from 'vue-router'
import { Lock } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import * as echarts from 'echarts'
import request from '../api/request'
import { downloadReportPdf } from '../api/report'

const route = useRoute()
const fileId = computed(() => route.params.fileId)
const loading = ref(true)
const result = ref(null)
const lineRef = ref()
const barRef = ref()
let lineChart
let barChart

const reportLoading = ref(false)
const report = ref(null)
const reportError = ref('')
const pdfLoading = ref(false)
const isPro = ref(false)

const agentQuestion = ref('最近销量为什么下降？')
const agentLoading = ref(false)
const agentError = ref('')
const agentReport = ref('')
const userProfile = ref(null)
const insightAlerts = ref([])
const priorityIssues = ref([])

const sqlQuestion = ref('销量最高的 5 个商品')
const sqlLoading = ref(false)
const sqlResult = ref(null)
const sqlDataRange = ref('')

const sqlTableRows = computed(() => {
  if (!sqlResult.value?.columns?.length || !sqlResult.value?.rows?.length) return []
  const cols = sqlResult.value.columns
  return sqlResult.value.rows.map((row) => {
    const obj = {}
    cols.forEach((col, i) => {
      obj[col] = row[i]
    })
    return obj
  })
})

const suggestions = computed(() => {
  const s = result.value?.suggestions
  return Array.isArray(s) ? s : []
})

async function syncOrdersForSql() {
  try {
    await request.post(`/file/${fileId.value}/sync-orders`)
    sqlDataRange.value = '订单数据已同步，可执行自然语言查询'
  } catch {
    sqlDataRange.value = ''
  }
}

async function loadPlan() {
  try {
    const me = await request.get('/user/me')
    isPro.value = me.pro === true
  } catch {
    isPro.value = false
  }
}

function handleProError(e) {
  const msg = e?.response?.data?.message || e?.message || ''
  if (e?.response?.status === 403) {
    ElMessageBox.confirm(msg || '该功能仅限 Pro 版', '升级 Pro', {
      confirmButtonText: '升级 Pro',
      cancelButtonText: '取消',
      type: 'warning'
    })
      .then(async () => {
        await request.post('/user/upgrade')
        isPro.value = true
        ElMessage.success('已升级为 Pro 版')
      })
      .catch(() => {})
    return true
  }
  return false
}

async function loadData() {
  loading.value = true
  try {
    await loadPlan()
    await syncOrdersForSql()
    result.value = await request.get('/analysis/result', { params: { fileId: fileId.value } })
    await nextTick()
    renderCharts()
    await loadExistingReport()
  } catch (e) {
    handleProError(e)
  } finally {
    loading.value = false
  }
}

async function loadExistingReport() {
  try {
    const data = await request.get('/report/by-file', {
      params: { fileId: fileId.value },
      silent: true
    })
    report.value = data || null
  } catch {
    report.value = null
  }
}

function renderCharts() {
  const chartData = result.value?.chartData || {}
  const trend = chartData.salesTrend || []
  const gmv = chartData.gmvByProduct || []

  if (lineRef.value) {
    lineChart?.dispose()
    lineChart = echarts.init(lineRef.value)
    lineChart.setOption({
      tooltip: { trigger: 'axis' },
      legend: { data: ['销量'] },
      xAxis: { type: 'category', data: trend.map((d) => d.date) },
      yAxis: { type: 'value' },
      series: [{ name: '销量', type: 'line', smooth: true, data: trend.map((d) => d.sales) }]
    })
  }

  if (barRef.value) {
    barChart?.dispose()
    barChart = echarts.init(barRef.value)
    barChart.setOption({
      tooltip: { trigger: 'axis' },
      legend: { data: ['GMV'] },
      xAxis: { type: 'category', data: gmv.map((d) => d.product), axisLabel: { rotate: 30 } },
      yAxis: { type: 'value' },
      series: [{ name: 'GMV', type: 'bar', data: gmv.map((d) => d.gmv) }]
    })
  }
}

async function runAgentQuery() {
  if (!isPro.value) {
    handleProError({ response: { status: 403, data: { message: '多 Agent 问答仅限 Pro 版' } } })
    return
  }
  if (!agentQuestion.value?.trim()) return
  agentLoading.value = true
  agentError.value = ''
  try {
    const data = await request.post('/agent/query', {
      fileId: Number(fileId.value),
      question: agentQuestion.value.trim()
    })
    userProfile.value = data.userProfile || null
    const insights = data.agentResults?.insights || {}
    insightAlerts.value = Array.isArray(insights.alerts) ? insights.alerts : []
    priorityIssues.value = Array.isArray(insights.priority_issues) ? insights.priority_issues : []
    agentReport.value = data.finalReport || ''
    document.querySelector('.agent-card')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  } catch (e) {
    if (!handleProError(e)) {
      agentError.value = e?.response?.data?.message || e?.message || 'Agent 分析失败'
    }
  } finally {
    agentLoading.value = false
  }
}

async function runSqlQuery() {
  if (!isPro.value) {
    handleProError({ response: { status: 403, data: { message: 'SQL 查询仅限 Pro 版' } } })
    return
  }
  if (!sqlQuestion.value?.trim()) return
  sqlLoading.value = true
  sqlResult.value = null
  try {
    const data = await request.post('/agent/sql', {
      fileId: Number(fileId.value),
      question: sqlQuestion.value.trim()
    })
    sqlResult.value = data
    const ctx = data?.dataContext
    if (ctx?.date_from && ctx?.date_to) {
      sqlDataRange.value = `数据范围：${ctx.date_from} ~ ${ctx.date_to}（共 ${ctx.row_count} 条）`
    }
  } catch (e) {
    if (!handleProError(e)) {
      agentError.value = e?.response?.data?.message || e?.message || 'SQL 查询失败'
    }
  } finally {
    sqlLoading.value = false
  }
}

async function exportPdf() {
  if (!isPro.value) {
    handleProError({ response: { status: 403, data: { message: 'PDF 导出仅限 Pro 版' } } })
    return
  }
  if (!report.value?.reportId) return
  pdfLoading.value = true
  try {
    await downloadReportPdf(report.value.reportId)
    ElMessage.success('PDF 已下载')
  } catch (e) {
    if (!handleProError(e)) {
      ElMessage.error(e?.message || 'PDF 导出失败')
    }
  } finally {
    pdfLoading.value = false
  }
}

async function generateReport() {
  reportLoading.value = true
  reportError.value = ''
  try {
    const data = await request.post('/report/generate', { fileId: Number(fileId.value) })
    report.value = data
    await nextTick()
    document.querySelector('.report-card')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  } catch (e) {
    if (!handleProError(e)) {
      reportError.value = e?.response?.data?.message || e?.message || '报告生成失败，请重试'
    }
  } finally {
    reportLoading.value = false
  }
}

function renderMarkdown(md) {
  const text = md == null ? '' : typeof md === 'string' ? md : String(md)
  if (!text) return ''

  const lines = text.split('\n')
  const html = []
  let inList = false
  let tableRows = []

  const flushList = () => {
    if (inList) {
      html.push('</ul>')
      inList = false
    }
  }

  const flushTable = () => {
    if (tableRows.length === 0) return
    html.push('<table>')
    tableRows.forEach((row) => {
      html.push('<tr>' + row.map((c) => `<td>${c}</td>`).join('') + '</tr>')
    })
    html.push('</table>')
    tableRows = []
  }

  for (const line of lines) {
    const trimmed = line.trim()
    if (/^\|.+\|$/.test(trimmed)) {
      flushList()
      const cells = trimmed.split('|').map((c) => c.trim()).filter(Boolean)
      if (cells.every((c) => /^[-:]+$/.test(c))) continue
      tableRows.push(cells.map((c) => escapeHtml(c)))
      continue
    }
    flushTable()

    if (trimmed.startsWith('### ')) {
      flushList()
      html.push(`<h4>${escapeHtml(trimmed.slice(4))}</h4>`)
    } else if (trimmed.startsWith('## ')) {
      flushList()
      html.push(`<h3>${escapeHtml(trimmed.slice(3))}</h3>`)
    } else if (trimmed.startsWith('# ')) {
      flushList()
      html.push(`<h2>${escapeHtml(trimmed.slice(2))}</h2>`)
    } else if (trimmed.startsWith('- ')) {
      if (!inList) {
        html.push('<ul>')
        inList = true
      }
      html.push(`<li>${formatInline(trimmed.slice(2))}</li>`)
    } else if (trimmed === '') {
      flushList()
      html.push('<br/>')
    } else {
      flushList()
      html.push(`<p>${formatInline(trimmed)}</p>`)
    }
  }
  flushList()
  flushTable()
  return html.join('')
}

function escapeHtml(s) {
  return String(s)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
}

function formatInline(s) {
  return escapeHtml(s).replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
}

function onResize() {
  lineChart?.resize()
  barChart?.resize()
}

onMounted(() => {
  loadData()
  window.addEventListener('resize', onResize)
})

onUnmounted(() => {
  window.removeEventListener('resize', onResize)
  lineChart?.dispose()
  barChart?.dispose()
})
</script>

<style scoped>
.agent-card,
.sql-card {
  margin-bottom: 20px;
}
.agent-card h3,
.sql-card h3 {
  margin: 0 0 8px;
  font-size: 16px;
}
.hint {
  color: #909399;
  font-size: 13px;
  margin: 0 0 12px;
}
.agent-input {
  display: flex;
  gap: 12px;
  align-items: center;
}
.agent-input .el-input {
  flex: 1;
}
.user-profile {
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid #ebeef5;
}
.user-profile h4,
.insights h4 {
  margin: 0 0 12px;
  font-size: 14px;
}
.stat-box {
  background: #f5f7fa;
  border-radius: 8px;
  padding: 12px;
  text-align: center;
}
.stat-box.warn {
  background: #fef0f0;
}
.stat-label {
  font-size: 12px;
  color: #909399;
}
.stat-value {
  font-size: 22px;
  font-weight: 600;
  color: #303133;
  margin-top: 4px;
}
.sub-stat {
  margin: 12px 0 0;
  font-size: 13px;
  color: #606266;
}
.insights {
  margin-top: 20px;
}
.priority-list {
  margin: 8px 0 0;
  padding-left: 20px;
  color: #606266;
}
.agent-report {
  margin-top: 16px;
  padding: 16px;
  background: #f0f9ff;
  border-radius: 8px;
  line-height: 1.7;
}
.sql-result {
  margin-top: 16px;
}
.sql-range {
  color: #67c23a;
}
.sql-result code {
  display: block;
  margin-top: 4px;
  padding: 8px;
  background: #f5f7fa;
  border-radius: 4px;
  font-size: 12px;
  word-break: break-all;
}

.page {
  max-width: 960px;
  margin: 0 auto;
  padding: 24px;
}
.header {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 20px;
}
.file-id {
  margin-left: auto;
  color: #909399;
  font-size: 13px;
}
.summary-card h3,
.charts h3 {
  margin: 0 0 12px;
  font-size: 16px;
}
.summary {
  line-height: 1.7;
  color: #303133;
}
.suggestions {
  margin-top: 16px;
  padding-top: 16px;
  border-top: 1px solid #ebeef5;
}
.suggestions h4 {
  margin: 0 0 8px;
  font-size: 14px;
}
.suggestions ul {
  margin: 0;
  padding-left: 20px;
  color: #606266;
}
.chart {
  width: 100%;
  height: 320px;
}

.report-card {
  margin-top: 24px;
}
.report-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.report-header h3 {
  margin: 0;
  font-size: 16px;
}
.report-actions {
  display: flex;
  gap: 8px;
}
.pro-lock {
  margin-left: 6px;
  color: #e6a23c;
  vertical-align: middle;
}
.pro-locked .agent-input {
  opacity: 0.85;
}
.report-body {
  margin-top: 16px;
  padding: 20px 24px;
  background: #fafafa;
  border-radius: 8px;
  line-height: 1.8;
  color: #303133;
}
.report-body :deep(h2) {
  font-size: 18px;
  margin: 16px 0 12px;
  padding-bottom: 8px;
  border-bottom: 1px solid #e4e7ed;
}
.report-body :deep(h3) {
  font-size: 16px;
  margin: 14px 0 10px;
}
.report-body :deep(h4) {
  font-size: 14px;
  margin: 10px 0 8px;
}
.report-body :deep(ul) {
  padding-left: 20px;
  margin: 8px 0;
}
.report-body :deep(li) {
  margin: 4px 0;
}
.report-body :deep(table) {
  width: 100%;
  border-collapse: collapse;
  margin: 12px 0;
}
.report-body :deep(td) {
  border: 1px solid #dcdfe6;
  padding: 8px 12px;
}
.report-body :deep(strong) {
  color: #303133;
}
.report-placeholder {
  margin-top: 16px;
  padding: 40px 24px;
  text-align: center;
  color: #909399;
  background: #fafafa;
  border-radius: 8px;
}
</style>
