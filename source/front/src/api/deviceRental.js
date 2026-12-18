import request from './request'

// ============ 设备共享调配（设备科共享池） ============
// 临床申请 → 审批 → 设备科发放（IoT 泵同时绑定患者）→ 归还 → 设备科验收。

export function deviceRentalCatalog(keyword) {
  return request.get('/iot/deviceRental/catalog', { params: { keyword } })
}

export function deviceRentalListPage(data) {
  return request.post('/iot/deviceRental/listPage', data)
}

export function deviceRentalDetail(id) {
  return request.get('/iot/deviceRental/getDetailById', { params: { id } })
}

export function deviceRentalCreate(data) {
  return request.post('/iot/deviceRental/create', data)
}

// 审批改走工作流引擎（统一待办处理），页面只保留待审批单的补发入口
export function deviceRentalResubmitApproval(id) {
  return request.post('/iot/deviceRental/resubmitApproval', null, {params: {id}})
}

export function deviceRentalIssue(data) {
  return request.post('/iot/deviceRental/issue', data)
}

export function deviceRentalReturn(data) {
  return request.post('/iot/deviceRental/return', data)
}

// 护士在医嘱执行页看患者身上还挂着哪些泵（只取使用中），归还入口用
export function deviceRentalInUseByAdmission(admissionId) {
  return request.get('/iot/deviceRental/listInUseByAdmission', { params: { admissionId } })
}

export function deviceRentalAccept(data) {
  return request.post('/iot/deviceRental/accept', data)
}
