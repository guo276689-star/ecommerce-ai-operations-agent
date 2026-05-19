<template>
  <el-row :gutter="16" v-loading="loading">
    <el-col :span="8">
      <el-card shadow="hover">
        <template #header>用量汇总（近30天）</template>
        <p>Prompt Tokens: {{ summary.promptTokens ?? 0 }}</p>
        <p>Completion Tokens: {{ summary.completionTokens ?? 0 }}</p>
        <p>调用次数: {{ summary.callCount ?? 0 }}</p>
        <p>扣除积分: {{ summary.creditsCharged ?? 0 }}</p>
        <p>估算成本: ¥{{ ((summary.estimatedCostFen ?? 0) / 100).toFixed(2) }}</p>
      </el-card>
      <el-card shadow="hover" class="action-card">
        <template #header>按功能分布</template>
        <el-table :data="summary.byAction || []" size="small">
          <el-table-column prop="action" label="功能" />
          <el-table-column prop="count" label="次数" width="80" />
          <el-table-column prop="tokens" label="Tokens" width="100" />
        </el-table>
      </el-card>
    </el-col>
    <el-col :span="16">
      <el-card shadow="hover">
        <template #header>调用明细</template>
        <el-table :data="logs" stripe>
          <el-table-column prop="createdAt" label="时间" width="170" />
          <el-table-column prop="userId" label="用户" width="80" />
          <el-table-column prop="action" label="功能" width="120" />
          <el-table-column prop="promptTokens" label="Prompt" width="90" />
          <el-table-column prop="completionTokens" label="Completion" width="100" />
          <el-table-column prop="creditsCharged" label="积分" width="80" />
        </el-table>
        <el-pagination
          class="pager"
          layout="total, prev, pager, next"
          :total="logTotal"
          v-model:current-page="logPage"
          :page-size="20"
          @current-change="loadLogs"
        />
      </el-card>
    </el-col>
  </el-row>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getUsageSummary, getUsageLogs } from '../../api/admin'

const loading = ref(false)
const summary = ref({})
const logs = ref([])
const logTotal = ref(0)
const logPage = ref(1)

async function loadSummary() {
  const from = new Date()
  from.setDate(from.getDate() - 29)
  summary.value = await getUsageSummary({
    from: from.toISOString().slice(0, 10),
    to: new Date().toISOString().slice(0, 10)
  })
}

async function loadLogs() {
  const data = await getUsageLogs({ page: logPage.value, size: 20 })
  logs.value = data.records || []
  logTotal.value = data.total || 0
}

async function load() {
  loading.value = true
  try {
    await Promise.all([loadSummary(), loadLogs()])
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.action-card {
  margin-top: 16px;
}
.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
