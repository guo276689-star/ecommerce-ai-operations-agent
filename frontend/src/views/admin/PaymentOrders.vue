<template>
  <el-card shadow="hover">
    <template #header>
      <el-select v-model="status" placeholder="订单状态" clearable style="width: 140px" @change="load">
        <el-option label="待支付" value="PENDING" />
        <el-option label="已支付" value="PAID" />
      </el-select>
    </template>
    <el-table :data="records" v-loading="loading" stripe>
      <el-table-column prop="orderNo" label="订单号" min-width="200" />
      <el-table-column prop="userId" label="用户" width="80" />
      <el-table-column prop="productId" label="商品" width="120" />
      <el-table-column label="金额(元)" width="100">
        <template #default="{ row }">{{ (row.amountFen / 100).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column prop="creditsGranted" label="积分" width="80" />
      <el-table-column prop="status" label="状态" width="90" />
      <el-table-column prop="paidAt" label="支付时间" width="170" />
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
import { listOrders } from '../../api/admin'

const loading = ref(false)
const records = ref([])
const total = ref(0)
const page = ref(1)
const status = ref('')

async function load() {
  loading.value = true
  try {
    const data = await listOrders({ page: page.value, size: 20, status: status.value })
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
