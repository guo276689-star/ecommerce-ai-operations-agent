<template>
  <el-card class="upload-card">
    <p class="hint">
      仅上传<strong>自营店铺经营订单</strong>（CSV/Excel）。竞品数据请在侧栏「竞品分析」中上传，与本模块完全分离。
    </p>

    <el-form label-width="100px" class="form-block">
      <el-form-item label="自营店铺" required>
        <el-select v-model="shopId" placeholder="请选择自营店铺" style="width: 100%">
          <el-option v-for="s in ownShops" :key="s.id" :label="s.name" :value="s.id" />
        </el-select>
        <el-button link type="primary" @click="$router.push('/dashboard/shops')">管理店铺</el-button>
      </el-form-item>
    </el-form>

    <el-upload
      drag
      :auto-upload="false"
      :limit="1"
      accept=".csv,.xlsx"
      :on-change="onFileChange"
      :file-list="fileList"
    >
      <el-icon class="el-icon--upload"><upload-filled /></el-icon>
      <div class="el-upload__text">将订单文件拖到此处，或<em>点击上传</em></div>
    </el-upload>

    <el-button
      type="primary"
      class="submit-btn"
      :loading="uploading"
      :disabled="!selectedFile || !shopId"
      @click="submitUpload"
    >
      开始上传并分析
    </el-button>
  </el-card>
</template>

<script setup>
import { ref, onMounted, inject } from 'vue'
import { useRouter } from 'vue-router'
import { UploadFilled } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../api/request'
import { listShops } from '../api/shops'

const router = useRouter()
const refreshPlan = inject('refreshPlan', () => {})
const showUpgrade = inject('showUpgrade', () => {})

const ownShops = ref([])
const shopId = ref(null)
const fileList = ref([])
const selectedFile = ref(null)
const uploading = ref(false)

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

onMounted(async () => {
  const all = (await listShops('OWN')) || []
  ownShops.value = all
  if (all.length) shopId.value = all[0].id
})

async function submitUpload() {
  if (!selectedFile.value || !shopId.value) {
    ElMessage.warning('请选择自营店铺并选择文件')
    return
  }
  const form = new FormData()
  form.append('file', selectedFile.value)
  form.append('shopId', String(shopId.value))
  uploading.value = true
  try {
    const data = await request.post('/file/upload', form)
    await refreshPlan()
    await router.push(`/analysis/${data.fileId}`)
  } catch (e) {
    const msg = e?.response?.data?.message || e?.message || ''
    if (msg.includes('次数') || e?.response?.status === 403) {
      ElMessageBox.confirm(msg || '今日分析次数已用完', '升级 Pro', {
        confirmButtonText: '升级 Pro',
        cancelButtonText: '取消',
        type: 'warning'
      })
        .then(() => showUpgrade())
        .catch(() => {})
    }
  } finally {
    uploading.value = false
  }
}
</script>

<style scoped>
.hint {
  color: #909399;
  font-size: 14px;
  margin-bottom: 16px;
  line-height: 1.6;
}
.form-block {
  margin-bottom: 16px;
}
.submit-btn {
  margin-top: 16px;
  width: 100%;
}
</style>
