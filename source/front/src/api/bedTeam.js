import request from './request'

// ==================== 病区医护包床配置（床位 → 医疗组 / 责任护士） ====================
// 约定：查询一律 GET，写操作一律 POST/DELETE；所有雪花 ID 按字符串传，前端不做 Number()。

// ---------------- 医疗组 ----------------

export function getMedGroupListPage(params) {
    return request.get('/patient/bedCenter/team/group/listPage', {params})
}

export function getMedGroupDetail(id) {
    return request.get('/patient/bedCenter/team/group/getDetailById', {params: {id}})
}

// 新增/修改（同一次提交整体替换包干床位；bedIds 不传=不动包床，空数组=清空）
export function upsertMedGroup(data) {
    return request.post('/patient/bedCenter/team/group/upsert', data)
}

export function deleteMedGroup(id) {
    return request.delete('/patient/bedCenter/team/group/deleteById', {params: {id}})
}

// ---------------- 床位对照与责任护士 ----------------

// 病区包床对照（每行一张床，带医疗组与三套责任护士）
export function getBedTeamRows(params) {
    return request.get('/patient/bedCenter/team/rows', {params})
}

// 某张床的默认医护（医疗组主诊 + 责任护士）：入院选完床自动带出入院医生
export function getBedTeamDefault(bedId) {
    return request.get('/patient/bedCenter/team/default', {params: {bedId}})
}

// 给若干床位指定责任护士（同一班次）
export function upsertNurseBed(data) {
    return request.post('/patient/bedCenter/team/nurse/upsert', data)
}

// 解除某张床某个班次的责任护士
export function deleteNurseBed(params) {
    return request.delete('/patient/bedCenter/team/nurse/delete', {params})
}