import request from './request'

// 分页查询价格（按项目类型：DRUG/CONSUMABLE/INSPECTION/LABORATORY/TREATMENT）
export function getPriceList(params) {
  return request.post('/system/price/listPage', params)
}

// 调价（更新价格并记录调价历史）
export function changePrice(data) {
  return request.post('/system/price/changePrice', data)
}

// 分页查询调价历史
export function getPriceHistoryList(params) {
  return request.post('/system/price/historyListPage', params)
}

// 5 类价表总条数
export function getPriceSummary() {
  return request.get('/system/price/summary')
}

// 政策价列表（诊查费等政策类项目，政策×档位平铺）
export function getPolicyPriceList() {
  return request.get('/system/price/policyList')
}

// 政策价调价（写调价历史，itemType=POLICY）
export function changePolicyPrice(data) {
  return request.post('/system/price/policyChangePrice', data)
}

// 政策价档位启停（停用后运行时按「缺行」降级）
export function changePolicyPriceStatus(data) {
  return request.post('/system/price/policyChangeStatus', data)
}

// ---------- 政府指导价浮动定价（省定基准 → 院内浮动 → 审批生效） ----------

// 浮动定价申请单分页
export function getPriceFloatList(params) {
  return request.post('/system/price/floatListPage', params)
}

// 浮动定价申请单详情（含区间上下界与浮动幅度）
export function getPriceFloatDetail(id) {
  return request.get(`/system/price/floatDetail/${id}`)
}

// 保存浮动定价草稿（服务端按价表现值校验区间）
export function savePriceFloat(data) {
  return request.post('/system/price/floatSave', data)
}

// 提交审批
export function submitPriceFloat(id) {
  return request.post('/system/price/floatSubmit', null, {params: {id}})
}

// 撤回申请
export function withdrawPriceFloat(id) {
  return request.post('/system/price/floatWithdraw', null, {params: {id}})
}

// 维护价格属性与浮动区间
export function savePriceFloatRange(data) {
  return request.post('/system/price/floatRange', data)
}

// ---------- 市场调节价备案与公示 ----------

// 备案件分页
export function getPriceFilingList(params) {
  return request.post('/system/price/filingListPage', params)
}

// 备案件详情
export function getPriceFilingDetail(id) {
  return request.get(`/system/price/filingDetail/${id}`)
}

// 备案登记（写入机关回执，自动锁价 12 个月）
export function savePriceFiling(data) {
  return request.post('/system/price/filingSave', data)
}

// 提交财务复核（进统一待办，复核通过才允许公示）
export function submitPriceFilingReview(id) {
  return request.post('/system/price/filingSubmitReview', null, {params: {id}})
}

// 公示（服务端校验不少于 7 个工作日）
export function publishPriceFiling(data) {
  return request.post('/system/price/filingPublish', data)
}

// 公示期满置生效
export function effectPriceFiling(id) {
  return request.post('/system/price/filingEffect', null, {params: {id}})
}

// 备案件作废
export function expirePriceFiling(id, remark) {
  return request.post('/system/price/filingExpire', null, {params: {id, remark}})
}
