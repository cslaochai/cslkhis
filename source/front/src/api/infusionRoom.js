import request from './request'

/**
 * 门诊输液室（M10）。
 * 主链路：医生开静滴处方 → 缴费 → 输液站「待接单」签到 → 皮试（≥15 分钟）→ 开始（滴速）
 * → 巡视 → 结束（记静脉输液费）。
 * 手工补录（admit）只留给自带药/外院带药这类无处方场景。
 */

/** 待接单队列（已缴费静滴处方，按 处方+组合组 聚合成瓶） */
export function listPendingInfusion(params) {
  return request({ url: '/medicaltech/infusionRoom/pendingList', method: 'get', params })
}

/** 签到接单（选处方 + 可选座位） */
export function signInInfusion(data) {
  return request({ url: '/medicaltech/infusionRoom/signIn', method: 'post', data })
}

/** 给已签到未占座的患者分配座位 */
export function assignInfusionSeat(data) {
  return request({ url: '/medicaltech/infusionRoom/assignSeat', method: 'post', data })
}

/** 今日看板（座位图 + 各状态计数） */
export function getInfusionBoard() {
  return request({ url: '/medicaltech/infusionRoom/board', method: 'get' })
}

/** 座位新增/修改（占用中不可改） */
export function upsertInfusionSeat(data) {
  return request({ url: '/medicaltech/infusionRoom/seatUpsert', method: 'post', data })
}

/** 手工补录（无处方场景：自带药/外院带药；有处方请走 signIn） */
export function admitInfusion(data) {
  return request({ url: '/medicaltech/infusionRoom/admit', method: 'post', data })
}

/** 打皮试 */
export function createSkinTest(data) {
  return request({ url: '/medicaltech/infusionRoom/skinTest', method: 'post', data })
}

/** 皮试判读（阳性自动取消输液单并释放座位） */
export function judgeSkinTest(data) {
  return request({ url: '/medicaltech/infusionRoom/skinTestResult', method: 'post', data })
}

/** 开始输注（待输注 + 皮试阴性；记录起始滴速） */
export function startInfusion(data) {
  return request({ url: '/medicaltech/infusionRoom/start', method: 'post', data })
}

/** 巡视（输液中；滴速/余量/备注） */
export function roundInfusion(data) {
  return request({ url: '/medicaltech/infusionRoom/round', method: 'post', data })
}

/** 结束输注（adverseFlag=1 时描述必填；释放座位） */
export function finishInfusion(data) {
  return request({ url: '/medicaltech/infusionRoom/finish', method: 'post', data })
}

/** 取消（非终态；必填原因；释放座位） */
export function cancelInfusion(data) {
  return request({ url: '/medicaltech/infusionRoom/cancel', method: 'post', data })
}

/** 今日输液单分页 */
export function listInfusionPage(data) {
  return request({ url: '/medicaltech/infusionRoom/listPage', method: 'post', data })
}

/** 某输液单的巡视记录（时间升序） */
export function listInfusionRounds(infusionId) {
  return request({ url: '/medicaltech/infusionRoom/rounds', method: 'get', params: { infusionId } })
}
