import request from './request'

// 查询公卫上报列表
export function getPublicHealthList(params) {
  return request.post('/charge/publicHealth/listPage', params)
}

// 提交上报
export function submitPublicHealth(data) {
  return request.post('/charge/publicHealth/submitReport', data)
}

// 审核上报
export function auditPublicHealth(id, params) {
  return request.post('/charge/publicHealth/auditReport', { id, ...params })
}

// 报文预览：分段字段 + 缺失项，供人工带到公卫/疾控系统照抄（只读，不改状态）
export function getPublicHealthPreview(id) {
  return request.get('/charge/publicHealth/preview', { params: { id } })
}
