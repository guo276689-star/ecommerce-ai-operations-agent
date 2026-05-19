<template>
  <div class="login-page">
    <div class="login-card">
      <h1>AI 电商运营分析</h1>
      <p class="subtitle">登录后开始上传订单数据</p>
      <el-tabs v-model="tab">
        <el-tab-pane label="登录" name="login">
          <el-form ref="loginFormRef" :model="loginForm" :rules="rules" @submit.prevent>
            <el-form-item prop="username">
              <el-input v-model="loginForm.username" placeholder="用户名" />
            </el-form-item>
            <el-form-item prop="password">
              <el-input
                v-model="loginForm.password"
                type="password"
                placeholder="密码"
                show-password
                @keyup.enter="handleLogin"
              />
            </el-form-item>
            <el-button type="primary" class="full-btn" :loading="loading" @click="handleLogin">
              登录
            </el-button>
            <p class="forgot-link">
              <el-button type="primary" link @click="showForgotDialog = true">忘记密码?</el-button>
            </p>
          </el-form>
        </el-tab-pane>
        <el-tab-pane label="注册" name="register">
          <el-form ref="regFormRef" :model="regForm" :rules="regRules" @submit.prevent>
            <el-form-item prop="username">
              <el-input v-model="regForm.username" placeholder="用户名（3-32位）" />
            </el-form-item>
            <el-form-item prop="email">
              <el-input v-model="regForm.email" placeholder="邮箱（可选）" />
            </el-form-item>
            <el-form-item prop="password">
              <el-input v-model="regForm.password" type="password" placeholder="密码（至少8位，含大小写+数字）" show-password />
            </el-form-item>
            <el-button type="primary" class="full-btn" :loading="loading" @click="handleRegister">
              注册
            </el-button>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </div>

    <el-dialog v-model="showForgotDialog" title="重置密码" width="420px" :close-on-click-modal="false">
      <el-steps :active="forgotStep" align-center style="margin-bottom: 24px">
        <el-step title="输入邮箱" />
        <el-step title="重置密码" />
      </el-steps>
      <el-form
        ref="forgotFormRef"
        :model="forgotForm"
        :rules="forgotStep === 0 ? forgotRules : resetRules"
        @submit.prevent
      >
        <template v-if="forgotStep === 0">
          <el-form-item prop="email">
            <el-input v-model="forgotForm.email" placeholder="请输入注册邮箱" />
          </el-form-item>
        </template>
        <template v-else>
          <p style="text-align:center;color:var(--color-fg-muted);margin-bottom:16px;">
            验证码已发送至 {{ forgotForm.email }}
          </p>
          <el-form-item prop="code">
            <el-input
              v-model="forgotForm.code"
              placeholder="6 位邮箱验证码"
              maxlength="6"
              inputmode="numeric"
              autocomplete="one-time-code"
              @input="forgotForm.code = forgotForm.code.replace(/\D/g, '').slice(0, 6)"
            />
          </el-form-item>
          <el-form-item prop="newPassword">
            <el-input v-model="forgotForm.newPassword" type="password" placeholder="新密码（至少8位，含大小写+数字）" show-password />
          </el-form-item>
        </template>
      </el-form>
      <template #footer>
        <el-button @click="showForgotDialog = false">取消</el-button>
        <el-button
          v-if="forgotStep === 0"
          type="primary"
          :loading="forgotLoading"
          @click="handleSendCode"
        >
          发送验证码
        </el-button>
        <el-button
          v-else
          type="primary"
          :loading="forgotLoading"
          @click="handleResetPassword"
        >
          重置密码
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '../api/request'

const router = useRouter()
const tab = ref('login')
const loading = ref(false)
const loginFormRef = ref()
const regFormRef = ref()
const forgotFormRef = ref()

const loginForm = reactive({ username: '', password: '' })
const regForm = reactive({ username: '', password: '', email: '' })

const showForgotDialog = ref(false)
const forgotStep = ref(0)
const forgotLoading = ref(false)
const forgotForm = reactive({ email: '', code: '', newPassword: '' })

watch(showForgotDialog, (val) => {
  if (!val) resetForgotState()
})

function resetForgotState() {
  forgotStep.value = 0
  forgotForm.email = ''
  forgotForm.code = ''
  forgotForm.newPassword = ''
}

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}
const validatePassword = (_rule, value, callback) => {
  if (!value) return callback(new Error('请输入密码'))
  if (value.length < 8) return callback(new Error('密码至少 8 位'))
  if (!/[a-z]/.test(value)) return callback(new Error('密码必须包含小写字母'))
  if (!/[A-Z]/.test(value)) return callback(new Error('密码必须包含大写字母'))
  if (!/\d/.test(value)) return callback(new Error('密码必须包含数字'))
  callback()
}

const regRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 32, message: '用户名 3-32 位', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { validator: validatePassword, trigger: 'blur' }
  ]
}

const forgotRules = {
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '邮箱格式不正确', trigger: 'blur' }
  ]
}

const resetRules = {
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '邮箱格式不正确', trigger: 'blur' }
  ],
  code: [
    { required: true, message: '请输入验证码', trigger: 'blur' },
    { len: 6, message: '验证码为 6 位数字', trigger: 'blur' }
  ],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { validator: validatePassword, trigger: 'blur' }
  ]
}

async function saveToken(data) {
  localStorage.setItem('token', data.token)
  localStorage.setItem('username', data.username)
  localStorage.setItem('role', data.role || 'USER')
  if (data.role === 'ADMIN') {
    await router.push('/admin/dashboard')
    return
  }
  await router.push('/dashboard')
}

async function handleLogin() {
  await loginFormRef.value.validate()
  loading.value = true
  try {
    const data = await request.post('/auth/login', loginForm)
    await saveToken(data)
  } finally {
    loading.value = false
  }
}

async function handleRegister() {
  await regFormRef.value.validate()
  loading.value = true
  try {
    const data = await request.post('/auth/register', regForm)
    await saveToken(data)
  } finally {
    loading.value = false
  }
}

function normalizeEmail(email) {
  return (email || '').trim().toLowerCase()
}

async function handleSendCode() {
  await forgotFormRef.value?.validate()
  forgotForm.email = normalizeEmail(forgotForm.email)
  forgotLoading.value = true
  try {
    await request.post('/auth/forgot-password', { email: forgotForm.email })
    ElMessage.success('验证码已发送，请查收邮件')
    forgotStep.value = 1
  } catch {
    // error already shown by interceptor
  } finally {
    forgotLoading.value = false
  }
}

async function handleResetPassword() {
  await forgotFormRef.value?.validate()
  forgotForm.email = normalizeEmail(forgotForm.email)
  const code = String(forgotForm.code || '').trim().replace(/\D/g, '')
  forgotLoading.value = true
  try {
    await request.post('/auth/reset-password', {
      email: forgotForm.email,
      code,
      newPassword: forgotForm.newPassword
    })
    ElMessage.success('密码已重置，请使用新密码登录')
    showForgotDialog.value = false
    resetForgotState()
  } catch {
    // error already shown by interceptor
  } finally {
    forgotLoading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #1E3A8A 0%, #1E40AF 40%, #3B82F6 100%);
}
.login-card {
  width: 400px;
  padding: 40px;
  background: var(--color-bg-card);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-lg);
}
h1 {
  margin: 0 0 8px;
  font-size: 22px;
  text-align: center;
  color: var(--color-fg);
}
.subtitle {
  text-align: center;
  color: var(--color-fg-muted);
  font-size: 14px;
  margin: 0 0 24px;
}
.full-btn {
  width: 100%;
}
.forgot-link {
  text-align: right;
  margin-top: 8px;
}
</style>
