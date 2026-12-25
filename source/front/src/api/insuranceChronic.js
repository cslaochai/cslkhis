import request from './request'

// ==================== 门诊慢特病病种目录（菜单 1011，sql/163） ====================

// 病种目录分页
export function getChronicCatalogList(params) {
    return request.get('/charge/ybChronic/catalogListPage', {params})
}

// 启用中的病种目录（备案表单下拉）
export function getChronicCatalogSelectList() {
    return request.get('/charge/ybChronic/catalogSelectList')
}

// 病种目录新增/修改（编码唯一，只启停不删）
export function upsertChronicCatalog(data) {
    return request.post('/charge/ybChronic/catalogUpsert', data)
}

// 医生提交慢特病待遇申请
export function submitDoctorChronicApply(data) {
    return request.post('/charge/ybChronic/doctorApplySubmit', data)
}

// 医保窗口受理外部纸质申请
export function acceptWindowChronicApply(data) {
    return request.post('/charge/ybChronic/windowAccept', data)
}

// 我的慢特病申请
export function getMyChronicApplyList(params) {
    return request.get('/charge/ybChronic/applyMyPage', {params})
}

// 医保审核通过
export function approveChronicApply(data) {
    return request.post('/charge/ybChronic/applyApprove', data)
}

// 医保驳回申请
export function rejectChronicApply(data) {
    return request.post('/charge/ybChronic/applyReject', data)
}

// 病种目录启停
export function changeChronicCatalogStatus(id, status) {
    return request.post('/charge/ybChronic/changeCatalogStatus', null, {params: {id, status}})
}

// ==================== 慢特病医保备案（菜单 1011，sql/188 更名） ====================

// 备案台账分页（展示态含「已过期」）
export function getChronicRegList(params) {
    return request.get('/charge/ybChronic/regListPage', {params})
}

// 备案详情
export function getChronicRegDetail(id) {
    return request.get('/charge/ybChronic/regGetById', {params: {id}})
}

// 备案汇总
export function getChronicRegSummary() {
    return request.get('/charge/ybChronic/regSummary')
}

// 兼容旧入口：直接维护有效待遇
export function upsertChronicReg(data) {
    return request.post('/charge/ybChronic/regUpsert', data)
}

// 终止有效待遇
export function cancelChronicReg(data) {
    return request.post('/charge/ybChronic/regCancel', data)
}

// 驳回备案
export function rejectChronicReg(data) {
    return request.post('/charge/ybChronic/regReject', data)
}
