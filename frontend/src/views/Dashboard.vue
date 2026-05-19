<template>
  <div class="page">
    <header class="header">
      <h2>数据上传</h2>
      <div class="user">
        <span>{{ username }}</span>
        <el-button link type="danger" @click="logout">退出</el-button>
      </div>
    </header>

    <el-card class="upload-card">
      <p class="hint">支持淘宝/拼多多订单导出的 CSV、Excel（.xlsx），单文件最大 20MB</p>
      <el-upload
        drag
        :auto-upload="false"
        :limit="1"
        accept=".csv,.xlsx"
        :on-change="onFileChange"
        :file-list="fileList"
      >
        <el-icon class="el-icon--upload"><upload-filled /></el-icon>
        <div class="el-upload__text">将文件拖到此处，或<em>点击上传</em></div>
      </el-upload>
      <el-button
        type="primary"
        class="submit-btn"
        :loading="uploading"
        :disabled="!selectedFile"
        @click="submitUpload"
      >
        开始上传并分析
      </el-button>

      <div v-if="lastUpload" class="result">
        <el-alert
          type="success"
          :title="`已上传：${lastUpload.fileName}`"
          :description="`上传时间：${formatTime(lastUpload.uploadedAt)} · fileId=${lastUpload.fileId}`"
          show-icon
        />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { UploadFilled } from '@element-plus/icons-vue'
import request from '../api/request'

const router = useRouter()
const username = computed(() => localStorage.getItem('username') || '用户')
const fileList = ref([])
const selectedFile = ref(null)
const uploading = ref(false)
const lastUpload = ref(null)

function onFileChange(file) {
  const name = file.name?.toLowerCase() || ''
  if (!name.endsWith('.csv') && !name.endsWith('.xlsx')) {
    fileList.value = []
    selectedFile.value = null
    return
  }
  selectedFile.value = file.raw
  fileList.value = [file]
}

function formatTime(t) {
  if (!t) return ''
  return new Date(t).toLocaleString('zh-CN')
}

async function submitUpload() {
  if (!selectedFile.value) return
  const form = new FormData()
  form.append('file', selectedFile.value)
  uploading.value = true
  try {
    const data = await request.post('/file/upload', form)
    lastUpload.value = data
    await router.push(`/analysis/${data.fileId}`)
  } finally {
    uploading.value = false
  }
}

async function logout() {
  try {
    await request.post('/auth/logout')
  } catch {
    /* 忽略登出接口失败，仍清除本地 Token */
  }
  localStorage.removeItem('token')
  localStorage.removeItem('username')
  router.push('/login')
}
</script>

<style scoped>
.page {
  max-width: 720px;
  margin: 0 auto;
  padding: 24px;
}
.header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}
.user {
  display: flex;
  align-items: center;
  gap: 12px;
  color: #606266;
}
.upload-card {
  padding: 8px;
}
.hint {
  color: #909399;
  font-size: 14px;
  margin-bottom: 16px;
}
.submit-btn {
  margin-top: 16px;
  width: 100%;
}
.result {
  margin-top: 20px;
}
</style>
