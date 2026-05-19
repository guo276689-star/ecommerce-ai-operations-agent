import request from './request'

export function getProducts() {
  return request.get('/billing/products')
}

export function getWallet() {
  return request.get('/billing/wallet')
}

export function getLedger(page = 1, size = 20) {
  return request.get('/billing/ledger', { params: { page, size } })
}

export function createOrder(productId) {
  return request.post('/billing/orders', { productId })
}

export function getOrder(orderNo) {
  return request.get(`/billing/orders/${orderNo}`)
}

export function mockPay(orderNo) {
  return request.post(`/billing/orders/${orderNo}/mock-pay`)
}

export function getOrderHistory() {
  return request.get('/billing/orders/history')
}

export function redeemCode(code) {
  return request.post('/billing/redeem', { code })
}
