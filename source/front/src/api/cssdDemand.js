import request from './request'

// ============ 器械包需求单（按台次带出的备包任务，689/690）============
// 状态机：0待配包 → 1已配包 → 2已发放 → 3已签收 → 4已回收；5已取消。
// 供应室按术式目录挂的默认器械包备包（配包 + 发放），手术间护士收到后签收；
// 包里装什么、怎么灭菌、哪台锅全在供应室侧，临床只报「这台手术、这个术式」。

// 需求单分页（供应室看待配包/已发放，手术间看本科室这台手术的包）
export function cssdDemandListPage(data) {
  return request.post('/cssd/demand/listPage', data)
}

// 某台手术的器械包清单（手术申请详情/我的台次用）
export function cssdDemandListByApply(applyId) {
  return request.get('/cssd/demand/listByApply', { params: { applyId } })
}

// 需求单详情
export function getCssdDemandDetail(id) {
  return request.get('/cssd/demand/getDetailById', { params: { id } })
}

// 配包（生成器械包实例并绑到这台手术）
export function cssdDemandPrep(data) {
  return request.post('/cssd/demand/prep', data)
}

// 发放至手术间
export function cssdDemandIssue(data) {
  return request.post('/cssd/demand/issue', data)
}

// 手术间签收
export function cssdDemandSign(id) {
  return request.post('/cssd/demand/sign', null, { params: { id } })
}
