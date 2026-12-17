import request from './request'

/**
 * 药品采购链 API
 * 供应商 → 采购订单（含明细/审批）→ 入库单（审核/入库/取消）
 *
 * 语义提醒：采购订单的「生成入库单」不动库存；动库存的是入库单的「入库」（/drugInbound/stockIn）。
 */

// ========== 供应商 ==========

/** 分页查询供应商 */
export function getSupplierList(params) {
  return request.post('/supplier/listPage', params)
}

/**
 * 供应商下拉（只含启用中的）
 * @param supplierType 经营范围过滤：1-药品 2-器械设备 3-耗材 4-后勤物资；不传=全部
 */
export function getSupplierSelectList(supplierType) {
  return request.post('/supplier/selectList', null, {params: supplierType ? {supplierType} : {}})
}

/** 新增/修改供应商 */
export function upsertSupplier(data) {
  return request.post('/supplier/upsert', data)
}

/** 删除供应商（被采购订单引用会被拒） */
export function deleteSupplier(supplierId) {
  return request.delete('/supplier/deleteById', { params: { supplierId } })
}

// ========== 采购订单 ==========

/** 分页查询采购订单 */
export function getPurchaseOrderList(params) {
  return request.post('/purchase/listPage', params)
}

/** 采购订单详情（含明细） */
export function getPurchaseOrderDetail(orderId) {
  return request.get('/purchase/getDetailById', { params: { orderId } })
}

/** 新增/修改采购订单（含明细；金额服务端重算） */
export function upsertPurchaseOrder(data) {
  return request.post('/purchase/upsert', data)
}

/** 新增/修改设备采购订单（含设备明细；设备按台采购） */
export function upsertEquipmentPurchaseOrder(data) {
  return request.post('/purchase/equipmentUpsert', data)
}

/** 设备验收：按序列号逐台建设备台账（一台一行） */
export function acceptEquipment(data) {
  return request.post('/purchase/acceptEquipment', data)
}

/** 由采购订单生成入库单（不动库存） */
export function generateInbound(orderId) {
  return request.post('/purchase/generateInbound', { orderId })
}

/** 删除采购订单（已生成未取消入库单/已入库会被拒） */
export function deletePurchaseOrder(orderId) {
  return request.delete('/purchase/deleteById', { params: { orderId } })
}

/** 重新提交审批：给「待审批但统一待办里没有任务」的单据补发起一轮流程 */
export function resubmitPurchaseApproval(orderId) {
  return request.post('/purchase/resubmitApproval', null, { params: { orderId } })
}

// ========== 入库单 ==========

/** 分页查询入库单 */
export function getInboundList(params) {
  return request.post('/drugInbound/listPage', params)
}

/** 入库单详情（含明细） */
export function getInboundDetail(inboundId) {
  return request.get('/drugInbound/getDetailById', { params: { inboundId } })
}

/** 重新提交审批：被审批驳回的入库单置回待审核并重开一轮流程 */
export function resubmitInboundApproval(inboundId) {
  return request.post('/drugInbound/resubmitApproval', null, { params: { inboundId } })
}

/** 入库（已审核 → 已入库；按明细建/加药品批次并写库存流水） */
export function stockInInbound(inboundId) {
  return request.post('/drugInbound/stockIn', { inboundId })
}

/** 取消入库单（待审核/已审核 → 已取消；取消原因必填） */
export function cancelInbound(data) {
  return request.post('/drugInbound/cancel', data)
}

/** 删除入库单（已入库不可删） */
export function deleteInbound(inboundId) {
  return request.delete('/drugInbound/deleteById', { params: { inboundId } })
}
