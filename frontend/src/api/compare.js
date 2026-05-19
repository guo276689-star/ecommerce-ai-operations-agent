import request from './request'

export function getCompareReadiness(ownShopId) {
  return request.get('/compare/readiness', { params: { ownShopId } })
}

export function uploadCompetitorCsv(shopId, file) {
  const form = new FormData()
  form.append('file', file)
  form.append('shopId', String(shopId))
  return request.post('/compare/upload', form)
}

export function runCompare(ownShopId, competitorShopId) {
  return request.post('/compare/run', { ownShopId, competitorShopId })
}

export function runCompareReport(ownShopId, competitorShopId) {
  return request.post('/compare/report', { ownShopId, competitorShopId })
}

export function compareAgentQuery(ownShopId, competitorShopId, question) {
  return request.post('/compare/agent-query', { ownShopId, competitorShopId, question })
}
