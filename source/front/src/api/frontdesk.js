import request from './request';

/**
 * 导诊服务台（前台导诊）
 *
 * 只包含咨询指引之外的便民登记：物品借还、失物/盖章/报告/陪诊服务登记。
 * 挂号、收费、医保、检查预约不在这里 —— 那些归挂号收费窗口/医保/医技。
 */

export function getFrontDeskOverview() {
  return request.get('/frontdesk/overview');
}

export function getLoanPage(data) {
  return request.post('/frontdesk/loan/page', data);
}

export function borrowLoan(data) {
  return request.post('/frontdesk/loan/borrow', data);
}

export function returnLoan(data) {
  return request.post('/frontdesk/loan/return', data);
}

export function getServicePage(data) {
  return request.post('/frontdesk/service/page', data);
}

export function registerService(data) {
  return request.post('/frontdesk/service/register', data);
}

export function closeService(data) {
  return request.post('/frontdesk/service/close', data);
}

/** 今日停诊公告（只读，来自门诊号源停诊） */
export function getClinicNotice() {
  return request.get('/frontdesk/clinicNotice');
}

/** 院内位置指引分页（问路速查） */
export function getLocationPage(data) {
  return request.post('/frontdesk/location/page', data);
}

/** 新增/修改位置指引 */
export function saveLocation(data) {
  return request.post('/frontdesk/location/upsert', data);
}
