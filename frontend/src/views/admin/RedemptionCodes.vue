<template>
  <el-row :gutter="16">
    <el-col :span="8">
      <el-card shadow="hover">
        <template #header>批量生成卡密</template>
        <el-form label-width="90px">
          <el-form-item label="面额积分">
            <el-input-number v-model="form.credits" :min="1" />
          </el-form-item>
          <el-form-item label="数量">
            <el-input-number v-model="form.count" :min="1" :max="500" />
          </el-form-item>
          <el-form-item label="有效天数">
            <el-input-number v-model="form.validDays" :min="0" placeholder="空=永久" />
          </el-form-item>
          <el-form-item label="备注">
            <el-input v-model="form.remark" />
          </el-form-item>
          <el-button type="primary" :loading="creating" @click="handleCreate">生成</el-button>
        </el-form>
        <el-alert v-if="lastBatch.length" type="success" :closable="false" class="batch-alert">
          <p>批次 {{ lastBatchNo }} 已生成 {{ lastBatch.length }} 张，请妥善保存：</p>
          <pre class="codes">{{ lastBatch.map((c) => c.display).join('\n') }}</pre>
        </el-alert>
      </el-card>
    </el-col>
    <el-col :span="16">
      <el-card shadow="hover">
        <template #header>卡密列表</template>
        <el-table :data="records" v-loading="loading" stripe>
          <el-table-column prop="code" label="卡密" width="200" />
          <el-table-column prop="credits" label="积分" width="80" />
          <el-table-column prop="batchNo" label="批次" width="160" />
          <el-table-column prop="status" label="状态" width="90" />
          <el-table-column prop="redeemedBy" label="兑换用户" width="100" />
          <el-table-column label="操作" width="100">
            <template #default="{ row }">
              <el-button v-if="row.status === 'UNUSED'" link type="danger" @click="handleRevoke(row.id)">
                作废
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
    </el-col>
  </el-row>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createRedemptionBatch, listRedemptionCodes, revokeRedemptionCode } from '../../api/admin'

const form = reactive({ credits: 100, count: 10, validDays: 30, remark: '' })
const creating = ref(false)
const loading = ref(false)
const records = ref([])
const lastBatch = ref([])
const lastBatchNo = ref('')

async function handleCreate() {
  creating.value = true
  try {
    const data = await createRedemptionBatch({
      credits: form.credits,
      count: form.count,
      validDays: form.validDays || null,
      remark: form.remark
    })
    lastBatch.value = data.codes || []
    lastBatchNo.value = data.batchNo
    ElMessage.success('生成成功')
    load()
  } finally {
    creating.value = false
  }
}

async function load() {
  loading.value = true
  try {
    const data = await listRedemptionCodes({ page: 1, size: 50 })
    records.value = data.records || []
  } finally {
    loading.value = false
  }
}

async function handleRevoke(id) {
  await ElMessageBox.confirm('确认作废该卡密？', '提示', { type: 'warning' })
  await revokeRedemptionCode(id)
  ElMessage.success('已作废')
  load()
}

onMounted(load)
</script>

<style scoped>
.batch-alert {
  margin-top: 16px;
}
.codes {
  font-size: 12px;
  max-height: 200px;
  overflow: auto;
  margin: 8px 0 0;
}
</style>
