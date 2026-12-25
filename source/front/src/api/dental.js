import request from './request'

/**
 * 口腔牙位图 —— 口腔科专科记录单（菜单 9210000000000081001，模块码 dental）。
 * 牙位明细整图提交，服务端按状态汇总异常牙数，已确认的单不允许再改。
 */

/** 检查单分页 */
export function listDentalExamPage(data) {
  return request({url: '/dental/listPage', method: 'post', data})
}

/** 检查单详情（含牙位明细） */
export function getDentalExamDetail(id) {
  return request({url: '/dental/getDetailById', method: 'get', params: {id}})
}

/** 新增/修改检查单 */
export function upsertDentalExam(data) {
  return request({url: '/dental/upsert', method: 'post', data})
}

/** 删除检查单 */
export function deleteDentalExam(id) {
  return request({url: '/dental/deleteById', method: 'delete', params: {id}})
}
