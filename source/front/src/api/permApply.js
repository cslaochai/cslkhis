import request from './request'

// ========== 权限申请（临时授权） ==========

// 分页：scope=ALL/PENDING/MINE/EXPIRING
export function getPermApplyListPage(params) {
  return request.post('/system/permApply/listPage', params)
}

// 申请单详情
export function getPermApplyDetail(id) {
  return request.get('/system/permApply/getDetailById', {params: {id}})
}

// 员工候选（按申请人科室收口）
export function getPermApplyEmployeeList(keyword) {
  return request.get('/system/permApply/employeeSelectList', {params: {keyword}})
}

// 提交申请
export function submitPermApply(data) {
  return request.post('/system/permApply/upsert', data)
}

// 审批：pass=true 通过，false 驳回
export function approvePermApply(data) {
  return request.post('/system/permApply/approve', data)
}

// 撤销（待审批）或提前回收（已生效）
export function revokePermApply(id) {
  return request.post('/system/permApply/revoke', null, {params: {id}})
}

// 立即回收已到期（与定时任务同一逻辑）
export function scanExpiredPermApply() {
  return request.post('/system/permApply/expireScan')
}