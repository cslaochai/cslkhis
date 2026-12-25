import request from './request'

// ========== G21 医疗技术临床应用授权（手术分级授权台账，sql/155） ==========

// 授权台账分页（employeeName/employeeId/authCategory/techLevel/authStatus/authType/onlyEffective）
export function getTechAuthListPage(data) {
  return request.post('/system/techAuth/listPage', data)
}

// 当前登录人的三类授权
export function getMyTechAuth() {
  return request.get('/system/techAuth/mine')
}

// 登记 / 修改授权（id 为空即新增；已生效的记录后端拒改字段）
export function techAuthUpsert(data) {
  return request.post('/system/techAuth/techAuthUpsert', data)
}

// 审批（approved=false 即驳回）
export function approveTechAuth(data) {
  return request.post('/system/techAuth/approve', data)
}

// 收回（原因必填）
export function revokeTechAuth(data) {
  return request.post('/system/techAuth/revoke', data)
}

// 删除（仅待审批/已驳回，物理删）
export function deleteTechAuth(id) {
  return request.delete('/system/techAuth/deleteById', { params: { id } })
}

// ========== 急诊越权登记 ==========

export function getTechAuthOverrideListPage(data) {
  return request.post('/system/techAuth/overrideListPage', data)
}

// 上级确认（自己那条后端会拒）
export function confirmTechAuthOverride(data) {
  return request.post('/system/techAuth/overrideConfirm', data)
}

// ========== 存量治理 ==========

// 存量三、四级手术授权回填术式明细（按本科室可开展且不超上限的目录术式铺基线；dryRun 只试算）
export function backfillTechAuthItemScope(data) {
  return request.post('/system/techAuth/backfillItemScope', data || {})
}
