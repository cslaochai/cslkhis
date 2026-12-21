import request from './request'

// ==================== 住院账务（日清单 / 住院结算） ====================
// 两条必须记住的口径：
// 1. 本系统不设住院预交金：住院期间不预存，出院结算出账单后在收费台或床旁结算直接缴费。
// 2. **日清单的当日小计与合计都由后端算**：前端不要累加一遍（会漏掉红冲负行），
//    也不要自己按日期分组（口径要和记账行一致，后端是唯一口径）。

export function getDailyBill(params) {
    return request.get('/charge/inpatient/account/dailyBill', {params})
}

export function getSettlementPreview(params) {
    return request.get('/charge/inpatient/account/settlement/preview', {params})
}

export function settleInpatient(data) {
    return request.post('/charge/inpatient/account/settlement/settle', data)
}

export function getSettlementDetail(admissionId) {
    return request.get('/charge/inpatient/account/settlement/detail', {params: {admissionId}})
}

// 账务概览（已发生费用 / 是否欠费 / 结算状态）。注意：欠费只提示不阻断，
// 这个接口不参与任何业务拦截，唯一的拦截在办理出院时。
export function getAccountSummary(admissionId) {
    return request.get('/charge/inpatient/account/summary', {params: {admissionId}})
}

// ============ G20：欠费管控 ============
// 597 起阈值存 sys_config 的 charge.arrears.*（参数设置 → 收费 / 欠费），这里读写的是同一组参数

// 读管控策略（单行）
export function getArrearsPolicy() {
    return request.get('/charge/inpatient/arrears/policy')
}

// 更新管控策略
export function upsertArrearsPolicy(data) {
    return request.post('/charge/inpatient/arrears/policyUpsert', data)
}

// 在院欠费患者榜（按欠费额倒序）
export function getArrearsBoard(data) {
    return request.post('/charge/inpatient/arrears/board', data)
}

// ============ 599：欠费处置申请（挂账 / 疾病应急救助基金 / 院内减免） ============
// 审批不在本页：提交即进「统一待办」，医务科 → 财务科两级签完，
// 财务科回到欠费管控页执行「核销落账」，核销额才从欠费口径扣减。

export function getArrearsDisposalPage(data) {
    return request.post('/charge/inpatient/arrears/disposal/listPage', data)
}

export function getArrearsDisposalDetail(id) {
    return request.get('/charge/inpatient/arrears/disposal/getDetailById', {params: {id}})
}

export function upsertArrearsDisposal(data) {
    return request.post('/charge/inpatient/arrears/disposal/upsert', data)
}

export function writeOffArrearsDisposal(id) {
    return request.post('/charge/inpatient/arrears/disposal/writeOff', null, {params: {id}})
}

export function discardArrearsDisposal(data) {
    return request.post('/charge/inpatient/arrears/disposal/discard', data)
}