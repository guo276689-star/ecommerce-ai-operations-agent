<template>
  <el-card>
    <h3>账户信息</h3>
    <el-descriptions :column="1" border v-if="user">
      <el-descriptions-item label="用户名">{{ user.username }}</el-descriptions-item>
      <el-descriptions-item label="邮箱">{{ user.email || '未设置' }}</el-descriptions-item>
      <el-descriptions-item label="套餐">
        <el-tag :type="user.pro ? 'warning' : 'info'">{{ user.planLabel }}</el-tag>
      </el-descriptions-item>
      <el-descriptions-item v-if="!user.pro" label="今日剩余分析">
        {{ user.remaining }} 次
      </el-descriptions-item>
    </el-descriptions>

    <div class="actions">
      <el-button v-if="!user?.pro" type="warning" @click="upgrade">升级 Pro（演示）</el-button>
    </div>

    <el-divider />

    <h3>Pro 版权益</h3>
    <ul class="benefits">
      <li>无限次 AI 数据分析</li>
      <li>多 Agent 智能问答与用户画像</li>
      <li>SQL 自然语言查询</li>
      <li>运营日报 PDF 导出</li>
      <li>每日 8:00 自动日报 + 邮件通知</li>
    </ul>
  </el-card>
</template>

<script setup>
import { ref, onMounted, inject } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../api/request'

const showUpgrade = inject('showUpgrade', () => {})
const refreshPlan = inject('refreshPlan', () => {})
const user = ref(null)

async function load() {
  user.value = await request.get('/user/me')
}

function upgrade() {
  showUpgrade()
  setTimeout(load, 500)
}

onMounted(load)
</script>

<style scoped>
h3 {
  margin: 0 0 16px;
}
.actions {
  margin-top: 20px;
}
.benefits {
  color: #606266;
  line-height: 1.8;
}
</style>
