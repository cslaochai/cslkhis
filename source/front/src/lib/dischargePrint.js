import {archiveDischargeDoc} from '@/api/inpatient'
import {patientAgeText, patientGenderText} from '@/lib/patientGender'

/**
 * 出院资料打印：统一开新窗口、A4 版式，先由调用方落打印台账再出纸。
 * 这些单据是给患者/医保/单位看的，版式不上花活，只保证「谁、什么病、花了多少、谁签的字」齐全。
 */

const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({
  '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
}[c]))

const money = (v) => Number(v || 0).toFixed(2)
const text = (v, fallback = '—') => (v === null || v === undefined || v === '' ? fallback : esc(v))
/** 医生签名笔迹：有图出图，没图留下划线，不能拿姓名冒充签名 */
const signatureImage = (dataUrl) => dataUrl
    ? `<img class="sig-img" alt="医师签名" src="${esc(dataUrl)}"/>`
    : '<span class="sig-line"></span>'
const dateOnly = (v) => (v ? String(v).slice(0, 10) : '—')
/** 本机时间（不能用 toISOString：它按 UTC 切片，东八区会少 8 小时） */
const nowDate = () => {
  const d = new Date()
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
}

const STYLE = `
  * { box-sizing: border-box; }
  body { margin: 0; padding: 18mm 16mm; font-family: "SimSun", "Songti SC", serif; color: #111; font-size: 12pt; }
  h1 { font-size: 20pt; text-align: center; letter-spacing: 4px; margin: 0 0 4mm; font-family: "SimHei", sans-serif; }
  .hospital { text-align: center; font-size: 14pt; margin-bottom: 2mm; font-family: "SimHei", sans-serif; }
  .meta { text-align: center; font-size: 10pt; color: #444; margin-bottom: 6mm; }
  table { width: 100%; border-collapse: collapse; }
  th, td { border: 1px solid #333; padding: 2.2mm 2.5mm; vertical-align: top; font-size: 10.5pt; }
  th { background: #f2f2f2; font-weight: normal; text-align: left; width: 22%; white-space: nowrap; }
  .patient th { width: 15%; }
  .patient td:nth-child(4) { white-space: nowrap; }
  .items th { width: auto; text-align: center; }
  .items td { text-align: left; }
  .items td.num { text-align: right; white-space: nowrap; }
  .section { margin: 5mm 0 2mm; font-weight: bold; }
  .para { border: 1px solid #333; border-top: 0; padding: 3mm; min-height: 22mm; white-space: pre-wrap; line-height: 1.8; }
  .para.plain { border: 0; padding: 0; min-height: 0; }
  /* 出院记录按病历文书排版：基本信息一行排开，不画表格框线 */
  .info-line { display: flex; flex-wrap: wrap; gap: 1mm 12mm; font-size: 10.5pt; line-height: 1.9; }
  .info-line span { white-space: nowrap; }
  .info-line em { font-style: normal; color: #333; }
  .info-line em::after { content: "："; }
  .report-line { margin-bottom: 3mm; font-size: 10.5pt; line-height: 1.8; }
  .report-line .r-head { color: #333; }
  .report-line .r-head b { font-weight: bold; color: #111; }
  .sign { margin-top: 10mm; display: flex; justify-content: space-between; font-size: 10.5pt; }
  .foot { margin-top: 8mm; font-size: 9pt; color: #555; line-height: 1.7; }
  .total { text-align: right; font-weight: bold; font-size: 12pt; margin-top: 3mm; }
  .tag { display: inline-block; border: 1px solid #999; padding: 0 2mm; font-size: 9pt; margin-left: 2mm; vertical-align: middle; }
  .sig-img { height: 10mm; max-width: 34mm; object-fit: contain; vertical-align: middle; margin-left: 6mm; background: #fff; border: 1px solid #e5e7eb; border-radius: 3px; padding: 1px 3px; }
  .sig-line { display: inline-block; min-width: 34mm; border-bottom: 1px solid #333; height: 12mm; vertical-align: middle; }
  @media print { body { padding: 12mm 14mm; } }
`

export function openPrintWindow(title, bodyHtml, admission) {
  // 存档版不带自动打印脚本；打印窗口再补上，避免归档文件一打开就弹打印
  const baseHtml = `<!DOCTYPE html><html lang="zh-CN"><head><meta charset="utf-8"><title>${esc(title)}</title>
    <style>${STYLE}</style></head><body>${bodyHtml}
    </body></html>`
  const printHtml = baseHtml.replace('</body>', `<script>window.onload = function () { window.focus(); window.print(); };<\/script></body>`)
  // 打印即存档：纸面和归档用同一份 HTML，避免两边版式不一致
  const admissionId = admission?.admissionId || admission?.id
  if (admissionId) {
    archiveDischargeDoc({admissionId, title, html: baseHtml})
        .then((res) => console.info('出院文书已归档', res.data?.absolutePath))
        .catch((err) => console.warn('出院文书归档失败', err?.message || err))
  }
  const win = window.open('', '_blank', 'width=980,height=1000')
  if (!win) {
    return false
  }
  win.document.write(printHtml)
  win.document.close()
  return true
}

const header = (hospitalName, title, extra = '') => `
  <div class="hospital">${text(hospitalName, '医院')}</div>
  <h1>${esc(title)}</h1>
  ${extra ? `<div class="meta">${extra}</div>` : ''}
`

const patientTable = (admission, extraRows = '') => `
  <table class="patient">
    <tr><th>姓名</th><td>${text(admission?.patientName)}</td><th>性别</th><td>${text(patientGenderText(admission?.gender))}</td>
        <th>年龄</th><td>${text(patientAgeText(admission?.age))}</td></tr>
    <tr><th>住院号</th><td>${text(admission?.admissionNo)}</td><th>科室</th><td>${text(admission?.deptName)}</td>
        <th>床号</th><td>${text(admission?.bedNo)}</td></tr>
    <tr><th>入院时间</th><td>${dateOnly(admission?.admitTime)}</td><th>出院时间</th><td colspan="3">${dateOnly(admission?.dischargeTime || nowDate())}</td></tr>
    ${extraRows}
  </table>
`

/** 出院记录的患者信息：按真实病历文书排版，一行排开，不画表格框线；住院时间只到日 */
const patientInfoPlain = (admission) => `
  <div class="info-line">
    <span><em>姓名</em>${text(admission?.patientName)}</span>
    <span><em>性别</em>${text(patientGenderText(admission?.gender))}</span>
    <span><em>年龄</em>${text(patientAgeText(admission?.age))}</span>
    <span><em>住院号</em>${text(admission?.admissionNo)}</span>
  </div>
  <div class="info-line">
    <span><em>科室</em>${text(admission?.deptName)}</span>
    <span><em>床号</em>${text(admission?.bedNo)}</span>
    <span><em>入院时间</em>${dateOnly(admission?.admitTime)}</span>
    <span><em>出院时间</em>${dateOnly(admission?.dischargeTime)}</span>
  </div>
`

/** 诊断证明 / 出院证 / 休息证明 */
export function printCertificate(cert, admission, hospitalName, meta) {
  const titleMap = {1: '诊 断 证 明 书', 2: '出 院 证', 3: '休 息 证 明'}
  const title = titleMap[cert.certType] || titleMap[1]
  // 证明上的医师签名必须和开证人对应：优先用开证人自己的笔迹，没有才回落到主管医生（仅当是同一人）
  const certSignature = signatureImage(cert.doctorSignature || (
      String(cert.doctorId || '') === String(meta?.attendingDoctorId || '') ? meta.attendingDoctorSignature : ''))
  const restRow = cert.certType === 3
      ? `<tr><th>建议休息</th><td colspan="5">${text(cert.restDays)} 天（自出院之日起）</td></tr>`
      : ''
  const rows = `
    <tr><th>诊断</th><td colspan="5">${text(cert.diagnosisName)}</td></tr>
    ${restRow}
    <tr><th>用途</th><td colspan="5">${text(cert.purpose)}</td></tr>
  `
  const body = `
    ${header(hospitalName, title, `编号：${text(cert.certNo)}　　开证日期：${dateOnly(cert.issueTime)}`)}
    ${patientTable(admission, rows)}
    <div class="section">证明内容</div>
    <div class="para">${text(cert.content, '')}</div>
    <div class="sign">
      <span>开证医师：${text(cert.doctorName)} ${certSignature}</span>
      ${cert.certType === 3 ? '<span>科主任审核：________________</span>' : ''}
      <span>医疗机构盖章：________________</span>
    </div>
    <div class="foot">
      本证明依据住院病历出具，仅供${text(cert.purpose, '病情说明')}使用，复印无效。如对诊断有异议，请携带本证明及病历到我院医务部门复核。<br/>
      补开说明：${cert.reissueOf ? '本件为补开件，原证明已作废。' : '本件为首次开具。'}
    </div>
  `
  return openPrintWindow(title.replace(/\s/g, ''), body, admission)
}

/** 出院记录（复用病历文书 type=7/8）；出院指导并入「出院医嘱/注意事项」，不再单独出纸 */
export function printDischargeRecord(record, admission, hospitalName, meta, guide) {
  const title = record.recordType === 8 ? '死 亡 记 录' : '出 院 记 录'
  const reports = Array.isArray(meta?.reports) ? meta.reports : []
  const guideLines = [
    guide?.medicationGuide && `用药：${guide.medicationGuide}`,
    guide?.dietGuide && `饮食：${guide.dietGuide}`,
    guide?.activityGuide && `活动：${guide.activityGuide}`,
    guide?.followupDate && `复诊：请于 ${dateOnly(guide.followupDate)} 到我院专科门诊复诊。`,
  ].filter(Boolean).map((line) => esc(line)).join('<br/>')
  const orderHtml = [text(record.remark, ''), guideLines].filter(Boolean).join('<br/>')
  const reportRows = reports.map((r) => `
    <div class="report-line">
      <div class="r-head">${r.reportType === 2 ? '检验' : '检查'}　<b>${text(r.itemName)}</b></div>
      <div>${text(r.conclusion || r.reportContent)}</div>
    </div>`).join('')
  const reportBlock = reports.length
      ? `${reportRows}
         <div class="foot" style="margin-top:2mm">以上为本次住院期间已发布报告结论；影像胶片/原始报告按放射科、检验科规定另附。</div>`
      : '<div class="para plain">本次住院期间无已发布检查/检验报告。</div>'
  const diagnoses = Array.isArray(record.diagnoses) ? record.diagnoses : []
  const mainDiag = diagnoses.find((d) => d.diagType === 1) || null
  const otherDiags = diagnoses.filter((d) => d.diagType !== 1)
  // 诊断行统一带 ICD 编码：医保与病案核对都按编码，不按名称
  const diagLine = (d) => `${text(d.icdName)}${d.icdCode ? `（${esc(d.icdCode)}）` : ''}`
  const diagBlock = (mainDiag || otherDiags.length)
      ? [
        mainDiag ? `<div class="para plain">主要诊断：${diagLine(mainDiag)}</div>` : '',
        ...otherDiags.map((d, i) => `<div class="para plain">其他诊断${otherDiags.length > 1 ? i + 1 : ''}：${diagLine(d)}</div>`),
      ].filter(Boolean).join('')
      : '<div class="para plain">—</div>'
  const admitDiagText = record.admitDiagnosisName
      || admission?.admitDiagnosisName || admission?.diagnosis || ''
  const seniorLine = record.seniorDoctorName
      ? `<span>上级医师（审签）：${esc(record.seniorDoctorName)}</span>
         <span>审签时间：${dateOnly(record.seniorReviewTime || record.seniorSignedTime)}</span>`
      : '<span>上级医师（审签）：________________</span>'
  const body = `
    ${header(hospitalName, title)}
    ${patientInfoPlain({...admission, dischargeTime: admission?.dischargeTime || record.recordTime})}
    <div class="section">入院情况</div>
    <div class="para plain">${text(record.presentIllness, '')}</div>
    <div class="section">入院诊断</div>
    <div class="para plain">${text(admitDiagText, '')}</div>
    <div class="section">诊疗经过</div>
    <div class="para plain">${text(record.courseNote, '')}</div>
    <div class="section">重要检查 / 检验结果</div>
    ${reportBlock}
    <div class="section">出院诊断</div>
    ${diagBlock}
    <div class="section">出院情况</div>
    <div class="para plain">${text(record.treatmentPlan, '')}</div>
    <div class="section">出院医嘱 / 注意事项</div>
    <div class="para plain">${orderHtml}</div>
    <div class="sign">
      <span>记录医师（签名）：${signatureImage(meta?.attendingDoctorSignature || record.doctorSignature)}</span>
      <span>签名时间：${dateOnly(record.signedTime || record.recordTime)}</span>
    </div>
    <div class="sign">
      ${seniorLine}
    </div>
  `
  return openPrintWindow(title.replace(/\s/g, ''), body, admission)
}

/** 出院结算确认单（收费处结算完成后打印，与发票、汇总清单配套） */
export function printSettlement(settlement, admission, hospitalName) {
  const body = `
    ${header(hospitalName, '出 院 结 算 确 认 单', `结算单号：${text(settlement.settlementNo)}　　结算日期：${dateOnly(settlement.settleTime)}`)}
    ${patientTable(admission)}
    <table class="items" style="margin-top:4mm">
      <tr><th>费用总额</th><th>院内优惠</th><th>医保统筹</th><th>医保个账</th><th>个人自付</th><th>本次应缴</th></tr>
      <tr>
        <td class="num">${money(settlement.totalAmount)}</td>
        <td class="num">${money(settlement.discountAmount)}</td>
        <td class="num">${money(settlement.poolAmount)}</td>
        <td class="num">${money(settlement.accountAmount)}</td>
        <td class="num">${money(settlement.selfAmount)}</td>
        <td class="num">${money(settlement.payableAmount)}</td>
      </tr>
    </table>
    <table class="items" style="margin-top:3mm">
      <tr><th>已收金额</th><th>退款金额</th><th>欠费金额</th><th>结算方式</th><th>结算状态</th></tr>
      <tr>
        <td class="num">${money(settlement.paidAmount)}</td>
        <td class="num">${money(settlement.refundAmount)}</td>
        <td class="num">${money(settlement.arrearsAmount)}</td>
        <td>${text(settlement.settleModeText)}</td>
        <td>${text(settlement.settleStatusText)}</td>
      </tr>
    </table>
    <div class="foot">
      本单为住院费用结算凭证，与收费票据、医疗费用汇总清单配套使用。医保报销金额以医保经办机构最终审核为准。<br/>
      如对费用有疑问，请于出院后 7 日内持本单到住院收费处复核。
    </div>
    <div class="sign"><span>收费员：________________</span><span>患者/家属签字：________________</span></div>
  `
  return openPrintWindow('出院结算确认单', body, admission)
}

/** 医保结算单（医保患者结算完成后打印；自费患者不出此单） */
export function printInsuranceSettlement(settlement, admission, hospitalName) {
  const body = `
    ${header(hospitalName, '医 保 结 算 单', `结算单号：${text(settlement.settlementNo)}　　结算日期：${dateOnly(settlement.settleTime)}`)}
    ${patientTable(admission)}
    <table class="items" style="margin-top:4mm">
      <tr><th>医保类型</th><td>${text(settlement.insuranceType)}</td><th>结算方式</th><td>${text(settlement.settleModeText)}</td></tr>
      <tr><th>医疗总费用</th><td class="num">${money(settlement.totalAmount)}</td><th>医保统筹支付</th><td class="num">${money(settlement.poolAmount)}</td></tr>
      <tr><th>个人账户支付</th><td class="num">${money(settlement.accountAmount)}</td><th>个人自付</th><td class="num">${money(settlement.selfAmount)}</td></tr>
      <tr><th>本次应缴</th><td class="num">${money(settlement.payableAmount)}</td><th>已收金额</th><td class="num">${money(settlement.paidAmount)}</td></tr>
      <tr><th>欠费金额</th><td class="num">${money(settlement.arrearsAmount)}</td><th>结算状态</th><td>${text(settlement.settleStatusText)}</td></tr>
    </table>
    <div class="foot">
      本单为院内医保结算凭证，统筹支付、个人账户支付金额以医保经办机构最终审核为准；与出院结算确认单、医疗费用汇总清单、收费票据配套使用。<br/>
      如对医保报销有疑问，请于出院后 7 日内持本单到医保办或住院收费处复核。
    </div>
    <div class="sign"><span>医保经办机构（盖章）：________________</span><span>医院收费专用章：________________</span></div>
  `
  return openPrintWindow('医保结算单', body, admission)
}

/** 出院结算通知单（护士站交患者，去住院处/护士站结算的凭据） */
export function printDischargeNotice(summary, admission, hospitalName, dischargeTime, settlement) {
  const total = Number(summary?.totalAmount || 0)
  const settled = summary?.settled === true
  const payable = Number(settlement?.payableAmount ?? total)
  const paid = Number(settlement?.paidAmount ?? 0)
  const payText = settled
    ? `已结清（应缴 ￥${money(payable)} / 已收 ￥${money(paid)}）`
    : `预计应缴 ￥${money(payable)}`
  const body = `
    ${header(hospitalName, '出 院 结 算 通 知 单', `通知日期：${nowDate()}`)}
    ${patientTable({...admission, dischargeTime: dischargeTime || admission?.dischargeTime || nowDate()}, `
      <tr><th>已发生费用</th><td>￥${money(total)}</td><th>结算状态</th><td>${settled ? '已结算' : '未结算'}</td>
          <th>结算提示</th><td>${esc(payText)}</td></tr>
      <tr><th>结算单号</th><td colspan="5">${text(summary?.settlementNo, '尚未结算')}　　结算状态：${text(summary?.settleStatusText)}</td></tr>
    `)}
    <div class="section">办理说明</div>
    <div class="para">${settled
      ? `本次住院费用已完成结算。请核对《出院结算确认单》《医疗费用汇总清单》及电子票据；医保报销金额以医保经办机构审核为准。`
      : `请携带本通知单、患者身份证/医保卡，到住院收费处（或病区护士站）办理出院结算。
结算完成后领取《出院结算确认单》《医疗费用汇总清单》及电子票据；医保报销金额以医保经办机构审核为准。`}</div>
    <div class="sign">
      <span>病区护士：________________</span>
      <span>患者/家属签收：________________</span>
      <span>日期：${nowDate()}</span>
    </div>
    <div class="foot">本单仅作出院结算通知，不是收费票据。未结算前不得离院（欠费可办理欠费结算）。</div>
  `
  return openPrintWindow('出院结算通知单', body, admission)
}

/** 医疗费用汇总清单（按日汇总 + 逐条明细） */
export function printDailyBill(bill, admission, hospitalName) {
  const dayRows = (bill.days || []).map((day) => {
    const items = (day.items || []).map((it) => `
      <tr>
        <td>${esc(day.date)}</td>
        <td>${text(it.itemTypeName)}</td>
        <td>${text(it.itemName)}</td>
        <td>${text(it.specification)}</td>
        <td>${text(it.unit)}</td>
        <td class="num">${money(it.quantity)}</td>
        <td class="num">${money(it.price)}</td>
        <td class="num">${money(it.amount)}</td>
      </tr>`).join('')
    return `${items}
      <tr><td colspan="7" style="text-align:right">${esc(day.date)} 小计</td><td class="num">${money(day.dayTotal)}</td></tr>`
  }).join('')
  const body = `
    ${header(hospitalName, '医 疗 费 用 汇 总 清 单', `住院号：${text(bill.admissionNo)}　　区间：${text(bill.beginDate)} 至 ${text(bill.endDate)}`)}
    ${patientTable(admission)}
    <table class="items" style="margin-top:4mm">
      <tr><th>日期</th><th>类别</th><th>项目名称</th><th>规格</th><th>单位</th><th>数量</th><th>单价</th><th>金额</th></tr>
      ${dayRows || '<tr><td colspan="8" style="text-align:center">区间内无费用记录</td></tr>'}
    </table>
    <div class="total">合计：￥${money(bill.totalAmount)}　（共 ${Number(bill.itemCount || 0)} 条）</div>
    <div class="foot">红冲行以负数显示，已计入合计。本清单由住院费用记账流水直接生成，未做人工调整。</div>
  `
  return openPrintWindow('医疗费用汇总清单', body, admission)
}

/** 出院指导单（WS/T 500.25 出院评估与指导：诊断 + 用药/饮食/活动/复诊 + 注意事项） */
export function printDischargeGuide(admission, guide, hospitalName) {
  const g = guide || {}
  const body = `
    ${header(hospitalName, '出 院 指 导 单', `出院日期：${dateOnly(g.dischargeTime || admission?.dischargeTime)}`)}
    ${patientTable({...admission, dischargeTime: g.dischargeTime || admission?.dischargeTime}, `
      <tr><th>出院诊断</th><td colspan="5">${text(g.diagnosisName || admission?.mainDiagnosisName || admission?.diagnosis)}</td></tr>
    `)}
    <div class="section">出院情况</div>
    <div class="para">${text(g.dischargeCondition, '')}</div>
    <div class="section">用药指导</div>
    <div class="para">${text(g.medicationGuide, '')}</div>
    <div class="section">饮食指导</div>
    <div class="para">${text(g.dietGuide, '')}</div>
    <div class="section">活动与康复</div>
    <div class="para">${text(g.activityGuide, '')}</div>
    <div class="section">复诊安排</div>
    <div class="para">${g.followupDate ? `请于 ${esc(g.followupDate)} 到我院专科门诊复诊，携带本单、出院记录及检查资料。` : '请按医师口头交代的时间到我院专科门诊复诊，携带本单、出院记录及检查资料。'}</div>
    <div class="section">需要立即就医的情况</div>
    <div class="para">${text(g.warningSigns, '出现持续高热、呼吸困难、胸痛、意识改变、大出血、伤口红肿流脓等异常，请立即就近就医。')}</div>
    <div class="sign">
      <span>责任护士：________________</span>
      <span>指导医师：${text(g.doctorName)}</span>
      <span>患者/家属签字：________________</span>
    </div>
    <div class="foot">本单依据出院医嘱生成，与出院记录不一致时以出院记录为准。请妥善保存，复诊时携带。</div>
  `
  return openPrintWindow('出院指导单', body, admission)
}

/** 出院带药清单：药名/规格/数量/用法用量/天数；门诊处方模式凭处方取药，清单只做交代 */
export function printDischargeDrugs(drugs, admission, hospitalName, meta) {
  const rows = (drugs || []).map((d, i) => `
    <tr>
      <td class="num">${i + 1}</td>
      <td>${text(d.drugName)}${d.spec ? `<span style="color:#666">（${esc(d.spec)}）</span>` : ''}</td>
      <td class="num">${text(d.quantity)} ${esc(d.unit || '')}</td>
      <td>${text(d.usageText || d.dosage)}</td>
      <td class="num">${text(d.days)}</td>
    </tr>`).join('')
  const signName = meta?.attendingDoctorName || ''
  const body = `
    ${header(hospitalName, '出 院 带 药 清 单', `开单日期：${nowDate()}`)}
    ${patientTable(admission, `
      <tr><th>出院诊断</th><td colspan="5">${text(admission?.mainDiagnosisName || admission?.diagnosis)}</td></tr>
    `)}
    <table class="items" style="margin-top:3mm">
      <tr><th style="width:10mm">序号</th><th style="width:62mm">药品名称 / 规格</th><th style="width:22mm">数量</th><th>用法用量</th><th style="width:14mm">天数</th></tr>
      ${rows}
    </table>
    <div class="foot" style="margin-top:3mm">
      1. 本清单为出院带药交代，不替代处方；门诊处方模式请先到门诊缴费，再凭处方到门诊药房取药。<br/>
      2. 住院期间不能同时享受门诊统筹，须待住院结算关闭后再缴门诊处方费用。<br/>
      3. 请按用法用量服药，出现不适及时就诊；药品请避光、防潮保存。
    </div>
    <div class="sign">
      <span>开单医师：${text(signName)} ${signatureImage(meta?.attendingDoctorSignature)}</span>
      <span>患者/家属签收：________________</span>
    </div>
  `
  return openPrintWindow('出院带药清单', body, admission)
}

/** 出院交接单 */
export function printHandover(handover, admission, hospitalName) {
  const typeMap = {1: '普通离院', 2: '转院', 3: '转社区', 4: '死亡'}
  const cleanMap = {0: '未处理', 1: '已通知保洁', 2: '已终末消毒'}
  const body = `
    ${header(hospitalName, '出 院 交 接 单', `交接单号：${text(handover.handoverNo)}`)}
    ${patientTable(admission, `
      <tr><th>离院类型</th><td colspan="5">${text(typeMap[handover.handoverType] || handover.handoverTypeText)}</td></tr>
    `)}
    <table style="margin-top:4mm">
      <tr><th>去向</th><td colspan="3">${text(handover.destination)}</td></tr>
      <tr><th>陪送人</th><td>${text(handover.accompanyName)}</td><th>关系 / 电话</th><td>${text(handover.accompanyRelation)} / ${text(handover.accompanyPhone)}</td></tr>
      <tr><th>随身物品清点</th><td colspan="3">${text(handover.belongings)}（${handover.belongingsConfirmed === 1 ? '已清点确认' : '未确认'}）</td></tr>
      <tr><th>床位终末处理</th><td>${text(cleanMap[handover.bedCleanStatus] || '未处理')}</td><th>交接状态</th><td>${text(handover.handoverStatusText)}</td></tr>
      <tr><th>备注</th><td colspan="3">${text(handover.remark)}</td></tr>
    </table>
    <div class="sign">
      <span>护士签字：${text(handover.nurseName || handover.createBy)}</span>
      <span>患者/家属签字：${text(handover.patientSign)}</span>
      <span>日期：${dateOnly(handover.createTime)}</span>
    </div>
    <div class="foot">物品清点未确认或患者/家属未签字时，交接单不得置为「已完成」。转院/转社区必须填写接收机构。</div>
  `
  return openPrintWindow('出院交接单', body, admission)
}