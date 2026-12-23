import request from './request'

/**
 * 住院患者请假离院备案（菜单 320 / 路由 /inpatient-leave，后端 his-patient /patient/inpatient/leave）
 *
 * 口径（视图层不再各写一套）：
 * 1. 状态机：1 待审批 → 2 已批准（医师电子签名锁定，biz_type=10）；1 → 5 已拒绝（必填理由）；1/2 → 6 已取消。
 *    流程止于审批备案，系统不记录实际离院与返回（无法观测，也不编造）。
 * 2. 审批的落款人 = 当前登录医师，后端强制，前端不传签名人；批准必须填医师意见（病情评估）。
 * 3. 动作可用性全部读后端 canApprove/canCancel/canPrint，前端不自判状态。
 * 4. ID 全是雪花 ID 字符串，不要 Number()。
 */

export function getLeaveListPage(params) {
  return request.post('/patient/inpatient/leave/listPage', params)
}

export function getLeaveById(id) {
  return request.get('/patient/inpatient/leave/getById', { params: { id } })
}

/** 开单底稿：按住院带出患者快照（服务端重查，不采信前端字符串） */
export function getLeaveBase(admissionId) {
  return request.get('/patient/inpatient/leave/base', { params: { admissionId } })
}

/** 在院患者候选（横幅数据源，含在途请假单张数与在途状态） */
export function getLeaveInpatients(params) {
  return request.get('/patient/inpatient/leave/inpatients', { params })
}

export function getLeaveStats() {
  return request.get('/patient/inpatient/leave/stats')
}

export function leaveUpsert(data) {
  return request.post('/patient/inpatient/leave/upsert', data)
}

/** 审批：allow=true 批准（医师意见必填，后端电子签名锁定）；allow=false 拒绝（理由必填） */
export function leaveApprove(data) {
  return request.post('/patient/inpatient/leave/approve', data)
}

/** 登记离院（已批准 → 已离院） */
export function leaveCheckOut(data) {
  return request.post('/patient/inpatient/leave/checkOut', data)
}

/** 登记回院（已离院 → 已返回） */
export function leaveCheckIn(data) {
  return request.post('/patient/inpatient/leave/checkIn', data)
}

export function leaveCancel(data) {
  return request.post('/patient/inpatient/leave/cancel', data)
}

export function leavePrint(data) {
  return request.post('/patient/inpatient/leave/print', data)
}
