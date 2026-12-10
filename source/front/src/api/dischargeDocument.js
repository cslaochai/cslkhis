import request from './request'

// ==================== 出院文书（证明 / 交接 / 打印台账） ====================
// 口径：
// 1. ID 一律字符串（雪花ID），不要 Number()。
// 2. 开证即留痕：病人信息按开证时点快照，之后改档不动已开证明，只能作废重开。
// 3. 打印走服务端台账（sys_print_record），第 2 次起必须填补打原因，先落台账再出纸。

export function issueDischargeCertificate(data) {
    return request.post('/patient/dischargeCertificate/issue', data)
}

export function listDischargeCertificates(admissionId) {
    return request.get('/patient/dischargeCertificate/selectList', {params: {admissionId}})
}

export function getDischargeCertificateDetail(id) {
    return request.get('/patient/dischargeCertificate/getDetailById', {params: {id}})
}

export function voidDischargeCertificate(data) {
    return request.post('/patient/dischargeCertificate/void', data)
}

// 打印证明：返回带 printNo / printCount 的最新对象
export function printDischargeCertificate(data) {
    return request.post('/patient/dischargeCertificate/print', data)
}

export function saveDischargeHandover(data) {
    return request.post('/patient/dischargeHandover/save', data)
}

export function getDischargeHandover(admissionId) {
    return request.get('/patient/dischargeHandover/getByAdmission', {params: {admissionId}})
}

// ==================== 出院评估（国家服务标准要求，签名后出院才放行） ====================
export function getLatestDischargeAssessment(admissionId) {
    return request.get('/patient/inpatient/discharge/assessment/latest', {params: {admissionId}})
}

export function draftDischargeAssessment(admissionId) {
    return request.post('/patient/inpatient/discharge/assessment/draft', null, {params: {admissionId}})
}

export function saveDischargeAssessment(data) {
    return request.post('/patient/inpatient/discharge/assessment/save', data)
}