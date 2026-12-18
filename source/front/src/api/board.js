import request from './request';

/**
 * 墙屏只读数据
 *
 * 与 /queue、/emergency 业务端点同一份 service 出参，区别只在准入：
 * 业务端点按「谁能操作叫号/接诊」收，墙屏按「登录即可看」收。
 * 墙屏页面不得调用业务端点，否则换一个公共账号登录就整屏空白。
 */

export function getBoardOpdStats(params) {
  return request.get('/board/opd/stats', {params});
}

export function getBoardOpdList(params) {
  return request.get('/board/opd/list', {params});
}

export function getBoardEmergencyStats() {
  return request.get('/board/emergency/stats');
}

export function getBoardEmergencyList(params) {
  return request.post('/board/emergency/list', params);
}

/** 病区患者监护（墙屏/顶栏大屏）：全院床位图，不按岗位科室收口；业务页仍用 getBedMap */
export function getBoardWardBedMap(params) {
  return request.get('/board/ward/bedMap', {params});
}
