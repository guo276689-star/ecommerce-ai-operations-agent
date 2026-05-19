<template>
  <el-card>
    <template #header>
      <div class="header-row">
        <span>我的店铺</span>
        <el-button type="primary" size="small" @click="openCreate">新建档案</el-button>
      </div>
    </template>

    <el-table :data="shops" stripe>
      <el-table-column prop="name" label="名称" />
      <el-table-column prop="profileType" label="类型" width="100">
        <template #default="{ row }">
          <el-tag :type="row.profileType === 'OWN' ? 'success' : 'warning'" size="small">
            {{ row.profileType === 'OWN' ? '自营' : '竞品' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="platform" label="平台" width="100" />
      <el-table-column prop="note" label="备注" show-overflow-tooltip />
      <el-table-column label="操作" width="120">
        <template #default="{ row }">
          <el-button
            v-if="row.name !== '我的店铺' || row.profileType !== 'OWN'"
            link
            type="danger"
            @click="remove(row)"
          >
            删除
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="480px" @closed="resetForm">
      <el-form :model="form" label-width="90px">
        <el-form-item label="名称" required>
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="类型" required>
          <el-select v-model="form.profileType" style="width: 100%" @change="onTypeChange">
            <el-option label="自营店铺" value="OWN" />
            <el-option label="竞品档案" value="COMPETITOR" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.profileType === 'COMPETITOR'" label="竞品 CSV" required>
          <p class="csv-hint">创建竞品档案必须上传符合规范的 CSV（商品名、价格、快照日期）</p>
          <el-upload
            :auto-upload="false"
            :limit="1"
            accept=".csv,.xlsx"
            :on-change="onCsvChange"
            :file-list="csvFileList"
          >
            <el-button type="primary" plain>选择竞品 CSV</el-button>
          </el-upload>
        </el-form-item>
        <el-form-item label="平台">
          <el-input v-model="form.platform" placeholder="taobao / jd / pdd" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.note" type="textarea" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listShops, createShop, createCompetitorShopWithCsv, deleteShop } from '../api/shops'

const router = useRouter()
const shops = ref([])
const dialogVisible = ref(false)
const saving = ref(false)
const csvFileList = ref([])
const csvFile = ref(null)
const form = ref({ name: '', profileType: 'OWN', platform: 'other', note: '' })

const dialogTitle = computed(() =>
  form.value.profileType === 'COMPETITOR' ? '新建竞品档案（须上传 CSV）' : '新建自营店铺'
)

function onTypeChange() {
  csvFileList.value = []
  csvFile.value = null
}

function onCsvChange(file) {
  csvFile.value = file.raw
  csvFileList.value = [file]
}

function resetForm() {
  form.value = { name: '', profileType: 'OWN', platform: 'other', note: '' }
  csvFileList.value = []
  csvFile.value = null
}

function openCreate() {
  resetForm()
  dialogVisible.value = true
}

async function load() {
  shops.value = (await listShops()) || []
}

async function save() {
  if (!form.value.name?.trim()) {
    ElMessage.warning('请填写名称')
    return
  }
  saving.value = true
  try {
    if (form.value.profileType === 'COMPETITOR') {
      if (!csvFile.value) {
        ElMessage.warning('请上传竞品 CSV 文件')
        return
      }
      const imported = (await createCompetitorShopWithCsv(
        form.value.name,
        form.value.platform,
        form.value.note,
        csvFile.value
      )) || {}
      if (imported.imported > 0) {
        ElMessage.success('竞品档案已创建，数据已自动整理入库')
      } else {
        ElMessage.warning('竞品档案已创建，请在「竞品分析」页上传 CSV 自动整理入库')
      }
      dialogVisible.value = false
      await load()
      await router.push('/dashboard/compare')
    } else {
      await createShop(form.value)
      dialogVisible.value = false
      ElMessage.success('已创建')
      await load()
    }
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  await ElMessageBox.confirm(
    `确定删除「${row.name}」？将同时删除该档案下的上传记录与竞品快照数据。`,
    '确认'
  )
  await deleteShop(row.id)
  ElMessage.success('已删除')
  await load()
}

onMounted(load)
</script>

<style scoped>
.header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.csv-hint {
  font-size: 12px;
  color: #909399;
  margin: 0 0 8px;
}
</style>
