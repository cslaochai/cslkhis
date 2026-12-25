import request from './request'

// ==================== 慢病建档/认定（菜单 2051，sql/165） ====================
// 建档即认定（confirmStatus=1）；作废是单向的 1→2，作废后长处方开方资格立即失效。
// 服务端才是唯一口径：同患者同慢病只允许一条有效档案、超 dumped 次数、who 认定的 —— 都不由前端判。

// 慢病档案分页
export function getChronicRecordList(params) {
    return request.post('/chronic/listPage', params)
}

// 患者有效慢病档案（已认定且未作废；长处方资格判定用，后端 /chronic/activeByPatient）
export function getChronicActiveByPatient(patientId) {
    return request.get('/chronic/activeByPatient', { params: { patientId } })
}

// 慢病建档（建档即认定）
export function upsertChronicRecord(data) {
    return request.post('/chronic/upsert', data)
}

// 慢病档案作废（单向：已认定 → 已取消）；reason 必填，落 cancel_reason 留痕
export function cancelChronicRecord(recordId, reason) {
    return request.post('/chronic/cancel', { recordId, reason })
}

// 慢病与长处方运营统计（档案侧 + 长处方侧，口径全在服务端SQL）
export function getChronicStatistics() {
    return request.get('/chronic/statistics')
}

// 慢病档案复审：评估四项 + 结论（1-续期 2-终止长处方 3-作废档案），结论联动在服务端同一事务完成
export function reviewChronicRecord(data) {
    return request.post('/chronic/review', data)
}

// 某档案历次复审明细（只读，按复审时间倒序）
export function getChronicReviewList(recordId) {
    return request.get('/chronic/reviewList', { params: { recordId } })
}

// 当前登录人的认定资格自检（职称是否达主治及以上、本科室诊疗科目与常规病种）
// 只读；服务端 upsert/review 仍各自复核，前端结果不构成授权
export function getEnrollQualification() {
    return request.get('/chronic/enrollQualification')
}

// 长期处方适用病种（98 种，启用项）：建档病种下拉的唯一来源，value 用 primaryCode
export function getLongRxDiseaseSelectList() {
    return request.get('/chronic/diseaseSelectList')
}

// 长期处方适用病种全量目录（含停用）：只读查阅
export function getLongRxDiseaseCatalog() {
    return request.get('/chronic/diseaseCatalog')
}

// 终止长期处方（湘卫医发〔2024〕1 号第二十二条）：停该档案病种的长处方资格，档案与随访不废
export function terminateLongRx(recordId, reason) {
    return request.post('/chronic/terminateLongRx', { recordId, reason })
}
