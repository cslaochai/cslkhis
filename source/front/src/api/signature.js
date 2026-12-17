import request from './request'

/**
 * 电子签名与时间戳（P5.5）
 *
 * 口径（写在这里，视图层不再各写一套）：
 * 1. **签名是证据，不是状态**。一条签名落库后只增不改不删；作废是"追加作废信息"，
 *    历史行、历史的签名值、历史的被签内容快照全部保留。所以列表接口默认会带出已作废的签名，
 *    `signStatus` 是筛选条件而不是"过滤掉作废"的开关。
 * 2. **验签结论拆成两个断言**：`signatureValid`（签名值本身能不能验通 —— false 表示证据被换过）
 *    与 `contentMatched`（当前内容摘要 == 签名时摘要 —— false 表示签名后内容被改过）。
 *    绝对不要合成一个"通过/不通过"布尔值：两者的性质与处理方式完全不同。
 * 3. **签名时间取本机时钟**，由 `timeSource` / `timeSourceText` / `timeSourceNote` 如实给出，**不得**对外表述为可信时间。
 * 4. **证书是院内托管的**，不是 CA 签发的。`certTrustNote` 说明信任级别，
 *    `issuedMode`=2 表示自动签发，信任级别低于人工签发，页面上要能看出来。
 * 5. 所有 ID 都是字符串（雪花ID），**不要 Number()**。
 */

// ---------------- 签名记录 ----------------

// 签名记录分页（bizType / signScene / signStatus / verifyStatus / timeSource / bizId / signerId / bizNo / keyword / beginTime / endTime 可空）
export function getSignatureList(params) {
    return request.get('/emr/signature/listPage', {params})
}

// 签名详情（含被签内容快照全文）
export function getSignatureDetail(id) {
    return request.get('/emr/signature/getById', {params: {id}})
}

// 签名概览（有效/作废/未校验/验签失败 + 各类型覆盖率 + 时间来源与证书信任说明）
export function getSignatureSummary() {
    return request.get('/emr/signature/summary')
}

// 下拉选项（对象类型 / 场景 / 签名状态 / 验签状态 / 时间来源 / 证书状态 / 签发方式）
export function getSignatureQueryOptions() {
    return request.get('/emr/signature/queryOptions')
}

// 按 ID 验签（写库：会回写核查结果）
export function verifySignature(signId) {
    return request.post('/emr/signature/verify', {signId})
}

// 二进制 ZIP 下载：原生 fetch 带 token，绕开 JSON 响应拦截器；从 Content-Disposition 取文件名
async function downloadZip(url, fallbackName) {
    const token = localStorage.getItem('token')
    const res = await fetch(url, {
        headers: {Authorization: token ? `Bearer ${token}` : ''}
    })
    if (!res.ok) {
        let message = '导出失败'
        try {
            const errBody = await res.json()
            message = errBody?.message || message
        } catch (e) {
            // 非 JSON 错误响应，保留兜底文案
        }
        throw new Error(message)
    }
    const disposition = res.headers.get('Content-Disposition') || ''
    const star = /filename\*=UTF-8''([^;]+)/i.exec(disposition)
    const plain = /filename="?([^";]+)"?/i.exec(disposition)
    let fileName = fallbackName
    if (star) {
        try {
            fileName = decodeURIComponent(star[1])
        } catch (e) {
            console.error('解析下载文件名失败', e)
        }
    } else if (plain) {
        fileName = plain[1]
    }
    const blob = await res.blob()
    const urlObj = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = urlObj
    a.download = fileName
    document.body.appendChild(a)
    a.click()
    document.body.removeChild(a)
    URL.revokeObjectURL(urlObj)
}

// 导出签名证据包 ZIP（二进制流）：清单 + 快照 + 签名值 + 公钥/证书/链 + 本次核验报告，供第三方离线复算
export async function downloadEvidencePackage(signId) {
    await downloadZip(`/api/emr/signature/evidencePackage?id=${signId}`, `evidence-${signId}.zip`)
}

// 导出证书信任材料包 ZIP：叶子证书、签发链、公钥、CA 签发记录、证书状态、链校验报告与缺口说明
export async function downloadCertTrustPackage(certId) {
    await downloadZip(`/api/emr/signCert/trustPackage?id=${certId}`, `cert-trust-${certId}.zip`)
}

// 按对象验签（含已作废签名）
export function verifySignatureByBiz(bizType, bizId) {
    return request.post('/emr/signature/verifyByBiz', {bizType, bizId})
}

// 作废签名（必须写理由；不改历史行，只追加作废信息并解除内容锁定）
export function invalidateSignature(signId, reason) {
    return request.post('/emr/signature/invalidate', {signId, reason})
}

// ---------------- 医生自助补签（仅本人名下未签对象） ----------------

// 我的待补签：只返回当前登录医生本人书写、尚未电子签名的病历/处方/检查检验申请单
export function getMyPendingSigns() {
    return request.get('/emr/signature/myPending')
}

// 医生自助补签：服务端校验对象归属本人，签名人强制本人；必须写原因并输入签名 PIN
export function makeupSign(params) {
    return request.post('/emr/signature/myMakeup', params)
}

// ---------------- 签名证书（CA 线下人工签发） ----------------

// 证书分页
export function getSignCertList(params) {
    return request.get('/emr/signCert/listPage', {params})
}

// 证书详情（含公钥 PEM 与指纹）
export function getSignCertDetail(id) {
    return request.get('/emr/signCert/getById', {params: {id}})
}

// 生成签名密钥对（在线申请：自动提交 CA；未接入时返回线下申请单）
export function keygenSignCert(params) {
    return request.post('/emr/signCert/keygen', params)
}

// CA 通道状态（在线申请是否启用、接入凭证是否配置完整）
export function getSignCaStatus() {
    return request.get('/emr/signCert/caStatus')
}

// 一张证书的 CA 申请流水（第几次申请、走到哪一步、提交/审核/签发/回填时刻与 CA 说明）
export function getSignCertCaApplyList(certId) {
    return request.get('/emr/signCert/caApplyList', {params: {certId}})
}

// 提交/重试 CA 在线申请（已提交待审核时等价于刷新，不重复建单）
export function submitSignCaApply(certId) {
    return request.post('/emr/signCert/caSubmit', {certId})
}

// 上传 CA 系统导出的证书文件回填证书：后端按内容嗅探（.pem/.crt/.cer/.der 直接解析，
export function bindSignCertFile(formData) {
    return request.post('/emr/signCert/bindFile', formData, {
        headers: {'Content-Type': 'multipart/form-data'}
    })
}

// 吊销证书（必须写理由；吊销不删行）
export function revokeSignCert(certId, reason) {
    return request.post('/emr/signCert/revoke', {certId, reason})
}

// 吊销前影响面（该医师未签病历/处方/检查/检验数量 + 证书使用情况）
export function getSignCertRevokeImpact(certId) {
    return request.get('/emr/signCert/revokeImpact', {params: {certId}})
}

// 签名资格复核：待处理列表（人事异动把签名岗换成非签名岗时生成）
export function getSignQualReviewList() {
    return request.get('/sign/qualReview/listPending')
}

// 处理签名资格复核：action 1-保留证书 2-吊销证书（吊销必须带理由）
export function handleSignQualReview(data) {
    return request.post('/sign/qualReview/handle', data)
}

// 按员工查签名证书（员工管理「数字证书」只读弹框用；无证书返回空）
export function getSignCertByEmp(empId) {
    return request.get('/emr/signCert/getByEmp', {params: {empId}})
}

// 员工证书操作时间线（CA申请流水+吊销事件，按时间倒序）：全局查看某员工的证书履历
export function getSignCertEmpTimeline(empId) {
    return request.get('/emr/signCert/empTimeline', {params: {empId}})
}

// 本人签名预检：当前登录人能不能电子签名、要不要输 PIN、不能签的原因
export function getSignPreCheck() {
    return request.get('/emr/signCert/preCheck')
}

// 本人修改签名PIN：验当前口令后换成新口令（首次软签前把建号下发的初始口令换掉）
export function changeSignPin(params) {
    return request.post('/emr/signCert/changePin', params)
}
