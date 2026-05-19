<template>
  <div class="admin-login-page">
    <div class="login-card">
      <h2>运营监管台</h2>
      <p class="hint">管理员账号登录</p>
      <el-form :model="form" @submit.prevent>
        <el-form-item>
          <el-input v-model="form.username" placeholder="用户名" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="form.password" type="password" show-password placeholder="密码" @keyup.enter="handleLogin" />
        </el-form-item>
        <el-button type="primary" class="full-btn" :loading="loading" @click="handleLogin">登录</el-button>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '../../api/request'

const router = useRouter()
const loading = ref(false)
const form = reactive({ username: '', password: '' })

async function handleLogin() {
  if (!form.username || !form.password) return
  loading.value = true
  try {
    const data = await request.post('/auth/login', form)
    if (data.role !== 'ADMIN') {
      ElMessage.error('非管理员账号，请使用运营账号登录')
      return
    }
    localStorage.setItem('token', data.token)
    localStorage.setItem('username', data.username)
    localStorage.setItem('role', data.role)
    await router.push('/admin/dashboard')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.admin-login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #0F172A 0%, #1E3A8A 100%);
}
.login-card {
  width: 380px;
  padding: 8px;
  background: var(--color-bg-card);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-lg);
}
h2 {
  font-size: 20px;
  color: var(--color-fg);
  text-align: center;
  margin: 24px 0 4px;
}
.hint {
  text-align: center;
  color: var(--color-fg-muted);
  font-size: 13px;
  margin-bottom: 24px;
}
.full-btn {
  width: 100%;
}
</style>
