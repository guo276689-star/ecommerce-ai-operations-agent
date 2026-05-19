import axios from 'axios'

export async function downloadReportPdf(reportId) {
  const token = localStorage.getItem('token')
  const res = await axios.get('/api/report/export/pdf', {
    params: { reportId },
    responseType: 'blob',
    headers: token ? { Authorization: `Bearer ${token}` } : {}
  })

  const blob = new Blob([res.data], { type: 'application/pdf' })
  const url = window.URL.createObjectURL(blob)
  const a = document.createElement('a')
  const date = new Date().toISOString().slice(0, 10)
  a.href = url
  a.download = `运营日报_${date}.pdf`
  document.body.appendChild(a)
  a.click()
  a.remove()
  window.URL.revokeObjectURL(url)
}
