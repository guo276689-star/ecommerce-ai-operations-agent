<template>
  <el-card shadow="hover">
    <template #header>
      <div class="toolbar">
        <el-input v-model="filters.userId" placeholder="用户ID" clearable style="width: 120px" />
        <el-select v-model="filters.bizType" placeholder="流水类型" clearable style="width: 140px">
          <el-option label="充值" value="RECHARGE" />
          <el-option label="消费" value="CONSUME" />
          <el-option label="赠送" value="GIFT" />
          <el-option label="退款" value="REFUND" />
          <el-option label="调账" value="ADJUST" />
          <el-option label="卡密兑换" value="REDEEM" />
        </el-select>
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          range-separator="至"
          start-placeholder="开始"
          end-placeholder="结束"
          value-format="YYYY-MM-DD"
        />
        <el-input v-model="filters.keyword" placeholder="备注/业务ID" clearable style="width: 160px" />
        <el-button type="primary" @click="search">查询</el-button>
      </div>
    </template>
    <el-table :data="records" v-loading="loading" stripe>
      <el-table-column prop="createdAt" label="时间" width="170" />
      <el-table-column prop="userId" label="用户ID" width="90" />
      <el-table-column prop="username" label="用户名" width="120" />
      <el-table-column label="变动" width="90">
        <template #default="{ row }">
          <span :class="row.delta > 0 ? 'plus' : 'minus'">{{ row.delta > 0 ? '+' : '' }}{{ row.delta }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="balanceAfter" label="余额" width="90" />
      <el-table-column prop="bizType" label="类型" width="100" />
      <el-table-column prop="bizId" label="业务ID" width="140" show-overflow-tooltip />
      <el-table-column prop="remark" label="说明" show-overflow-tooltip />
    </el-table>
    <el-pagination
      class="pager"
      layout="total, prev, pager, next"
      :total="total"
      v-model:current-page="page"
      :page-size="size"
      @current-change="load"
    />
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { searchLedger } from '../../api/admin'

const loading = ref(false)
const records = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const dateRange = ref([])
const filters = reactive({ userId: '', bizType: '', keyword: '' })

async function load() {
  loading.value = true
  try {
    const params = {
      page: page.value,
      size: size.value,
      bizType: filters.bizType || undefined,
      keyword: filters.keyword || undefined,
      userId: filters.userId ? Number(filters.userId) : undefined,
      from: dateRange.value?.[0],
      to: dateRange.value?.[1]
    }
    const data = await searchLedger(params)
    records.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  align-items: center;
}
.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
.plus {
  color: #67c23a;
}
.minus {
  color: #f56c6c;
}
</style>
