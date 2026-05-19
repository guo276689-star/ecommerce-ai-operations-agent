import request from './request'

export function getOverview(range = '7d') {
  return request.get('/admin/dashboard/overview', { params: { range } })
}

export function getTrends(metric, days = 7) {
  return request.get('/admin/dashboard/trends', { params: { metric, days } })
}

export function listUsers(params) {
  return request.get('/admin/users', { params })
}

export function getUserDetail(id) {
  return request.get(`/admin/users/${id}`)
}

export function updateUserStatus(id, status) {
  return request.put(`/admin/users/${id}/status`, { status })
}

export function adjustUserCredits(id, delta, remark) {
  return request.post(`/admin/users/${id}/credits`, { delta, remark })
}

export function grantUserPro(id, days, giftCredits) {
  return request.post(`/admin/users/${id}/pro`, { days, giftCredits })
}

export function createRedemptionBatch(body) {
  return request.post('/admin/redemption-codes/batch', body)
}

export function listRedemptionCodes(params) {
  return request.get('/admin/redemption-codes', { params })
}

export function revokeRedemptionCode(id) {
  return request.post(`/admin/redemption-codes/${id}/revoke`)
}

export function getUsageSummary(params) {
  return request.get('/admin/usage/summary', { params })
}

export function getUsageLogs(params) {
  return request.get('/admin/usage/logs', { params })
}

export function listOrders(params) {
  return request.get('/admin/orders', { params })
}

export function listAuditLogs(params) {
  return request.get('/admin/audit-logs', { params })
}

export function listProducts() {
  return request.get('/admin/products')
}

export function createProduct(body) {
  return request.post('/admin/products', body)
}

export function updateProduct(productId, body) {
  return request.put(`/admin/products/${productId}`, body)
}

export function setProductEnabled(productId, enabled) {
  return request.post(`/admin/products/${productId}/enabled`, null, { params: { enabled } })
}

export function searchLedger(params) {
  return request.get('/admin/ledger', { params })
}
