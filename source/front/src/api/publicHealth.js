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

// 慢病应报候选：门诊病历里命中慢病口径、且尚未建过上报行的那一条（只读）
export function getPublicHealthCandidateList(params) {
  return request.post('/charge/publicHealth/listCandidate', params)
}

// 慢病候选批量转上报：按病历回查患者与诊断，生成「慢性病」类型的待审核上报行
export function batchSubmitPublicHealthCandidate(data) {
  return request.post('/charge/publicHealth/batchSubmitCandidate', data)
}
