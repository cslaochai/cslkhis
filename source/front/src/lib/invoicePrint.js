/**
 * 医疗收费票据版式（L4 票据）
 *
 * 票面是给患者带走的凭证，只保证「谁、什么项目、多少钱、怎么收的、谁开的」齐全。
 * 预览与打印共用同一份 HTML：预览看到的和打印出来的必须一模一样。
 * 不接财政电子票据，electronic_url 为空时这里就是唯一的票面。
 */

const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({
  '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
}[c]))
const text = (v, fallback = '—') => (v === null || v === undefined || v === '' ? fallback : esc(v))
const money = (v) => Number(v || 0).toFixed(2)
/** 时间只到分：票面不印秒，避免同一分钟两张票看起来不一样 */
const minute = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '—')

const DIGIT = '零壹贰叁肆伍陆柒捌玖'
const UNIT = ['', '拾', '佰', '仟']
const BIG = ['', '万', '亿', '万亿']

function groupUpper(n) {
  const s = String(n)
  let out = ''
  let zero = false
  for (let i = 0; i < s.length; i++) {
    const d = Number(s[i])
    const u = UNIT[s.length - 1 - i]
    if (d === 0) {
      zero = true
      continue
    }
    if (zero && out) out += DIGIT[0]
    zero = false
    out += DIGIT[d] + u
  }
  return out
}

function intUpper(n) {
  if (n === 0) return DIGIT[0]
  const groups = []
  while (n > 0) {
    groups.push(n % 10000)
    n = Math.floor(n / 10000)
  }
  let out = ''
  for (let i = groups.length - 1; i >= 0; i--) {
    const g = groups[i]
    if (g === 0) {
      if (out && !out.endsWith(DIGIT[0])) out += DIGIT[0]
      continue
    }
    out += groupUpper(g) + BIG[i]
  }
  return out.replace(/零+$/, '').replace(/零{2,}/g, DIGIT[0])
}

/** 人民币大写：票据「金额合计（大写）」一栏，不能缺 */
export function rmbUpper(value) {
  const num = Math.abs(Number(value || 0))
  if (!Number.isFinite(num)) return ''
  const cents = Math.round(num * 100)
  const intPart = Math.floor(cents / 100)
  const jiao = Math.floor((cents % 100) / 10)
  const fen = cents % 10
  let out = intUpper(intPart) + '元'
  if (jiao === 0 && fen === 0) return out + '整'
  if (jiao > 0) out += DIGIT[jiao] + '角'
  else out += DIGIT[0]
  if (fen > 0) out += DIGIT[fen] + '分'
  return out
}

export const INVOICE_CSS = `
  .inv-paper { width: 190mm; max-width: 100%; margin: 0 auto; padding: 4mm 0; color: #111;
    font-family: "SimSun", "Songti SC", serif; background: #fff; position: relative; }
  .inv-paper .inv-hospital { text-align: center; font-size: 12pt; letter-spacing: 2px;
    font-family: "SimHei", sans-serif; }
  .inv-paper .inv-title { text-align: center; font-size: 18pt; letter-spacing: 8px; margin: 2mm 0 3mm;
    font-family: "SimHei", sans-serif; }
  .inv-paper .inv-meta { display: flex; justify-content: space-between; font-size: 9pt; color: #333;
    border-bottom: 1px solid #111; padding-bottom: 1.5mm; margin-bottom: 2mm; }
  .inv-paper .inv-meta span { white-space: nowrap; }
  .inv-paper .inv-payer { display: grid; grid-template-columns: repeat(3, 1fr); gap: 1mm 6mm;
    font-size: 9.5pt; margin-bottom: 2mm; }
  .inv-paper .inv-payer em { font-style: normal; color: #333; }
  .inv-paper .inv-payer em::after { content: "："; }
  .inv-paper table { width: 100%; border-collapse: collapse; }
  .inv-paper th, .inv-paper td { border: 1px solid #333; padding: 1.3mm 2mm; font-size: 9pt; }
  .inv-paper thead th { background: #f3f3f3; font-weight: normal; text-align: center; }
  .inv-paper td.num { text-align: right; white-space: nowrap; }
  .inv-paper td.mid { text-align: center; white-space: nowrap; }
  .inv-paper .inv-empty { color: #666; text-align: center; padding: 6mm 0; }
  .inv-paper .inv-total { display: flex; justify-content: space-between; gap: 8mm;
    font-size: 9.5pt; margin-top: 1.5mm; }
  .inv-paper .inv-total .upper { flex: 1; }
  .inv-paper .inv-total .lower { white-space: nowrap; font-weight: bold; }
  .inv-paper .inv-pay { display: flex; justify-content: space-between; gap: 6mm; font-size: 9pt;
    margin-top: 2mm; border-top: 1px solid #111; padding-top: 1.5mm; }
  .inv-paper .inv-sign { display: flex; justify-content: space-between; font-size: 9pt; margin-top: 4mm; }
  .inv-paper .inv-foot { margin-top: 3mm; font-size: 8pt; color: #555; line-height: 1.6;
    border-top: 1px dashed #999; padding-top: 1.5mm; }
  /* 收费专用章：单独给一块盖章区，不压住金额和明细（压字在预览里等于看不清数字） */
  .inv-paper .inv-stamp { position: relative; height: 24mm; margin-top: 2mm; font-size: 9pt; color: #333; }
  .inv-paper .inv-seal { position: absolute; right: 6mm; top: 0; width: 32mm; height: 32mm;
    border: 1.6pt solid rgba(190, 30, 45, .72); border-radius: 50%; box-sizing: border-box;
    display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 1.5mm;
    color: rgba(190, 30, 45, .8); transform: rotate(-14deg); pointer-events: none; line-height: 1.2; }
  .inv-paper .inv-seal::after { content: ""; position: absolute; inset: 1.8mm;
    border: .8pt solid rgba(190, 30, 45, .5); border-radius: 50%; }
  .inv-paper .inv-seal b { font-size: 7pt; font-weight: normal; letter-spacing: .5px;
    max-width: 26mm; text-align: center; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
  .inv-paper .inv-seal strong { font-size: 8.5pt; font-weight: normal; letter-spacing: 2px;
    font-family: "SimHei", sans-serif; }
  .inv-paper .inv-void { position: absolute; inset: 30% 0 auto; text-align: center; font-size: 46pt;
    color: rgba(190, 30, 45, .18); letter-spacing: 12px; transform: rotate(-12deg); pointer-events: none; }
  @media print { .inv-paper { width: auto; } }
`

/**
 * 票面正文
 * @param {Object} p
 * @param {Object} p.invoice  biz_invoice 行
 * @param {Object} p.bill     biz_settlement_bill 详情（含 items / txns），可为空
 * @param {string} p.hospitalName 医院名称（取医院配置，取不到留「医院」）
 * @param {(code:number)=>string} p.payMethodLabel 支付方式码值 → 文案
 */
export function buildInvoiceBody({invoice, bill, hospitalName, payMethodLabel}) {
  const inv = invoice || {}
  const items = (bill && bill.items) || []
  const txns = (bill && bill.txns) || []
  const billNo = inv.billNo || inv.chargeNo || (bill && bill.billNo) || ''
  const statusText = Number(inv.invoiceStatus) === 3 ? '已作废' : ''

  const itemRows = items.length
      ? items.map((it) => `
        <tr>
          <td>${text(it.itemName)}</td>
          <td class="mid">${text(it.specification, '')}</td>
          <td class="mid">${text(it.unit, '')}</td>
          <td class="num">${money(it.quantity)}</td>
          <td class="num">${money(it.price)}</td>
          <td class="num">${money(it.amount)}</td>
        </tr>`).join('')
      : `<tr><td colspan="6" class="inv-empty">无账单明细，票面金额以合计为准</td></tr>`

  const payLines = txns
      .filter((t) => Number(t.direction) === 1)
      .map((t) => `${text(payMethodLabel ? (payMethodLabel(t.payMethod) || '其他') : t.payMethod, '—')} ¥${money(t.amount)}`)
  const payText = payLines.length ? payLines.join('　') : '—'

  const insurance = Number(bill && bill.poolAmount || 0) + Number(bill && bill.accountAmount || 0)

  return `
  <div class="inv-paper">
    ${statusText ? `<div class="inv-void">作废</div>` : ''}
    <div class="inv-hospital">${text(hospitalName, '医院')}</div>
    <div class="inv-title">医疗收费票据</div>
    <div class="inv-meta">
      <span>票据号码：${text(inv.invoiceNo)}</span>
      <span>开票日期：${minute(inv.invoiceTime)}</span>
      <span>结算账单号：${text(billNo)}</span>
    </div>
    <div class="inv-payer">
      <span><em>交款人</em>${text(inv.patientName)}</span>
      <span><em>患者号</em>${text(inv.patientNo)}</span>
      <span><em>就诊单号</em>${text(bill && bill.encounterNo)}</span>
    </div>
    <table>
      <thead>
        <tr>
          <th style="width:44%">项目名称</th>
          <th style="width:16%">规格</th>
          <th style="width:10%">单位</th>
          <th style="width:10%">数量</th>
          <th style="width:10%">单价</th>
          <th style="width:10%">金额</th>
        </tr>
      </thead>
      <tbody>${itemRows}</tbody>
    </table>
    <div class="inv-total">
      <span class="upper">金额合计（大写）：人民币 ${esc(rmbUpper(inv.totalAmount))}</span>
      <span class="lower">（小写）¥${money(inv.totalAmount)}</span>
    </div>
    <div class="inv-pay">
      <span>收款方式：${esc(payText)}</span>
      <span>其中医保支付 ¥${money(insurance)}</span>
    </div>
    <div class="inv-sign">
      <span>开票人：${text(inv.createBy)}</span>
      <span>收款人：${text(inv.createBy)}</span>
      <span>打印时间：${minute(inv.printTime)}</span>
      <span>状态：${statusText || (Number(inv.invoiceStatus) === 2 ? '已打印' : '已开具')}</span>
    </div>
    <div class="inv-foot">
      本票据为院内收费凭证，票据号码与结算账单一一对应；需要报销的电子票据请通过院内公众号或收费窗口另行申领。
    </div>
    <div class="inv-stamp">
      <span>收费单位（章）：</span>
      ${statusText ? '' : `<div class="inv-seal"><b>${text(hospitalName, '医院')}</b><strong>收费专用章</strong></div>`}
    </div>
  </div>`
}

/** 打印：开新窗口写同一份票面，加载完直接调起打印（浏览器「另存为 PDF」即导出） */
export function printInvoicePaper(bodyHtml, invoiceNo) {
  const win = window.open('', '_blank', 'width=900,height=700')
  if (!win) return false
  win.document.write(`<!DOCTYPE html><html lang="zh-CN"><head><meta charset="utf-8">
    <title>${esc(invoiceNo || '医疗收费票据')}</title><style>${INVOICE_CSS}</style></head>
    <body>${bodyHtml}<script>window.onload = function () { window.focus(); window.print(); };<\/script></body></html>`)
  win.document.close()
  return true
}
