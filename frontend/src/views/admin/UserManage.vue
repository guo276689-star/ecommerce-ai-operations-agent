<template>
  <el-card shadow="hover">
    <template #header>
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="用户名/邮箱" clearable style="width: 220px" @keyup.enter="load" />
        <el-select v-model="status" placeholder="状态" clearable style="width: 120px" @change="load">
          <el-option label="正常" value="ACTIVE" />
          <el-option label="禁用" value="DISABLED" />
        </el-select>
        <el-select v-model="plan" placeholder="套餐" clearable style="width: 120px" @change="load">
          <el-option label="免费版" value="free" />
          <el-option label="Pro" value="pro" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
      </div>
    </template>
    <el-table :data="users" v-loading="loading" stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="username" label="用户名" />
      <el-table-column prop="email" label="邮箱" />
      <el-table-column prop="planType" label="套餐" width="90" />
      <el-table-column prop="balance" label="积分" width="90" />
      <el-table-column prop="status" label="状态" width="90" />
      <el-table-column label="操作" width="280">
        <template #default="{ row }">
          <el-button link type="primary" @click="openAdjust(row)">调账</el-button>
          <el-button link type="warning" @click="openPro(row)">开通Pro</el-button>
          <el-button link :type="row.status === 'ACTIVE' ? 'danger' : 'success'" @click="toggleStatus(row)">
            {{ row.status === 'ACTIVE' ? '禁用' : '启用' }}
          </el-button>
        </template>
      </el-table-column>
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

  <el-dialog v-model="adjustVisible" title="积分调账" width="400px">
    <el-form label-width="80px">
      <el-form-item label="变动">
        <el-input-number v-model="adjustDelta" :step="10" />
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="adjustRemark" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="adjustVisible = false">取消</el-button>
      <el-button type="primary" @click="submitAdjust">确定</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="proVisible" title="开通 Pro" width="400px">
    <el-form label-width="100px">
      <el-form-item label="天数">
        <el-input-number v-model="proDays" :min="1" />
      </el-form-item>
      <el-form-item label="赠送积分">
        <el-input-number v-model="giftCredits" :min="0" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="proVisible = false">取消</el-button>
      <el-button type="primary" @click="submitPro">确定</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { listUsers, updateUserStatus, adjustUserCredits, grantUserPro } from '../../api/admin'

const loading = ref(false)
const users = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const keyword = ref('')
const status = ref('')
const plan = ref('')

const adjustVisible = ref(false)
const proVisible = ref(false)
const currentUser = ref(null)
const adjustDelta = ref(100)
const adjustRemark = ref('管理员调账')
const proDays = ref(30)
const giftCredits = ref(500)

async function load() {
  loading.value = true
  try {
    const data = await listUsers({
      page: page.value,
      size: size.value,
      keyword: keyword.value,
      status: status.value,
      plan: plan.value
    })
    users.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function openAdjust(row) {
  currentUser.value = row
  adjustVisible.value = true
}

function openPro(row) {
  currentUser.value = row
  proVisible.value = true
}

async function submitAdjust() {
  await adjustUserCredits(currentUser.value.id, adjustDelta.value, adjustRemark.value)
  ElMessage.success('调账成功')
  adjustVisible.value = false
  load()
}

async function submitPro() {
  await grantUserPro(currentUser.value.id, proDays.value, giftCredits.value)
  ElMessage.success('已开通 Pro')
  proVisible.value = false
  load()
}

async function toggleStatus(row) {
  const next = row.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
  await updateUserStatus(row.id, next)
  ElMessage.success('状态已更新')
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}
.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
