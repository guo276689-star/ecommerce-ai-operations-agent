import axios from 'axios'
import { ElMessage, ElMessageBox } from 'element-plus'
import router from '../router'

const request = axios.create({
  baseURL: '/api',
  timeout: 120000
})

request.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

request.interceptors.response.use(
  (res) => {
    const body = res.data
    const silent = res.config?.silent
    if (body.code !== 200) {
      if (body.code === 402 && !silent) {
        ElMessageBox.confirm(
          body.message || '积分不足，是否前往充值？',
          '积分不足',
          { confirmButtonText: '去充值', cancelButtonText: '取消', type: 'warning' }
        )
          .then(() => router.push('/dashboard/billing'))
          .catch(() => {})
      } else if (!silent) {
        ElMessage.error(body.message || '请求失败')
      }
      return Promise.reject(new Error(body.message))
    }
    return body.data
  },
  (err) => {
    const silent = err.config?.silent
    const status = err.response?.status
    const code = err.response?.data?.code
    const msg = err.response?.data?.message || err.message || '网络错误'
    if (status === 402 || code === 402) {
      if (!silent) {
        ElMessageBox.confirm(msg || '积分不足，是否前往充值？', '积分不足', {
          confirmButtonText: '去充值',
          cancelButtonText: '取消',
          type: 'warning'
        })
          .then(() => router.push('/dashboard/billing'))
          .catch(() => {})
      }
      return Promise.reject(err)
    }
    if (status === 401) {
      localStorage.removeItem('token')
      localStorage.removeItem('role')
      router.push(router.currentRoute.value.path.startsWith('/admin') ? '/admin/login' : '/login')
    }
    if (status === 403 && router.currentRoute.value.path.startsWith('/admin')) {
      localStorage.removeItem('token')
      localStorage.removeItem('role')
      if (!silent) {
        ElMessage.error('无管理员权限')
      }
      router.push('/admin/login')
    }
    if (!silent) {
      ElMessage.error(msg)
    }
    return Promise.reject(err)
  }
)

export default request
