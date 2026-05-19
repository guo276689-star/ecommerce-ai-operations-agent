<template>
  <div v-loading="loading">
    <el-tabs v-model="activeTab">
      <el-tab-pane label="手动生成报告" name="manual">
        <el-empty v-if="!manualReports.length" description="暂无报告，请在分析页生成" />
        <el-card v-for="r in manualReports" :key="r.reportId" class="report-item" shadow="hover">
          <div class="meta">
            <span>报告 #{{ r.reportId }}</span>
            <span class="time">{{ r.createdAt }}</span>
          </div>
          <el-button type="primary" link @click="openReport(r)">查看</el-button>
        </el-card>
      </el-tab-pane>
      <el-tab-pane label="自动日报 (Pro)" name="daily">
        <el-alert
          v-if="!isPro"
          type="info"
          title="Pro 用户每日 8:00 自动生成运营日报并邮件通知"
          show-icon
          style="margin-bottom: 16px"
        />
        <el-empty v-if="!dailyReports.length" description="暂无自动日报" />
        <el-card v-for="r in dailyReports" :key="r.id" class="report-item" shadow="hover">
          <div class="meta">
            <span>{{ r.reportDate }} 运营日报</span>
            <span class="time">{{ r.createdAt }}</span>
          </div>
          <div class="preview">{{ preview(r.content) }}</div>
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="dialogVisible" title="报告详情" width="720px">
      <div class="report-body" v-html="renderMarkdown(currentContent)" />
      <template #footer>
        <el-button
          v-if="currentReportId && isPro"
          type="primary"
          :loading="pdfLoading"
          @click="exportPdf"
        >
          导出 PDF
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, inject } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../api/request'
import { downloadReportPdf } from '../api/report'

const planInfo = inject('planInfo', ref({ pro: false }))
const isPro = computed(() => planInfo.value?.pro === true)

const loading = ref(false)
const activeTab = ref('manual')
const manualReports = ref([])
const dailyReports = ref([])
const dialogVisible = ref(false)
const currentContent = ref('')
const currentReportId = ref(null)
const pdfLoading = ref(false)

function preview(text) {
  if (!text) return ''
  return text.length > 120 ? text.slice(0, 120) + '...' : text
}

async function loadDaily() {
  try {
    dailyReports.value = await request.get('/daily-reports')
  } catch {
    dailyReports.value = []
  }
}

async function loadManual() {
  try {
    manualReports.value = await request.get('/report/list')
  } catch {
    manualReports.value = []
  }
}

function openReport(r) {
  currentReportId.value = r.reportId
  currentContent.value = r.content || ''
  dialogVisible.value = true
}

async function exportPdf() {
  if (!currentReportId.value) return
  pdfLoading.value = true
  try {
    await downloadReportPdf(currentReportId.value)
    ElMessage.success('PDF 已下载')
  } catch (e) {
    ElMessage.error(e?.message || '导出失败')
  } finally {
    pdfLoading.value = false
  }
}

function escapeHtml(s) {
  return String(s)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
}

function renderMarkdown(md) {
  const text = md == null ? '' : String(md)
  return text
    .split('\n')
    .map((line) => {
      const t = line.trim()
      if (t.startsWith('# ')) return `<h2>${escapeHtml(t.slice(2))}</h2>`
      if (t.startsWith('## ')) return `<h3>${escapeHtml(t.slice(3))}</h3>`
      if (t.startsWith('- ')) return `<li>${escapeHtml(t.slice(2))}</li>`
      if (!t) return '<br/>'
      return `<p>${escapeHtml(t)}</p>`
    })
    .join('')
}

onMounted(async () => {
  loading.value = true
  await Promise.all([loadDaily(), loadManual()])
  loading.value = false
})
</script>

<style scoped>
.report-item {
  margin-bottom: 12px;
}
.meta {
  display: flex;
  justify-content: space-between;
  margin-bottom: 8px;
}
.time {
  color: #909399;
  font-size: 13px;
}
.preview {
  color: #606266;
  font-size: 13px;
  line-height: 1.6;
}
.report-body {
  max-height: 60vh;
  overflow-y: auto;
  line-height: 1.7;
}
</style>
