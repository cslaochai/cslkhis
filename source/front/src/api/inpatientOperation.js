import request from './request'

// ==================== 住院手术闭环（P4.3：申请 → 排台 → 术前核对 → 完成 → 回写首页手术明细） ====================
// 约定：查询一律 GET，写操作一律 POST。
//
// 八条必须记住的口径：
// 1. 所有 ID 都是**字符串**：雪花ID 超过 JS 的 Number 安全整数范围，后端统一按字符串出参，
//    前端不要 Number() 转换，否则会静默丢精度（回头查详情必然「手术申请单不存在」）。
// 2. 「能否排台 / 核对 / 完成 / 取消 / 修改」由后端给的 canSchedule / canPreopCheck /
//    canFinish / canCancel / canEdit 决定，前端不要自己按 operationStatus 码值 switch。
// 3. 状态机：0-待排期 → 1-已排期 → 2-术前核对完成 → 3-已完成；0/1 → 4-已取消。
//    未排期不可核对、未核对不可完成、**核对完成后不可取消**（患者已进手术区流程）。
// 4. 排台会被后端校验「同手术间时段重叠」，撞台时返回的文案会点明和哪一台撞了 ——
//    直接展示即可，不要自己改写成「排台失败」。
// 5. **完成才回写**：一次事务里写 ①病案首页手术明细 ②record_type=5 手术记录病历，
//    两个ID回填到本单（operationId / recordId）。所以「已完成」必然有 recordNo 可看。
// 6. 首页记的是**实际做的**手术（actualOperationName），不是拟施 ——
//    与拟施不一致时以实际为准，这是防「只做探查却编切除术」的关键。
// 7. 病案首页表单**不能删除/覆盖**由本闭环回写的手术明细行（后端按 apply_id 区分），
//    要在首页改这台手术，得回到本页面改手术单。
// 8. 日期筛选传 `yyyy-MM-dd` 即可（后端会放宽到整天）；传 `yyyy-MM-dd HH:mm:ss` 则按精确时刻。

// 手术申请分页（admissionId / applyDeptId / surgeonId / operationStatus / operationRoom /
//             plannedDateFrom / plannedDateTo / keyword / unfinishedOnly）
export function getOperationApplyListPage(params) {
    return request.get('/patient/inpatient/operationApply/listPage', {params})
}

// 手术室公告屏（/board/or 墙屏、顶栏监控大屏）：全院今日台次，登录即可读。
// 与上面业务分页同一份出参，区别只在准入与数据口径（业务页按岗位科室收口）。
export function getBoardOperationApplyListPage(params) {
    return request.get('/patient/inpatient/operationApply/board/listPage', {params})
}

// 我的台次：主刀 / 助手 / 麻醉 / 巡回 / 洗手五类身份由后端按当前登录人自匹配，
// 前端不传 employeeId。date 传 yyyy-MM-dd，不传按今天。
export function getMyOperationCases(date) {
    return request.get('/patient/inpatient/operationApply/listMyCases', {params: {date}})
}

// 手术申请详情
export function getOperationApplyDetail(applyId) {
    return request.get('/patient/inpatient/operationApply/getDetailById', {params: {applyId}})
}

// 发起/修改手术申请（返回手术申请单号；修改仅限「待排期」）
export function saveOperationApply(data) {
    return request.post('/patient/inpatient/operationApply/save', data)
}

// 排台（占位：锁手术间与时段，24 小时内需审批并定版）
export function scheduleOperation(data) {
    return request.post('/patient/inpatient/operationApply/schedule', data)
}

// 排台人员候选（按申请单的申请科室 + 术式级别 + 技术授权收口：主刀/助手/麻醉/护士）
export function getOperationScheduleCandidates(applyId) {
    return request.get('/patient/inpatient/operationApply/scheduleCandidates', {params: {applyId}})
}

// 手术人员改派（换主刀/助手/麻醉/巡回/洗手护士，不动手术间与时段；reason 必填）
// roleType：1-主刀 2-助手 3-麻醉医师 4-巡回护士 5-洗手（器械）护士
// oldEmployeeId：助手改派时指定被替换的那一位；不传则新增一名助手
export function reassignOperationTeam(data) {
    return request.post('/patient/inpatient/operationApply/reassignTeam', data)
}

// 改派留痕（某台手术被换过谁、原因、谁操作的；医务科/病案质控审计用）
export function listOperationTeamChanges(applyId) {
    return request.get('/patient/inpatient/operationApply/listTeamChanges', {params: {applyId}})
}

// 审批（approvalLevel 1-科主任 / 2-医务科；approveResult 1-通过 2-驳回，驳回必须填 opinion）
export function approveOperation(data) {
    return request.post('/patient/inpatient/operationApply/approve', data)
}

// 排台定版（已占位→已定版；要求审批通过且已派麻醉医师）
export function confirmOperationSchedule(data) {
    return request.post('/patient/inpatient/operationApply/confirmSchedule', data)
}

// AI 排台建议（贪心+约束，只出建议不落库；采纳走 scheduleOperation）
export function aiSuggestOperationApply(date) {
    return request.post('/patient/inpatient/operationApply/aiSuggest', {date})
}

// 术前核对（已排期→术前核对完成；1/2/3/4 四项必核项缺一不可）
export function preopCheckOperation(data) {
    return request.post('/patient/inpatient/operationApply/preopCheck', data)
}

// 开台（术前核对完成后登记实际开始时间；不改状态，重复调用幂等）
export function startOperation(data) {
    return request.post('/patient/inpatient/operationApply/start', data)
}

// 手术完成（回写病案首页手术明细 + 手术记录病历）
export function finishOperation(data) {
    return request.post('/patient/inpatient/operationApply/finish', data)
}

// 取消手术（仅「待排期/已排期」；已核对不可取消）
export function cancelOperation(data) {
    return request.post('/patient/inpatient/operationApply/cancel', data)
}

// 未完成手术数（工作台角标）
export function getOperationUnfinishedCount(params) {
    return request.get('/patient/inpatient/operationApply/countUnfinished', {params})
}

// 已用过的手术间（下拉候选）
export function getOperationRoomList() {
    return request.get('/patient/inpatient/operationApply/room/selectList')
}

// 术前核对要点字典（渲染勾选框；含 required 标识）
export function getOperationCheckItems() {
    return request.get('/patient/inpatient/operationApply/checkItemList')
}

// 排台总表（某天 × 手术间矩阵；date 为空按今天，格式 yyyy-MM-dd）
export function getOperationScheduleMatrix(date) {
    return request.get('/patient/inpatient/operationApply/scheduleMatrix', {params: {date}})
}

// 手术间利用率（区间内各启用手术间台数/急诊/占用/利用率，末行全院合计；from/to 格式 yyyy-MM-dd）
export function getOperationRoomUtilization(from, to) {
    return request.get('/patient/inpatient/operationApply/roomUtilization', {params: {from, to}})
}

// ---------------- 手术间主数据（P134.1，排台总表的"台"） ----------------

// 全部手术间（含停用，管理页用；总表列只渲染启用中的）
export function getOperationRoomAll() {
    return request.get('/patient/inpatient/operationRoom/listAll')
}

// 启用中的手术间（带 roomCode / location / sortOrder；公告屏按 sortOrder 排序，别再按名称字符串比）
export function getOperationRoomEnabled() {
    return request.get('/patient/inpatient/operationRoom/selectList')
}

// 新增/修改手术间
export function saveOperationRoom(data) {
    return request.post('/patient/inpatient/operationRoom/upsert', data)
}

// 删除手术间（物理删；停用请改 status=0，别删）
export function deleteOperationRoom(roomId) {
    return request.delete('/patient/inpatient/operationRoom/deleteById', {params: {roomId}})
}

// ---------------- 手术间装备清单（WS/T 835 配置档位） ----------------

// 按手术间列出装备清单（档位升序、品目编号升序）
export function getRoomEquipmentList(roomId) {
    return request.get('/patient/inpatient/operationRoomEquipment/listByRoom', {params: {roomId}})
}

// 整份替换某间房的装备清单（清单是配置，不做行级增量）
export function saveRoomEquipmentBatch(data) {
    return request.post('/patient/inpatient/operationRoomEquipment/saveBatch', data)
}
