import request from './request'

// ==================== 入出院管理（入出院闭环 + 病案首页） ====================
// 约定：查询一律 GET（与后端 @GetMapping 对齐），写操作一律 POST。
// 注意 admit 返回的入院ID是字符串：雪花ID 超过 JS 的 Number 安全整数范围，
// 后端已按字符串出参，前端不要再 Number() 转换，否则会静默丢精度。

// 住院列表分页（admitStatus：0-已出院 1-在院）
export function getInpatientListPage(params) {
    return request.get('/patient/inpatient/listPage', {params})
}

// 本科室住院列表分页（医生站/护士站左栏）：科室由后端按登录态强制过滤，前端不传 deptId
export function getMyDeptInpatientListPage(params) {
    return request.get('/patient/inpatient/listMyDeptPage', {params})
}

// 住院详情（入院信息 + 病案首页 + 诊断明细 + 手术明细）
export function getInpatientDetail(admissionId) {
    return request.get('/patient/inpatient/detail', {params: {admissionId}})
}

// 出院打印附加数据：主管医生签名笔迹 + 本次住院已发布检查/检验报告
export function getDischargePrintMeta(admissionId) {
    return request.get('/patient/inpatient/discharge/printMeta', {params: {admissionId}})
}

// 出院文书归档：打印时把整页 HTML 落成 PDF，按住院号分目录留存
export function archiveDischargeDoc(data) {
    return request.post('/patient/inpatient/discharge/archive', data)
}

// 住院统计卡片
export function getInpatientStats() {
    return request.get('/patient/inpatient/stats')
}

// 病区列表（床位数为 sys_bed 实时统计值）
export function getInpatientWardList() {
    return request.get('/patient/inpatient/ward/list')
}

// 床位列表（bedStatus：0-维修 1-空闲 2-占用 3-锁定）
export function getInpatientBedList(params) {
    return request.get('/patient/inpatient/bed/list', {params})
}

// 病区床位图：一床一卡（含空床），科室边界由后端按登录岗位收口，前端传的 deptId 越权会被拒
export function getBedMap(params) {
    return request.get('/patient/inpatient/bedMap', {params})
}

// 入院登记（分床并占用床位），返回入院ID字符串
export function admitInpatient(data) {
    return request.post('/patient/inpatient/admit', data)
}

// 换床（限同一科室内部）
// config 用于跨医疗组二次确认：第一次带 {silent:true} 拿到业务码 409 与差异说明，
// 操作员同意后再带 changeTeam=true 重发同一体（全局提示会与确认弹框重复，故静默）
export function transferInpatientBed(data, config) {
    return request.post('/patient/inpatient/transfer', data, config)
}

// 出院办理（释放床位并回写病案首页）
export function dischargeInpatient(data) {
    return request.post('/patient/inpatient/discharge', data)
}

// 补办医保入院登记（在院且无就医登记号时重跑 2401 回填登记号）
export function reAdmitInsurance(admissionId) {
    return request.post('/patient/inpatient/insurance/register', null, {params: {admissionId}})
}

// 保存病案首页（诊断/手术明细整表替换）
export function saveInpatientSummary(data) {
    return request.post('/patient/inpatient/summary/save', data)
}

// ==================== 主管医生管床关系（biz_attending_relation） ====================

// 管床关系列表（status 不传=只看有效；传 0=看已结束历史交接）
export function getAttendingList(params) {
    return request.get('/patient/inpatient/attending/list', { params })
}

// 建立/转交管床关系（主管/主诊组长/协作；唯一负责关系自动让旧记录失效留痕）
export function bindAttending(data) {
    return request.post('/patient/inpatient/attending/bind', data)
}

// 结束管床关系（置失效留痕）
export function endAttending(id) {
    return request.post('/patient/inpatient/attending/end', null, { params: { id } })
}

// 删除误建管床关系（物理删）
export function deleteAttending(id) {
    return request.delete('/patient/inpatient/attending/delete', { params: { id } })
}

// ==================== 责任护士关系（biz_charge_nurse_relation） ====================

// 责任护士关系列表（status 不传=只看有效；传 0=看历史交接）
export function getChargeNurseList(params) {
    return request.get('/patient/inpatient/nurse/list', { params })
}

// 建立/转交责任护士（一次住院一名有效主责，旧记录自动失效留痕）
export function bindChargeNurse(data) {
    return request.post('/patient/inpatient/nurse/bind', data)
}

// 结束责任护士关系（置失效留痕）
export function endChargeNurse(id) {
    return request.post('/patient/inpatient/nurse/end', null, { params: { id } })
}

// 删除误建责任护士关系（物理删）
export function deleteChargeNurse(id) {
    return request.delete('/patient/inpatient/nurse/delete', { params: { id } })
}

// 住院腕带打印明细（姓名/性别年龄/住院号/科室床号/血型/过敏史 + 已打印次数）
export function getWristband(admissionId) {
    return request.get('/patient/inpatient/wristband/getDetailById', { params: { admissionId } })
}

// 打印住院腕带（写 sys_print_record 台账，第 2 次起必须填补打原因）
export function printWristband(data) {
    return request.post('/patient/inpatient/wristband/print', data)
}
