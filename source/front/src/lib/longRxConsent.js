/**
 * 打印《长期处方患者知情同意书》。
 *
 * 口径（湘卫医发〔2024〕1 号第五条 / 国家《长期处方管理规范（试行）》第十一条）：
 * 超过 4 周的长期处方，医师应严格评估、强化患者教育、充分告知用药风险，并在病历中记录，
 * 患者通过签字**等方式**确认。院内执行方式是纸面留痕——医生把这张单子打出来交患者本人签署，
 * 随病历纸质归档；HIS 不采集患者笔迹、不以「系统内有无患者签字」拦截开方或审方。
 *
 * 所以这里只负责「把纸生成出来」：调用即开新窗口渲染 A4 版式并拉起打印对话框。
 */

const pad2 = (n) => String(n).padStart(2, '0');
const nowText = () => {
  const d = new Date();
  return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())} ${pad2(d.getHours())}:${pad2(d.getMinutes())}`;
};
const esc = (v) => String(v ?? '')
    .replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;');

const GENDER = { 1: '男', 2: '女', 9: '未知' };

/**
 * @param {object} p
 * @param {string} p.patientName 患者姓名
 * @param {number|string} p.gender 性别码值（1-男 2-女 9-未知）
 * @param {number|string} p.age 年龄
 * @param {string} p.patientNo 病历号/门诊号
 * @param {string} p.deptName 科室
 * @param {string} p.doctorName 开方医师
 * @param {string} p.diagnosis 临床诊断
 * @param {string} p.diseaseName 认定的慢病病种
 * @param {number} p.days 本次长期处方用药天数
 * @param {Array} p.drugs 药品明细：[{drugName, specification, singleDosage, frequency, route, quantity, duration}]
 * @param {string} [p.prescriptionNo] 处方号（草稿阶段可能没有）
 * @returns {boolean} 是否成功打开打印窗口（被拦截返回 false）
 */
export function printLongRxConsent(p) {
  const drugRows = (p.drugs || []).map((d, i) => `
    <tr>
      <td class="c">${i + 1}</td>
      <td>${esc(d.drugName)}${d.specification ? `<br><span class="spec">${esc(d.specification)}</span>` : ''}</td>
      <td class="c">${esc(d.singleDosage)}</td>
      <td class="c">${esc(d.frequency)}</td>
      <td class="c">${esc(d.route)}</td>
      <td class="c">${esc(d.quantity)}</td>
      <td class="c">${esc(d.duration)}</td>
    </tr>`).join('');

  const html = `<!DOCTYPE html>
<html lang="zh-CN"><head><meta charset="utf-8">
<title>长期处方患者知情同意书 - ${esc(p.patientName)}</title>
<style>
  @page { size: A4; margin: 16mm 14mm; }
  * { box-sizing: border-box; }
  body { font-family: "SimSun", "Songti SC", serif; font-size: 12pt; color: #000; margin: 0; }
  h1 { font-family: "SimHei", "Heiti SC", sans-serif; font-size: 17pt; text-align: center;
       letter-spacing: 2px; margin: 0 0 4mm; }
  .sub { text-align: center; font-size: 9.5pt; color: #333; margin: -2mm 0 5mm; }
  table { width: 100%; border-collapse: collapse; }
  .info td { border: 1px solid #000; padding: 1.6mm 2mm; font-size: 10.5pt; }
  .info td.k { width: 22mm; background: #f5f5f5; text-align: center; }
  .drugs { margin-top: 5mm; }
  .drugs th, .drugs td { border: 1px solid #000; padding: 1.4mm 1.6mm; font-size: 10pt; }
  .drugs th { background: #f5f5f5; font-family: "SimHei", sans-serif; font-weight: normal; }
  .drugs td.c, .drugs th.c { text-align: center; }
  .spec { font-size: 8.5pt; color: #444; }
  h2 { font-family: "SimHei", sans-serif; font-size: 11.5pt; margin: 6mm 0 2mm; }
  ol { margin: 0; padding-left: 6mm; }
  li { font-size: 10.5pt; line-height: 1.75; margin-bottom: 0.6mm; }
  .sign { margin-top: 8mm; }
  .sign td { padding: 0 3mm 0 0; font-size: 10.5pt; vertical-align: bottom; }
  .line { display: inline-block; border-bottom: 1px solid #000; min-width: 42mm; }
  .date { min-width: 26mm; }
  .foot { margin-top: 7mm; font-size: 9pt; color: #333; line-height: 1.6;
          border-top: 1px dashed #888; padding-top: 2mm; }
</style></head>
<body>
  <h1>长期处方患者知情同意书</h1>
  <div class="sub">依据：湘卫医发〔2024〕1 号《湖南省长期处方管理实施细则》第五条</div>

  <table class="info">
    <tr>
      <td class="k">姓名</td><td>${esc(p.patientName)}</td>
      <td class="k">性别</td><td>${esc(GENDER[p.gender] || '')}</td>
      <td class="k">年龄</td><td>${esc(p.age)}</td>
    </tr>
    <tr>
      <td class="k">门诊号</td><td>${esc(p.patientNo)}</td>
      <td class="k">科室</td><td colspan="3">${esc(p.deptName)}</td>
    </tr>
    <tr>
      <td class="k">临床诊断</td><td colspan="3">${esc(p.diagnosis)}</td>
      <td class="k">认定病种</td><td>${esc(p.diseaseName)}</td>
    </tr>
    <tr>
      <td class="k">处方天数</td><td>${esc(p.days)} 天</td>
      <td class="k">开方医师</td><td colspan="3">${esc(p.doctorName)}</td>
    </tr>
  </table>

  <h2>本次长期处方用药</h2>
  <table class="drugs">
    <thead><tr>
      <th class="c" style="width:10mm">序号</th><th>药品名称</th>
      <th class="c" style="width:22mm">单次用量</th><th class="c" style="width:20mm">频次</th>
      <th class="c" style="width:18mm">途径</th><th class="c" style="width:16mm">数量</th>
      <th class="c" style="width:16mm">天数</th>
    </tr></thead>
    <tbody>${drugRows || '<tr><td colspan="7" class="c">（无药品明细）</td></tr>'}</tbody>
  </table>

  <h2>告知内容</h2>
  <ol>
    <li>本次处方为长期处方，用药天数 ${esc(p.days)} 天（超过 4 周，最长不超过 12 周）。</li>
    <li>长期处方适用于诊断明确、用药方案稳定、依从性良好、病情控制平稳的慢性病患者。</li>
    <li>请严格按医嘱的剂量、频次与用法用药，不得自行增减剂量、更换药品或停药。</li>
    <li>用药期间如出现皮疹、恶心呕吐、头晕心慌、明显乏力等不适，或病情加重，请立即就诊。</li>
    <li>请按医师约定的时间复诊，并携带本同意书；医师将根据病情变化调整用药方案。</li>
    <li>长期处方不替代定期复诊与相关检查，病情变化时医师有权终止本次长期处方。</li>
  </ol>

  <table class="sign">
    <tr>
      <td>患者（或法定代理人）签字：<span class="line"></span></td>
      <td>日期：<span class="line date"></span></td>
    </tr>
    <tr><td colspan="2" style="height:6mm"></td></tr>
    <tr>
      <td>医师签字：<span class="line"></span></td>
      <td>日期：<span class="line date"></span></td>
    </tr>
  </table>

  <div class="foot">
    打印时间：${nowText()}${p.prescriptionNo ? `　处方号：${esc(p.prescriptionNo)}` : ''}<br>
    本同意书随病历纸质归档。开具超过 4 周的长期处方前，医师已完成病情评估并在病历中记录。
  </div>
</body></html>`;

  const win = window.open('', '_blank', 'width=920,height=1040');
  if (!win) return false;
  win.document.open();
  win.document.write(html);
  win.document.close();
  // 等排版与字体落定再拉打印对话框（只拉一次）：直接写后 print 会打出空白页
  setTimeout(() => {
    try { win.focus(); win.print(); } catch { /* 窗口已关闭，忽略 */ }
  }, 400);
  return true;
}
