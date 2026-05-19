<template>
  <el-card>
    <p class="hint">用户画像需 Pro 版，并在分析页通过多 Agent 问答生成。</p>
    <el-button type="primary" @click="goAnalysis">前往数据分析</el-button>
  </el-card>
</template>

<script setup>
import { useRouter } from 'vue-router'
import request from '../api/request'
import { ref, onMounted } from 'vue'

const router = useRouter()
const fileId = ref(null)

onMounted(async () => {
  try {
    const overview = await request.get('/dashboard/overview')
    fileId.value = overview.latestFileId
  } catch {
    /* ignore */
  }
})

function goAnalysis() {
  if (fileId.value) {
    router.push(`/analysis/${fileId.value}`)
  } else {
    router.push('/dashboard/upload')
  }
}
</script>

<style scoped>
.hint {
  color: #606266;
  margin-bottom: 16px;
}
</style>
