import request from './request'

// ============ 设备后勤（G22）：设备档案建档/维保/计量 ============
// 台账落 sys_equipment：设备管理页可新增/编辑/停用，维保登记回写档案最近维保日期。
// 8-物流设备（机器人）的设备编码同时是物联网接入编号，保存时后端同步接入台账。

// 设备台账分页
export function equipmentListPage(data) {
  return request.post('/equipment/equipment/listPage', data)
}

// 设备详情（含最近维保/计量记录）
export function getEquipmentDetail(equipmentId) {
  return request.get('/equipment/equipment/getDetailById', { params: { equipmentId } })
}

// 维保登记
export function maintainCreate(data) {
  return request.post('/equipment/maintain/create', data)
}

// 维保记录删除（录错可删）
export function maintainDelete(id) {
  return request.delete('/equipment/maintain/deleteById', { params: { id } })
}

// 计量登记
export function meteringCreate(data) {
  return request.post('/equipment/metering/create', data)
}

// 计量记录删除（录错可删）
export function meteringDelete(id) {
  return request.delete('/equipment/metering/deleteById', { params: { id } })
}

// 维护设备是否进入共享池
export function updateEquipmentRentable(data) {
  return request.post('/equipment/equipment/updateRentable', data)
}

// 设备建档/修改：同一接口，id 为空走新增
export function equipmentUpsert(data) {
  return request.post('/equipment/equipment/equipmentUpsert', data)
}

// 设备状态变更（停用/启用/维修中/报废）
export function updateEquipmentStatus(data) {
  return request.post('/equipment/equipment/updateStatus', data)
}

// ============ 维保计划与派工单（设备科 PM：计划 → 派工 → 完工）============
// 计划按年度排（周期按设备类别定），派工单是对计划的执行分派，完工才生成维保记录。

// 维保计划分页
export function maintainPlanListPage(data) {
  return request.post('/equipment/maintain/plan/listPage', data)
}

// 生成年度维保计划
export function maintainPlanGenerate(data) {
  return request.post('/equipment/maintain/plan/generate', data)
}

// 取消维保计划
export function maintainPlanCancel(data) {
  return request.post('/equipment/maintain/plan/cancel', data)
}

// 派工单分页
export function maintainOrderListPage(data) {
  return request.post('/equipment/maintain/order/listPage', data)
}

// 批量派工（计划转派工单）
export function maintainOrderAssign(data) {
  return request.post('/equipment/maintain/order/assign', data)
}

// 完工登记
export function maintainOrderFinish(data) {
  return request.post('/equipment/maintain/order/finish', data)
}

// 作废派工单
export function maintainOrderVoid(data) {
  return request.post('/equipment/maintain/order/void', data)
}
