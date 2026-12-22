import request from './request'

export function getEmergencyList(params) {
  return request.post('/emergency/list', params)
}

/** 在科看板：候诊/诊治中/留观，全量不分页（分诊台实时墙，不能用分页数据渲染） */
export function getEmergencyBoard() {
  return request.get('/emergency/board')
}

/** 待分诊：今日已挂急诊号、还没定级的人（先挂号后分诊，分诊台的第一屏） */
export function getEmergencyPendingTriage() {
  return request.get('/emergency/pendingTriage')
}

export function registerEmergency(data) {
  return request.post('/emergency/register', data)
}

/** extra：转留观时传 { observationWardId, observationBedId }，其余状态不传 */
export function updateEmergencyStatus(id, status, extra = {}) {
  return request.post('/emergency/updateStatus', { id, status, ...extra })
}

/** 急诊转住院：真实入院登记（入院途径=急诊），返回入院ID（字符串，防雪花精度丢失） */
export function admitEmergency(data) {
  return request.post('/emergency/admit', data)
}

/** 病区下拉（转住院选入院病区；留观在结果里筛「急诊」前缀病区） */
export function getEmergencyWardSelectList() {
  return request.get('/emergency/wardSelectList')
}

/** 床位下拉：wardId 必填，bedStatus=1 只要空闲床 */
export function getEmergencyBedSelectList(params) {
  return request.get('/emergency/bedSelectList', { params })
}

export function getEmergencyStats() {
  return request.get('/emergency/stats')
}

/** 此刻在岗的值班医生（登记表单；与后端登记自动派单同一条判定） */
export function getEmergencyDutySelectList(deptId) {
  return request.get('/emergency/dutySelectList', { params: { deptId } })
}

/** 待交班清单：本科室未闭环中「无人指派」+「挂我名下」的行；deptWide=true 取全科（班次交班用） */
export function getEmergencyHandoverPendingList(deptId, deptWide) {
  return request.get('/emergency/handoverPendingList', { params: { deptId, deptWide } })
}

/** 交班本次口径：班次交班/班内过户、依据哪一班、接班人候选、降级原因 */
export function getEmergencyHandoverSubmitContext(deptId) {
  return request.get('/emergency/handoverSubmitContext', { params: { deptId } })
}

/** 班次交接对账：近 N 天该有班次交班单而没有的班次 */
export function getEmergencyHandoverMissedList(days, deptId) {
  return request.get('/emergency/handoverMissedList', { params: { days, deptId } })
}

/** 提交交班：items 必须逐条点名覆盖清单，漏一条后端整体拒绝 */
export function saveEmergencyHandover(data) {
  return request.post('/emergency/handoverSave', data)
}

export function getEmergencyHandoverListPage(params) {
  return request.post('/emergency/handoverListPage', params)
}

/** 交班单详情（抬头 + 逐条明细凭证） */
export function getEmergencyHandoverDetail(id) {
  return request.get('/emergency/handoverGetDetailById', { params: { id } })
}

/** MEWS 实时算分（只算不存；入库存的分以登记/复评时服务端重算为准） */
export function getEmergencyMewsScore(data) {
  return request.post('/emergency/mewsScore', data)
}

/** 分诊复评：候诊中再次评估分级（只升不降，留痕，上调即通知医生） */
export function reevaluateEmergency(data) {
  return request.post('/emergency/reevaluate', data)
}

/** 复评流水（按急诊记录，时间正序） */
export function getEmergencyReevalList(emergencyId) {
  return request.get('/emergency/reevalList', { params: { emergencyId } })
}

/** 医生站一键设置绿色通道（胸痛中心/卒中中心/创伤中心/无） */
export function updateEmergencyGreenChannel(data) {
  return request.post('/emergency/updateGreenChannel', data)
}
