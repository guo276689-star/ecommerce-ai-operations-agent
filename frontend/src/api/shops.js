import request from './request'

export function listShops(type) {
  return request.get('/shops', { params: type ? { type } : {} })
}

export function createShop(data) {
  return request.post('/shops', data)
}

export function createCompetitorShopWithCsv(name, platform, note, file) {
  const form = new FormData()
  form.append('name', name)
  if (platform) form.append('platform', platform)
  if (note) form.append('note', note)
  form.append('file', file)
  return request.post('/shops/competitor', form)
}

export function updateShop(id, data) {
  return request.put(`/shops/${id}`, data)
}

export function deleteShop(id) {
  return request.delete(`/shops/${id}`)
}
