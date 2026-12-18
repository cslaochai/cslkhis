import request from './request'

/**
 * 物联网监控大屏只读数据（全院口径）
 *
 * 与 /iot/** 同一份 service 出参，区别只在数据范围：
 * 业务端点按岗位科室收口（ICU、CSSD、设备调配在用），大屏端点固定全院。
 * 大屏页必须走这里，否则心内科医生登录时输液泵 0 台、急诊大屏只有 11 条。
 * 写操作（处置告警）不在这里，仍用 api/iot.js 的 iotEventHandle。
 */

// 设备最新遥测（全院）
export function iotBoardLatestList(data) {
  return request.post('/board/iot/telemetry/latestList', data)
}

// 单台设备历史遥测（全院）
export function iotBoardHistoryList(data) {
  return request.post('/board/iot/telemetry/historyList', data)
}

// 监护波形批量取窗（全院）
export function iotBoardWaveformList(data) {
  return request.post('/board/iot/telemetry/waveformList', data)
}

// 冷链 GSP 记录（全院）
export function iotBoardColdChainRecords(data) {
  return request.post('/board/iot/telemetry/coldChainRecords', data)
}

// 冷链近 N 小时汇总（全院）
export function iotBoardColdChainSummary(hours = 24) {
  return request.get('/board/iot/telemetry/coldChainSummary', {params: {hours}})
}

// 设备清单（全院）
export function iotBoardDeviceSelectList(data) {
  return request.post('/board/iot/device/selectList', data)
}

// 在用绑定（全院）
export function iotBoardActiveBinds(data) {
  return request.post('/board/iot/bind/listActiveBinds', data)
}

// 设备事件分页（全院）
export function iotBoardEventListPage(data) {
  return request.post('/board/iot/event/listPage', data)
}

/** 监护大屏告警长连接（全院）：URL 带 token 走 EventSource，与 api/iotAlarmStream.js 同一套实现 */
export const BOARD_ALARM_STREAM_PATH = '/board/iot/event/alarm/sse'
