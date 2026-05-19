import request from './request'

export function getWorkbenchOverview(days = 7, shopId) {
  return request.get('/workbench/overview', {
    params: { days, shopId: shopId || undefined }
  })
}

export function getWorkbenchTrends(days = 7, metric = 'gmv', shopId) {
  return request.get('/workbench/trends', {
    params: { days, metric, shopId: shopId || undefined }
  })
}

export function getWorkbenchSignals(page = 1, size = 20) {
  return request.get('/workbench/signals', { params: { page, size } })
}

export function getWorkbenchNotifications(page = 1, size = 10) {
  return request.get('/workbench/notifications', { params: { page, size } })
}
