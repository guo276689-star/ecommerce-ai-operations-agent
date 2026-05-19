<template>
  <div v-loading="loading" class="competitor-page">
    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="竞品分析模块"
      description="须先为所选自营店铺在「数据分析」完成订单上传与 AI 分析，再生成竞品对比报告。竞品 CSV 可提前整理入库。"
      class="top-alert"
    />

    <el-alert
      v-if="ownShopId && !ownAnalysisReady"
      type="warning"
      :closable="false"
      show-icon
      :title="readiness.message || '请先完成自营数据分析'"
      class="top-alert"
    >
      <template #default>
        <el-button type="primary" link @click="$router.push('/dashboard/upload')">去上传订单</el-button>
        <el-button
          v-if="readiness.pendingFileId"
          type="primary"
          link
          @click="$router.push(`/analysis/${readiness.pendingFileId}`)"
        >
          去完成分析
        </el-button>
      </template>
    </el-alert>

    <el-card shadow="hover" class="block">
      <template #header>1. 选择对比店铺</template>
      <el-form label-width="110px">
        <el-form-item label="自营店铺" required>
          <el-select v-model="ownShopId" style="width: 100%" @change="loadReadiness">
            <el-option v-for="s in ownShops" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="竞品档案" required>
          <el-select v-model="competitorShopId" style="width: 100%">
            <el-option v-for="s in competitorShops" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
          <el-button link type="primary" @click="$router.push('/dashboard/shops')">新建竞品档案</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="hover" class="block">
      <template #header>
        <div class="header-row">
          <span>2. 上传竞品 CSV</span>
          <a class="template-tip" href="/competitor_template.csv" download="competitor_template.csv">下载 CSV 模板</a>
        </div>
      </template>
      <p class="format-hint">
        支持常见列名（商品名/标题、价格/售价、日期、销量等）。系统会自动映射并保存为标准格式，可多次上传以<strong>更新</strong>当前竞品档案数据。
      </p>
      <el-upload
        drag
        :auto-upload="false"
        :limit="1"
        accept=".csv,.xlsx"
        :on-change="onCompFileChange"
        :file-list="compFileList"
      >
        <el-icon class="el-icon--upload"><upload-filled /></el-icon>
        <div class="el-upload__text">上传竞品快照（仅更新当前所选竞品档案）</div>
      </el-upload>
      <el-button
        type="success"
        class="upload-btn"
        :loading="uploading"
        :disabled="!compFile || !competitorShopId"
        @click="uploadCompetitor"
      >
        整理格式并更新竞品数据
      </el-button>
      <el-alert
        v-if="lastUpload"
        type="success"
        :title="`已整理入库 ${lastUpload.imported} 条：${lastUpload.fileName}`"
        :description="uploadWarningsText"
        show-icon
        class="mt"
      />
    </el-card>

    <el-card shadow="hover" class="block">
      <template #header>
        <div class="header-row">
          <span>3. 生成对比报告</span>
          <el-tag type="warning" size="small">12 积分</el-tag>
        </div>
      </template>
      <el-button
        type="primary"
        :disabled="!ownShopId || !competitorShopId || !ownAnalysisReady"
        @click="generateReport"
      >
        生成完整对比报告（双折线 + AI 报告）
      </el-button>
      <p v-if="!ownAnalysisReady" class="prereq-hint">完成自营「数据分析」后方可生成对比报告</p>

      <template v-if="report">
        <h4 class="section-title">GMV 对比趋势（近 7 天）</h4>
        <div ref="chartRef" class="chart" />

        <h4 class="section-title">匹配商品</h4>
        <el-table :data="report.matchedPairs || []" size="small" stripe>
          <el-table-column prop="ownProductName" label="自营商品" />
          <el-table-column prop="competitorProductName" label="竞品商品" />
          <el-table-column prop="competitorPrice" label="竞品价" width="90" />
          <el-table-column prop="ownGmv7d" label="自营7天GMV" width="110" />
        </el-table>

        <h4 class="section-title">AI 对比报告</h4>
        <div class="report-md" v-html="reportHtml" />

        <h4 class="section-title">竞品 Agent 问答</h4>
        <el-input
          v-model="agentQuestion"
          type="textarea"
          :rows="2"
          placeholder="例如：哪些 SKU 竞品价格更低？我该如何调价？"
        />
        <el-button
          type="primary"
          plain
          class="mt"
          :loading="agentLoading"
          :disabled="!ownAnalysisReady"
          @click="askAgent"
        >
          提问（消耗 Agent 积分）
        </el-button>
        <div v-if="agentAnswer" class="agent-answer">{{ agentAnswer }}</div>
      </template>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, inject, nextTick } from 'vue'
import { UploadFilled } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import { listShops } from '../api/shops'
import {
  getCompareReadiness,
  uploadCompetitorCsv,
  runCompareReport,
  compareAgentQuery
} from '../api/compare'

const refreshPlan = inject('refreshPlan', () => {})

const loading = ref(false)
const uploading = ref(false)
const agentLoading = ref(false)
const ownShops = ref([])
const competitorShops = ref([])
const ownShopId = ref(null)
const competitorShopId = ref(null)
const ownAnalysisReady = ref(false)
const readiness = ref({})
const compFileList = ref([])
const compFile = ref(null)
const lastUpload = ref(null)
const report = ref(null)
const agentQuestion = ref('')
const agentAnswer = ref('')
const chartRef = ref()
let chart

const reportHtml = computed(() => renderMarkdown(report.value?.reportMarkdown || ''))

const uploadWarningsText = computed(() => {
  const w = lastUpload.value?.warnings
  if (!w?.length) return '已按系统标准列（商品名、价格、销量、排名、快照日期）保存'
  return w.join('；')
})

function onCompFileChange(file) {
  const name = file.name?.toLowerCase() || ''
  if (!name.endsWith('.csv') && !name.endsWith('.xlsx')) {
    compFileList.value = []
    compFile.value = null
    return
  }
  compFile.value = file.raw
  compFileList.value = [file]
}

function renderMarkdown(md) {
  if (!md) return ''
  return md
    .replace(/^### (.+)$/gm, '<h4>$1</h4>')
    .replace(/^## (.+)$/gm, '<h3>$1</h3>')
  .replace(/^# (.+)$/gm, '<h2>$1</h2>')
    .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
    .replace(/^- (.+)$/gm, '<li>$1</li>')
    .replace(/\n/g, '<br/>')
}

function renderChart() {
  const t = report.value?.dualTrends
  if (!t || !chartRef.value) return
  if (!chart) chart = echarts.init(chartRef.value)
  const dates = t.dates || []
  if (!dates.length) {
    chart.clear()
    chart.setOption({
      title: {
        text: '暂无趋势数据：请上传含「下单时间/金额」的自营订单与竞品快照',
        left: 'center',
        top: 'middle',
        textStyle: { fontSize: 13, color: '#909399', fontWeight: 'normal' }
      }
    })
    return
  }
  chart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: [t.ownLabel || '自营', t.competitorLabel || '竞品'] },
    grid: { left: 50, right: 20, top: 40, bottom: 30 },
    xAxis: { type: 'category', data: t.dates || [] },
    yAxis: { type: 'value' },
    series: [
      { name: t.ownLabel || '自营 GMV', type: 'line', smooth: true, data: t.ownGmv || [] },
      { name: t.competitorLabel || '竞品', type: 'line', smooth: true, data: t.competitorGmv || [] }
    ]
  })
}

async function loadReadiness() {
  if (!ownShopId.value) {
    ownAnalysisReady.value = false
    readiness.value = {}
    return
  }
  try {
    readiness.value = (await getCompareReadiness(ownShopId.value)) || {}
    ownAnalysisReady.value = !!readiness.value.ready
  } catch {
    ownAnalysisReady.value = false
    readiness.value = { message: '无法校验自营分析状态' }
  }
}

async function loadShops() {
  const all = (await listShops()) || []
  ownShops.value = all.filter((s) => s.profileType === 'OWN')
  competitorShops.value = all.filter((s) => s.profileType === 'COMPETITOR')
  if (ownShops.value.length) ownShopId.value = ownShops.value[0].id
  if (competitorShops.value.length) competitorShopId.value = competitorShops.value[0].id
  await loadReadiness()
}

async function uploadCompetitor() {
  if (!compFile.value || !competitorShopId.value) return
  uploading.value = true
  try {
    lastUpload.value = await uploadCompetitorCsv(competitorShopId.value, compFile.value)
    ElMessage.success('已自动整理格式并更新竞品档案，可生成对比报告')
    compFileList.value = []
    compFile.value = null
  } finally {
    uploading.value = false
  }
}

async function generateReport() {
  if (!ownAnalysisReady.value) {
    ElMessage.warning(readiness.value.message || '请先完成自营数据分析')
    return
  }
  loading.value = true
  agentAnswer.value = ''
  try {
    report.value = await runCompareReport(ownShopId.value, competitorShopId.value)
    await refreshPlan()
    await nextTick()
    renderChart()
    ElMessage.success('对比报告已生成')
  } finally {
    loading.value = false
  }
}

async function askAgent() {
  if (!ownAnalysisReady.value) {
    ElMessage.warning(readiness.value.message || '请先完成自营数据分析')
    return
  }
  if (!agentQuestion.value?.trim()) return
  agentLoading.value = true
  try {
    const res = await compareAgentQuery(
      ownShopId.value,
      competitorShopId.value,
      agentQuestion.value.trim()
    )
    agentAnswer.value = res.answer || ''
    await refreshPlan()
  } finally {
    agentLoading.value = false
  }
}

onMounted(async () => {
  loading.value = true
  try {
    await loadShops()
  } finally {
    loading.value = false
  }
  window.addEventListener('resize', () => chart?.resize())
})

onUnmounted(() => chart?.dispose())
</script>

<style scoped>
.competitor-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.top-alert {
  margin-bottom: 0;
}
.block {
  margin-bottom: 0;
}
.header-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.template-tip {
  font-size: 12px;
  color: var(--el-color-primary);
  text-decoration: none;
}
.template-tip:hover {
  text-decoration: underline;
}
.format-hint {
  font-size: 13px;
  color: var(--color-fg-muted, #606266);
  margin: 0 0 12px;
}
.upload-btn {
  margin-top: 12px;
  width: 100%;
}
.prereq-hint {
  margin: 10px 0 0;
  font-size: 13px;
  color: var(--el-color-warning);
}
.mt {
  margin-top: 12px;
}
.section-title {
  margin: 20px 0 10px;
  font-size: 15px;
}
.chart {
  height: 300px;
  width: 100%;
}
.report-md {
  line-height: 1.8;
  color: var(--color-fg-muted);
  padding: 12px;
  background: var(--color-bg-muted, #f5f7fa);
  border-radius: 8px;
}
.agent-answer {
  margin-top: 12px;
  padding: 12px;
  background: #ecf5ff;
  border-radius: 8px;
  line-height: 1.7;
  white-space: pre-wrap;
}
</style>
