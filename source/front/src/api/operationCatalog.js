import request from './request'

// ========== 手术分级管理目录（术式级别唯一口径，sql/656） ==========

// 目录台账分页（itemCode/itemName/operationLevel/deptId/isLimitedTech/status）
export function getOperationCatalogListPage(data) {
  return request.post('/system/operationCatalog/listPage', data)
}

// 目录选择列表：技术授权「术式明细」多选下拉用，按类别/级别上限/科室收口
export function getOperationCatalogSelectList(params) {
  return request.get('/system/operationCatalog/selectList', { params })
}

// 目录详情
export function getOperationCatalogDetail(id) {
  return request.get('/system/operationCatalog/getById', { params: { id } })
}

// 新增 / 修改条目（编码建后不许改）
export function operationCatalogUpsert(data) {
  return request.post('/system/operationCatalog/upsert', data)
}

// 启用 / 停用（停用后不许开单、不再纳入新授权）
export function changeOperationCatalogStatus(id, status) {
  return request.post('/system/operationCatalog/changeStatus', null, { params: { id, status } })
}
