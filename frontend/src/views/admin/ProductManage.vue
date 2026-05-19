<template>
  <el-card shadow="hover">
    <template #header>
      <div class="toolbar">
        <span>商品配置</span>
        <el-button type="primary" @click="openCreate">新增商品</el-button>
      </div>
    </template>
    <el-table :data="products" v-loading="loading" stripe>
      <el-table-column prop="productId" label="ID" width="120" />
      <el-table-column prop="title" label="标题" />
      <el-table-column prop="productType" label="类型" width="110" />
      <el-table-column label="价格(元)" width="100">
        <template #default="{ row }">{{ row.priceYuan }}</template>
      </el-table-column>
      <el-table-column prop="credits" label="积分" width="80" />
      <el-table-column prop="proDays" label="Pro天数" width="90" />
      <el-table-column prop="sortOrder" label="排序" width="70" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.enabled ? 'success' : 'info'">{{ row.enabled ? '上架' : '下架' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="200">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link :type="row.enabled ? 'warning' : 'success'" @click="toggleEnabled(row)">
            {{ row.enabled ? '下架' : '上架' }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>
  </el-card>

  <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑商品' : '新增商品'" width="520px">
    <el-form :model="form" label-width="110px">
      <el-form-item label="商品ID">
        <el-input v-model="form.productId" :disabled="isEdit" />
      </el-form-item>
      <el-form-item label="类型">
        <el-select v-model="form.productType" style="width: 100%">
          <el-option label="积分包" value="CREDIT_PACK" />
          <el-option label="Pro月付" value="PRO_MONTH" />
          <el-option label="Pro年付" value="PRO_YEAR" />
        </el-select>
      </el-form-item>
      <el-form-item label="标题">
        <el-input v-model="form.title" />
      </el-form-item>
      <el-form-item label="价格(分)">
        <el-input-number v-model="form.priceFen" :min="1" />
      </el-form-item>
      <el-form-item label="赠送积分">
        <el-input-number v-model="form.credits" :min="0" />
      </el-form-item>
      <el-form-item label="Pro天数">
        <el-input-number v-model="form.proDays" :min="0" />
      </el-form-item>
      <el-form-item label="每日免费次数">
        <el-input-number v-model="form.dailyFreeBonus" :min="0" />
      </el-form-item>
      <el-form-item label="排序">
        <el-input-number v-model="form.sortOrder" :min="0" />
      </el-form-item>
      <el-form-item label="上架">
        <el-switch v-model="form.enabled" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { listProducts, createProduct, updateProduct, setProductEnabled } from '../../api/admin'

const loading = ref(false)
const saving = ref(false)
const products = ref([])
const dialogVisible = ref(false)
const isEdit = ref(false)
const form = reactive({
  productId: '',
  productType: 'CREDIT_PACK',
  title: '',
  priceFen: 1000,
  credits: 100,
  proDays: 0,
  dailyFreeBonus: 0,
  sortOrder: 0,
  enabled: true
})

async function load() {
  loading.value = true
  try {
    products.value = await listProducts()
  } finally {
    loading.value = false
  }
}

function resetForm() {
  Object.assign(form, {
    productId: '',
    productType: 'CREDIT_PACK',
    title: '',
    priceFen: 1000,
    credits: 100,
    proDays: 0,
    dailyFreeBonus: 0,
    sortOrder: 0,
    enabled: true
  })
}

function openCreate() {
  isEdit.value = false
  resetForm()
  dialogVisible.value = true
}

function openEdit(row) {
  isEdit.value = true
  Object.assign(form, { ...row, enabled: row.enabled !== false })
  dialogVisible.value = true
}

async function submit() {
  saving.value = true
  try {
    if (isEdit.value) {
      await updateProduct(form.productId, { ...form })
    } else {
      await createProduct({ ...form })
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggleEnabled(row) {
  await setProductEnabled(row.productId, !row.enabled)
  ElMessage.success('已更新')
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
</style>
