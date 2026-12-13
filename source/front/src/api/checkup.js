import request from './request'

// ============ 体检管理（G23）：套餐 / 登记 / 结果 / 总检，1登记→2检查中→3完成→4出报告 ============

// 套餐保存（新增/更新，整单替换明细）
export function checkupPackageSave(data) {
  return request.post('/patient/checkup/package/save', data)
}

// 套餐分页
export function checkupPackageListPage(data) {
  return request.post('/patient/checkup/package/listPage', data)
}

// 套餐详情
export function getCheckupPackage(id) {
  return request.get('/patient/checkup/package/getDetailById', { params: { id } })
}

// 套餐停用
export function checkupPackageDisable(id) {
  return request.post('/patient/checkup/package/disable', null, { params: { id } })
}

// 套餐提交定价审核（草稿/驳回 → 待审核）
export function submitCheckupPackageReview(id) {
  return request.post('/patient/checkup/package/submitReview', null, { params: { id } })
}

// 套餐撤回审核（待审核 → 草稿，仅提交人本人）
export function withdrawCheckupPackageReview(id) {
  return request.post('/patient/checkup/package/withdrawReview', null, { params: { id } })
}

// 套餐审批通过（待审核 → 已生效）
export function approveCheckupPackage(data) {
  return request.post('/patient/checkup/package/approve', data)
}

// 套餐审批驳回（待审核 → 已驳回，意见必填）
export function rejectCheckupPackage(data) {
  return request.post('/patient/checkup/package/reject', data)
}

// 套餐项目目录（检验/检查/一般三段，套餐明细只能从这里选）
export function getCheckupItemOptions(params) {
  return request.get('/patient/checkup/package/selectItemList', { params })
}

// 体检登记（按套餐项目预生成结果空行）
export function checkupRecordCreate(data) {
  return request.post('/patient/checkup/record/create', data)
}

// 体检登记分页
export function checkupRecordListPage(data) {
  return request.post('/patient/checkup/record/listPage', data)
}

// 体检登记详情（含结果明细）
export function getCheckupRecord(recordId) {
  return request.get('/patient/checkup/record/getDetailById', { params: { recordId } })
}

// 开始体检（1→2）
export function checkupRecordStart(recordId) {
  return request.post('/patient/checkup/record/start', null, { params: { recordId } })
}

// 单项结果录入
export function checkupResultSave(data) {
  return request.post('/patient/checkup/result/save', data)
}

// 总检出报告（3→4）
export function checkupConclude(data) {
  return request.post('/patient/checkup/record/conclude', data)
}

// 删除登记（仅已登记可删）
export function checkupRecordDelete(recordId) {
  return request.post('/patient/checkup/record/deleteById', null, { params: { recordId } })
}

// 体检结果分页（只列已出报告的体检单，行上带项目数与异常/待查项数）
export function checkupReportListPage(data) {
  return request.post('/patient/checkup/report/listPage', data)
}

// 体检报告详情（只读，仅已出报告）
export function getCheckupReport(recordId) {
  return request.get('/patient/checkup/report/getDetailById', { params: { recordId } })
}
