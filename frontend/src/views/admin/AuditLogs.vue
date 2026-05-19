<template>
  <el-card shadow="hover">
    <template #header>管理员操作审计</template>
    <el-table :data="records" v-loading="loading" stripe>
      <el-table-column prop="createdAt" label="时间" width="170" />
      <el-table-column prop="adminId" label="管理员" width="90" />
      <el-table-column prop="action" label="操作" width="160" />
      <el-table-column prop="targetType" label="对象类型" width="120" />
      <el-table-column prop="targetId" label="对象ID" width="120" />
      <el-table-column prop="ip" label="IP" width="130" />
      <el-table-column prop="detailJson" label="详情" show-overflow-tooltip />
    </el-table>
    <el-pagination
      class="pager"
      layout="total, prev, pager, next"
      :total="total"
      v-model:current-page="page"
      :page-size="20"
      @current-change="load"
    />
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { listAuditLogs } from '../../api/admin'

const loading = ref(false)
const records = ref([])
const total = ref(0)
const page = ref(1)

async function load() {
  loading.value = true
  try {
    const data = await listAuditLogs({ page: page.value, size: 20 })
    records.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
