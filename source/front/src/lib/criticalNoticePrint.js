/**
 * 病危（重）通知两联回执打印（病历联 + 患方联）——通知书台账页与医生站患者上下文弹框共用同一份模板，
 * 避免两处打印出的回执字段/样式漂移。调用方负责先走 noticePrint 记一次打印，再把详情传给本函数。
 */
import {ElMessage} from 'element-plus'
import {dictLabelText} from '@/lib/utils'
import {patientGenderText} from '@/lib/patientGender'
import {fmt} from '@/lib/criticalNotice'

export const RECEIPT_COPIES = ['病历联（随病历存档）', '患方联（交家属留存）']

const esc = (v) => String(v ?? '').replace(/[&<>"]/g, (c) => ({
  '&': '&amp;',
  '<': '&lt;',
  '>': '&gt;',
  '"': '&quot;'
}[c]))

const receiptHtml = (d, dict) => {
  const typeText = (v) => dictLabelText(dict.type, v)
  const consText = (v) => dictLabelText(dict.consciousness, v)
  const relationText = (v) => dictLabelText(dict.relation, v)
  const sigImg = d.signerSignature && String(d.signerSignature).startsWith('data:image/png;base64,')
      ? `<img src="${esc(d.signerSignature)}" style="height:44px" alt="家属签名" />`
      : '<span style="color:#999">（无）</span>'
  const verify = Number(d.verifyStatus) === 1 ? '通过' : Number(d.verifyStatus) === 2 ? '失败' : '未校验'
  return `
    <div class="row"><span>姓名：${esc(d.patientName)}</span><span>性别：${esc(patientGenderText(d.gender))}</span>
      <span>年龄：${esc(d.age)}岁</span><span>住院号：${esc(d.admissionNo)}</span></div>
    <div class="row"><span>科室：${esc(d.deptName || '')}</span><span>病区/床号：${esc(d.wardName || '')} / ${esc(d.bedNo || '')}</span>
      <span>通知类别：<b>${esc(typeText(d.noticeType))}</b></span><span>患者神志：${esc(consText(d.consciousnessStatus))}</span></div>
    <h3>一、目前诊断</h3><div class="para">${esc(d.clinicalDiagnosis)}</div>
    <h3>二、患者目前情况（病情及危险因素）</h3><div class="para">${esc(d.conditionDesc)}</div>
    <h3>三、病情可能出现的危险情况（预警事项）</h3><div class="para">${esc(d.warningMatters)}</div>
    <h3>四、医方措施与配合要求</h3><div class="para">${esc(d.doctorMeasures || '')}</div>
    <div class="row"><span>告知时间：${esc(fmt(d.notifyTime))}</span></div>
    <div class="sign">
      <span>告知医师（电子签名已锚定）：${esc(d.doctorName)}</span>
      <span>见证医师：${esc(d.witnessDoctorName || '')}</span>
      <span>签发时间：${esc(fmt(d.issueTime))}</span>
    </div>
    <div class="sign">
      <span>上级审签医师（电子签名已锚定）：${esc(d.seniorDoctorName || '')}</span>
      <span>上级审签时间：${esc(fmt(d.seniorReviewTime))}</span>
    </div>
    <div class="sign">
      <span>签收人（患方亲笔）：${sigImg}</span>
      <span>姓名：${esc(d.signerName || '')}　与患者关系：${esc(relationText(d.signerRelation))}</span>
    </div>
    <div class="row"><span>签收人证件号：${esc(d.signerIdCardMasked || '')}</span>
      <span>联系电话：${esc(d.signerPhoneMasked || '')}</span>
      <span>签收时间：${esc(fmt(d.acknowledgeTime))}</span></div>
    <div class="foot">告知签名流水：${esc(d.signNo || '')}　上级审签流水：${esc(d.seniorSignNo || '')}
      ；内容摘要(SHA-256)：${esc(d.contentDigest ? String(d.contentDigest).slice(0, 16) + '…' : '')}
      ；验签：${esc(verify)}　第 ${esc(d.printCount || 1)} 次打印 · ${esc(d.printerName || '')}</div>`
}

export const buildNoticeReceiptHtml = (d, dict) => `<!doctype html><html><head><meta charset="utf-8"><title>${esc(d.noticeNo)}</title><style>
      @page { size: A4; margin: 12mm; }
      body { font-family: "Microsoft YaHei", sans-serif; color: #111; margin: 0; }
      .copy { page-break-after: always; padding: 8px 4px; }
      .copy:last-child { page-break-after: auto; }
      h1 { font-size: 17px; text-align: center; margin: 0 0 2px; }
      .sub { text-align: center; font-size: 12px; color: #444; margin-bottom: 6px; }
      .lian { text-align: center; font-size: 12px; margin-bottom: 8px; }
      h3 { font-size: 12px; margin: 10px 0 4px; }
      .para { font-size: 12px; border: 1px solid #000; padding: 6px 8px; min-height: 34px; }
      .row { font-size: 12px; margin: 4px 0; display: flex; gap: 18px; flex-wrap: wrap; }
      .sign { margin-top: 16px; display: flex; justify-content: space-between; align-items: center; font-size: 12px; }
      .foot { margin-top: 10px; font-size: 10px; color: #555; border-top: 1px dashed #999; padding-top: 4px; }
    </style></head><body>
    ${RECEIPT_COPIES.map((c, i) => `<div class="copy"><h1>病危（重）通知暨告知书签收回执</h1>
      <div class="sub">单号：${esc(d.noticeNo)}</div>
      <div class="lian">${esc(c)} · 第 ${i + 1} 联</div>${receiptHtml(d, dict)}</div>`).join('')}
    </body></html>`

/** 打开新窗口打印两联回执；被浏览器拦截时返回 false 并提示 */
export const printNoticeReceipt = (d, dict) => {
  const win = window.open('', '_blank')
  if (!win) {
    ElMessage.error('浏览器拦截了新窗口，请允许弹出后重试')
    return false
  }
  win.document.write(buildNoticeReceiptHtml(d, dict))
  win.document.close()
  win.onload = () => win.print()
  return true
}