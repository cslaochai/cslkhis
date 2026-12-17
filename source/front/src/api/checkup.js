import request from './request'

// ============ 体检管理（G23）：套餐 / 登记 / 结果 / 总检，1登记→2检查中→3完成→4出报告 ============

// 套餐保存（新增/更新，整单替换明细）
export function checkupPackageSave(data) {
  return request.post('/patient/checkup/package/save', data)
}

// 套餐分页
export function checkupPackageListPage(data) {
  return request.post('/patient/checkup/package/listPage', data)
}

// 套餐详情
export function getCheckupPackage(id) {
  return request.get('/patient/checkup/package/getDetailById', { params: { id } })
}

// 套餐停用
export function checkupPackageDisable(id) {
  return request.post('/patient/checkup/package/disable', null, { params: { id } })
}

// 套餐提交定价审核（草稿/驳回 → 待审核）
export function submitCheckupPackageReview(id) {
  return request.post('/patient/checkup/package/submitReview', null, { params: { id } })
}

// 套餐撤回审核（待审核 → 草稿，仅提交人本人）
export function withdrawCheckupPackageReview(id) {
  return request.post('/patient/checkup/package/withdrawReview', null, { params: { id } })
}

// 套餐审批通过（待审核 → 已生效）
export function approveCheckupPackage(data) {
  return request.post('/patient/checkup/package/approve', data)
}

// 套餐审批驳回（待审核 → 已驳回，意见必填）
export function rejectCheckupPackage(data) {
  return request.post('/patient/checkup/package/reject', data)
}

// 套餐项目目录（检验/检查/一般三段，套餐明细只能从这里选）
export function getCheckupItemOptions(params) {
  return request.get('/patient/checkup/package/selectItemList', { params })
}

// 体检登记（按套餐项目预生成结果空行）
export function checkupRecordCreate(data) {
  return request.post('/patient/checkup/record/create', data)
}

// 体检登记分页
export function checkupRecordListPage(data) {
  return request.post('/patient/checkup/record/listPage', data)
}

// 体检登记详情（含结果明细）
export function getCheckupRecord(recordId) {
  return request.get('/patient/checkup/record/getDetailById', { params: { recordId } })
}

// 开始体检（1→2）
export function checkupRecordStart(recordId) {
  return request.post('/patient/checkup/record/start', null, { params: { recordId } })
}

// 单项结果录入
export function checkupResultSave(data) {
  return request.post('/patient/checkup/result/save', data)
}

// 总检提交：写结论/建议 → 报告待审核（登记仍停在 3-待总检）
export function checkupReportSubmit(data) {
  return request.post('/patient/checkup/report/submit', data)
}

// 兼容旧入口（等同 /report/submit）
export function checkupConclude(data) {
  return request.post('/patient/checkup/record/conclude', data)
}

// 终检签发：报告待审核 → 已签发，登记 → 4-已出报告（pin 为签名 PIN，可空）
export function checkupReportAudit(data) {
  return request.post('/patient/checkup/report/audit', data)
}

// 终检退回：报告待审核 → 已退回，意见必填
export function checkupReportReject(data) {
  return request.post('/patient/checkup/report/reject', data)
}

// 删除登记（仅已登记可删）
export function checkupRecordDelete(recordId) {
  return request.post('/patient/checkup/record/deleteById', null, { params: { recordId } })
}

// 体检报告详情（只读，仅已出报告；入口在体检登记列表，sql/493 二合一）
export function getCheckupReport(recordId) {
  return request.get('/patient/checkup/report/getDetailById', { params: { recordId } })
}

/**
 * 取已签发的归档报告 PDF（签发时生成的签名文件，含体检中心公章，不是浏览器重绘）。
 *
 * <p>二进制流用原生 fetch 并自带 token：axios 实例的响应拦截器只认 {code,message,data}，
 * 而该接口在「未签发」时返回的是 HTTP 200 + JSON 业务码，所以按 Content-Type 分流。</p>
 */
export async function fetchCheckupReportPdf(recordId) {
  const token = localStorage.getItem('token')
  const res = await fetch(`/api/patient/checkup/report/pdf?recordId=${encodeURIComponent(recordId)}`, {
    headers: { Authorization: token ? `Bearer ${token}` : '' },
  })
  const contentType = res.headers.get('Content-Type') || ''
  if (!res.ok || !contentType.includes('pdf')) {
    let message = '报告 PDF 获取失败'
    try {
      const body = await res.json()
      message = body?.message || message
    } catch (e) {
      console.error('解析报告 PDF 错误响应失败', e)
    }
    throw new Error(message)
  }
  const disposition = res.headers.get('Content-Disposition') || ''
  const match = /filename\*=UTF-8''([^;]+)/.exec(disposition) || /filename="?([^";]+)"?/.exec(disposition)
  return {
    blob: await res.blob(),
    fileName: match ? decodeURIComponent(match[1]) : `体检报告-${recordId}.pdf`,
  }
}
