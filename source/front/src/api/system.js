import request from './request'

// ========== 药品管理 ==========

export function getDrugSelectList(params) {
    return request.get('/system/drug/selectList', {params})
}

export function getInspectionSelectList() {
    return request.get('/system/medical-item/inspection/selectList')
}

export function getLaboratorySelectList() {
    return request.get('/system/medical-item/laboratory/selectList')
}

// ========== 科室管理 ==========

// 查询科室列表（分页）
export function getDepartmentList(params) {
    return request.post('/system/department/listPage', params)
}

// 查询科室树（左栏导航树专用；下拉候选一律走 selectTree / loadDeptTreeOptions）
export function getDepartmentTree() {
    return request.get('/system/department/tree')
}

/**
 * 科室树形下拉：出参为嵌套树，节点自带 disabled/disabledReason，可选规则由服务端按 mode 标注。
 * @param {Object} params { scope, deptType, nodeType, mode: 'LEAF'|'TREE'|'ORG' }
 */
export function getDepartmentSelectTree(params = {}) {
    return request.get('/system/department/selectTree', {params})
}

// 获取科室详情
export function getDepartmentDetail(id) {
    return request.get('/system/department/getById', {params: {deptId: id}})
}

// 新增科室
export function createDepartment(data) {
    return request.post('/system/department/departmentUpsert', data)
}

// 修改科室
export function updateDepartment(data) {
    return request.post('/system/department/departmentUpsert', data)
}

// 删除科室
export function deleteDepartment(id) {
    return request.delete('/system/department/deleteById', {params: {deptId: id}})
}

// ========== 诊室管理 ==========

// 查询诊室列表（分页）
export function getClinicRoomList(params) {
    return request.post('/system/clinicRoom/listPage', params)
}

// 查询诊室列表（不分页）
export function getClinicRoomListAll(params) {
    return request.post('/system/clinicRoom/list', params)
}

// 获取诊室详情
export function getClinicRoomDetail(id) {
    return request.get('/system/clinicRoom/getById', {params: {roomId: id}})
}

// 新增诊室
export function createClinicRoom(data) {
    return request.post('/system/clinicRoom/clinicRoomUpsert', data)
}

// 修改诊室
export function updateClinicRoom(data) {
    return request.post('/system/clinicRoom/clinicRoomUpsert', data)
}

// 删除诊室
export function deleteClinicRoom(id) {
    return request.delete('/system/clinicRoom/deleteById', {params: {roomId: id}})
}

// ========== 员工管理 ==========

// 查询员工列表
export function getEmployeeList(params) {
    return request.get('/system/employee/selectList', {params})
}

// 查询员工列表
export function getEmployeeListPage(params) {
    return request.get('/system/employee/listPage', {params})
}

// 获取员工详情
export function getEmployeeDetail(id) {
    return request.get('/system/employee/getById', {params: {id}})
}

// 获取当前登录员工详情（含签名笔迹，employeeId 由后端从 token 取；非员工账号返回 data=null）
export function getEmployeeCurrent() {
    return request.get('/system/employee/current')
}

// 新增员工
export function createEmployee(data) {
    return request.post('/system/employee/employeeUpsert', data)
}

// 修改员工
export function updateEmployee(data) {
    return request.post('/system/employee/employeeUpsert', data)
}

// 删除员工
export function deleteEmployee(id) {
    return request.delete('/system/employee/deleteById', {params: {id}})
}

// 办理离职/退休：停用账号 + 吊销有效签名证书 + 通知医务科备案
export function leaveEmployee(data) {
    return request.post('/system/employee/leave', data)
}

// 岗位调配：只整体替换某员工的岗位，不更新档案其他字段
export function saveEmployeePosts(data) {
    return request.post('/system/employee/postsUpsert', data)
}

// 签名笔迹：只更新某员工的手写签名图样，不更新档案其他字段
export function saveEmployeeSign(data) {
    return request.post('/system/employee/signUpsert', data)
}

// ========== 员工资格证书 ==========

// 查询某员工的资格证书列表
export function getEmployeeQualificationList(params) {
    return request.get('/system/employee/qualification/listByEmployee', {params})
}

// 批量保存资格证书（一个人的多本证书一次提交，展开与事务在后端）
export function upsertEmployeeQualificationBatch(data) {
    return request.post('/system/employee/qualification/qualificationBatchUpsert', data)
}

// 删除资格证书
export function deleteEmployeeQualification(id) {
    return request.delete('/system/employee/qualification/deleteById', {params: {id}})
}

// 资格证书换证登记（更新证书当前信息并写入换证记录）
export function renewEmployeeQualification(data) {
    return request.post('/system/employee/qualification/renew', data)
}

// 查询资格证书换证记录
export function getEmployeeQualificationRenewals(qualificationId) {
    return request.get('/system/employee/qualification/renewalList', {params: {qualificationId}})
}

// ========== 字典管理 ==========

// 查询字典类型列表
export function getDictTypeList() {
    return request.get('/system/dict/type/selectList')
}

// 新增字典类型
export function createDictType(data) {
    return request.post('/system/dict/typeUpsert', data)
}

// 修改字典类型
export function updateDictType(data) {
    return request.post('/system/dict/typeUpsert', data)
}

// 删除字典类型
export function deleteDictType(id) {
    return request.delete('/system/dict/type/deleteById', {params: {typeId: id}})
}

// 业务下拉只展示启用项（status=1）；后端 selectList 按缓存返回全量（含停用），
// 这里统一过滤掉明确停用（status=0）的字典项；字典管理页走分页接口，不受影响。
const isDictEnabled = d => d && d.status !== 0 && d.status !== '0'

// 查询字典数据列表
export function getDictDataList(dictTypes) {
    return request.post('/system/dict/data/selectList', {dictTypes}).then(res => {
        if (res && res.code === 200 && Array.isArray(res.data)) {
            res.data = res.data.filter(isDictEnabled)
        }
        return res
    })
}

// 批量获取字典数据（后端返回按类型分组的数组，这里还原为视图使用的对象结构）
export function getDictDataMapList(dictTypes) {
    return request.post('/system/dict/data/selectGroup', {dictTypes}).then(res => {
        if (res && res.code === 200 && Array.isArray(res.data)) {
            const map = {}
            res.data.forEach(group => {
                map[group.dictType] = (group.dataList || []).filter(isDictEnabled)
            })
            return {...res, data: map}
        }
        return res
    })
}

// 新增字典数据
export function createDictData(data) {
    return request.post('/system/dict/dataUpsert', data)
}

// 修改字典数据
export function updateDictData(data) {
    return request.post('/system/dict/dataUpsert', data)
}

// 删除字典数据
export function deleteDictData(id) {
    return request.delete('/system/dict/data/deleteById', {params: {dataId: id}})
}

// ========== 用户管理 ==========

// 获取登录口令加密公钥（SM2，匿名接口）
export function getPublicKey() {
    return request.get('/auth/publicKey')
}

// 用户登录
export function login(data) {
    return request.post('/auth/login', data)
}

// 获取当前用户信息
export function getUserInfo() {
    return request.get('/auth/info')
}

// 获取当前用户的岗位列表（角色 × 科室），取代旧的 /auth/getDepts
export function getPostList() {
    return request.get('/auth/postList')
}

// 用户登出
export function logout() {
    return request.post('/auth/logout')
}

// 查询用户列表
export function getUserList(params) {
    return request.post('/system/user/listPage', params)
}

// 获取用户详情
export function getUserDetail(id) {
    return request.get('/system/user/getById', {params: {id}})
}

// 本人档案（手机号/身份证/邮箱由后端脱敏，只读展示用；不含编辑回显口径）
export function getSelfProfile() {
    return request.get('/system/user/selfProfile')
}

// 新增用户
export function createUser(data) {
    return request.post('/system/user/userUpsert', data)
}

// 修改用户
export function updateUser(data) {
    return request.post('/system/user/userUpsert', data)
}

// 删除用户
export function deleteUser(id) {
    return request.delete('/system/user/deleteById', {params: {userId: id}})
}

// 重置密码
export function resetPassword(userId) {
    return request.post('/system/user/resetPassword', {userId})
}


// 修改密码
export function changePassword(data) {
    return request.post('/auth/changePassword', data)
}

// 切换岗位（角色 + 科室成对切换）：后端只认 sys_employee_post 里真实存在的组合，
// 不允许「医生切到骨科、药剂师也切到骨科」这种两边分别拼出来的身份
export function switchPost(data) {
    return request.post('/auth/switchPost', data)
}

// ========== 角色管理 ==========

// 查询角色列表
export function getRoleListPage(params) {
    return request.post('/system/role/listPage', params)
}

// 角色下拉（全岗位通用，只要求登录）
export function getRoleList(params) {
    return request.post('/system/role/selectList', params)
}

// 获取角色详情
export function getRoleDetail(id) {
    return request.get('/system/role/getById', {params: {roleId: id}})
}

// 新增角色
export function createRole(data) {
    return request.post('/system/role/roleUpsert', data)
}

// 修改角色
export function updateRole(data) {
    return request.post('/system/role/roleUpsert', data)
}

// 删除角色
export function deleteRole(id) {
    return request.delete('/system/role/deleteById', {params: {roleId: id}})
}

// 查询角色已配置的菜单ID（权限树回显用）
export function getRoleMenuIds(roleId) {
    return request.get('/system/role/getMenuIds', {params: {roleId}})
}

// 保存角色菜单权限（整表替换：以传入 menuIds 为该角色最终权限）
export function saveRoleMenu(data) {
    return request.post('/system/role/saveRoleMenu', data)
}

// 一键刷新全部角色的权限缓存：清掉全部角色权限缓存与全部账号身份缓存（覆盖直接改库 / TTL 未到期场景）
// 后端按操作人做 30 秒防重，连点只生效一次
export function refreshAllRolePermissionCache() {
    return request.post('/system/role/refreshAllPermissionCache')
}

// ========== 菜单管理 ==========

// 查询菜单树
export function getMenuTree() {
    return request.get('/system/menu/tree')
}

// 获取当前用户菜单（按当前角色过滤）
export function getUserMenus() {
    return request.get('/system/menu/userMenus')
}

// 当前角色的权限码（含 is_visible=0 的按钮行）：前端 hasPermission / v-perm 的唯一来源
export function getUserPerms() {
    return request.get('/system/menu/userPerms')
}

// 获取菜单详情
export function getMenuDetail(id) {
    return request.get('/system/menu/getById', {params: {menuId: id}})
}

// 新增菜单
export function createMenu(data) {
    return request.post('/system/menu/menuUpsert', data)
}

// 修改菜单
export function updateMenu(data) {
    return request.post('/system/menu/menuUpsert', data)
}

// 删除菜单
export function deleteMenu(id) {
    return request.delete('/system/menu/deleteById', {params: {menuId: id}})
}

// ========== 参数配置 ==========

// 获取医院基础信息（sys_config: hospital.* 键）
export function getHospitalConfig() {
    return request.get('/system/config/hospitalInfo')
}

// 保存医院基础信息
export function saveHospitalConfig(data) {
    return request.post('/system/config/hospitalUpsert', data)
}

// 获取急诊参数（sys_config: emergency.* 键）
export function getEmergencyConfig() {
    return request.get('/system/config/emergencyInfo')
}

// 保存急诊参数
export function saveEmergencyConfig(data) {
    return request.post('/system/config/emergencyUpsert', data)
}

// 获取检验危急值参数（sys_config: lab.* 键）
export function getLabCriticalConfig() {
    return request.get('/system/config/labCriticalInfo')
}

// 保存检验危急值参数
export function saveLabCriticalConfig(data) {
    return request.post('/system/config/labCriticalUpsert', data)
}

// 获取住院/床位/转诊/住院证参数（sys_config: inpatient.* / duty.coord.* / bed.* / admission_order.* 键）
export function getInpatientConfig() {
    return request.get('/system/config/inpatientInfo')
}

// 保存住院/床位/转诊/住院证参数
export function saveInpatientConfig(data) {
    return request.post('/system/config/inpatientUpsert', data)
}

// 获取电子签名/可信时间戳参数（sys_config: sign.* 键）
export function getSignConfig() {
    return request.get('/system/config/signInfo')
}

// 保存电子签名/可信时间戳参数
export function saveSignConfig(data) {
    return request.post('/system/config/signUpsert', data)
}

// 获取住院欠费管控阈值（sys_config: charge.arrears.* 键，提醒与停费闸门共用同一组参数）
export function getArrearsConfig() {
    return request.get('/system/config/arrearsInfo')
}

// 保存住院欠费管控阈值（预警线 ≤ 停费线）
export function saveArrearsConfig(data) {
    return request.post('/system/config/arrearsUpsert', data)
}

// 获取 DRG 结算默认版本（走 /report/drg/version，读取 sys_config + Redis 生效值）
export function getDrgDefaultVersion() {
    return request.get('/report/drg/version')
}

// 设置 DRG 结算默认版本（写 sys_config + Redis，下次默认即生效）
export function saveDrgDefaultVersion(version) {
    return request.post('/report/drg/version', null, {params: {version}})
}

// ========== 消息通知 ==========

// 查询未读消息数量
export function getUnreadCount() {
    return request.get('/system/message/unread/count')
}

// 查询消息列表
export function getMessageList(params) {
    return request.get('/system/message/listPage', { params })
}

// 标记消息已读
export function readMessage(messageId) {    return request.post('/system/message/read', null, {params: {messageId}})
}

// 办结待办消息（业务已在别处办完、收件箱这条催办还挂着时用；只改本人名下这一条）
export function closeTodoMessage(messageId) {
    return request.post('/system/message/closeTodo', null, {params: {messageId}})
}

// ========== ICD-10编码 ==========

// 搜索ICD-10编码
export function searchIcd10(keyword) {
    return request.get('/system/icd10/selectList', {params: {keyword, limit: 50}})
}

// 智能预测ICD-10编码
export function predictIcd10(data) {
    return request.post('/system/icd10/predict', data)
}

// 编码字典页：ICD-10 诊断码分页（含停用行）
export function getIcd10Page(params) {
    return request.get('/system/icd10/listPage', {params})
}

// 编码字典页：新增/修改诊断码（新增和修改同一接口、同一个 :add 权限码）
export function upsertIcd10(data) {
    return request.post('/system/icd10/upsert', data)
}

// 编码字典页：删除诊断码（逻辑删，历史诊断按名称快照渲染）
export function deleteIcd10ById(id) {
    return request.delete('/system/icd10/deleteById', {params: {id}})
}

// ========== 手术操作编码（ICD-9-CM-3） ==========

// 搜索手术操作编码
export function searchOperationIcd(keyword, limit = 50) {
    return request.get('/system/icd9cm3/selectList', {params: {keyword, limit}})
}

// 编码字典页：手术操作码分页（含停用行）
export function getIcd9cm3Page(params) {
    return request.get('/system/icd9cm3/listPage', {params})
}

// 编码字典页：新增/修改术式码（新增和修改同一接口、同一个 :add 权限码）
export function upsertIcd9cm3(data) {
    return request.post('/system/icd9cm3/upsert', data)
}

// 编码字典页：删除术式码（物理删，唯一键 uk_op_code 不含 del_flag）
export function deleteIcd9cm3ById(id) {
    return request.delete('/system/icd9cm3/deleteById', {params: {id}})
}

// ========== ICD 医保贯标对照 ==========

// 编码字典页「医保对照」页签：临床码 → 医保版贯标码分页
export function getIcdMappingPage(params) {
    return request.get('/system/icdMapping/listPage', {params})
}

// 待维护清单：病案首页真实在用、但还没维护对照的码（按使用次数倒排）
export function getIcdMappingPendingPage(params) {
    return request.get('/system/icdMapping/pendingPage', {params})
}

// 码表全量台账：逐条列出码表里的码并挂对照，未维护的行没有 mappingId
export function getIcdLedgerPage(params) {
    return request.get('/system/icdMapping/listLedger', {params})
}

// 码表对照覆盖率（诊断/手术两张表的总数、已维护、未维护）
export function getIcdCoverage() {
    return request.get('/system/icdMapping/coverage')
}

// 新增/修改一条对照（人工录入即视为已核对）
export function upsertIcdMapping(data) {
    return request.post('/system/icdMapping/upsert', data)
}

// 批量导入对照（CSV 文本：每行「临床码,医保码[,关系]」）
export function importIcdMapping(data) {
    return request.post('/system/icdMapping/importCsv', data)
}

// 删除一条对照（物理删：唯一键不含 del_flag）
export function deleteIcdMappingById(id) {
    return request.delete('/system/icdMapping/deleteById', {params: {id}})
}

// ========== 检查检验项目 ==========

// 查询检查项目列表
export function getInspectionItemList(params) {
    return request.post('/system/medical-item/inspectionListPage', params)
}

// 搜索检查项目：与全量下拉同一个 selectList 接口，传 keyword/limit 即关键字检索
export function searchInspectionItem(keyword) {
    return request.get('/system/medical-item/inspection/selectList', {params: {keyword, limit: 50}})
}

// 获取检查项目详情
export function getInspectionItemDetail(id) {
    return request.get('/system/medical-item/inspection/getById', {params: {id}})
}

// 新增检查项目
export function createInspectionItem(data) {
    return request.post('/system/medical-item/inspectionUpsert', data)
}

// 修改检查项目
export function updateInspectionItem(data) {
    return request.post('/system/medical-item/inspectionUpsert', data)
}

// 删除检查项目
export function deleteInspectionItem(id) {
    return request.delete('/system/medical-item/inspection/deleteById', {params: {id}})
}

// 查询检验项目列表
export function getLaboratoryItemList(params) {
    return request.post('/system/medical-item/laboratoryListPage', params)
}

// 搜索检验项目：与全量下拉同一个 selectList 接口，传 keyword/limit 即关键字检索
export function searchLaboratoryItem(keyword) {
    return request.get('/system/medical-item/laboratory/selectList', {params: {keyword, limit: 50}})
}

// 获取检验项目详情
export function getLaboratoryItemDetail(id) {
    return request.get('/system/medical-item/laboratory/getById', {params: {id}})
}

// 新增检验项目
export function createLaboratoryItem(data) {
    return request.post('/system/medical-item/laboratoryUpsert', data)
}

// 修改检验项目
export function updateLaboratoryItem(data) {
    return request.post('/system/medical-item/laboratoryUpsert', data)
}

// 删除检验项目
export function deleteLaboratoryItem(id) {
    return request.delete('/system/medical-item/laboratory/deleteById', {params: {id}})
}

// ==================== 检验项目明细 ====================

// 获取检验项目明细列表
export function getLaboratoryItemDetailList(laboratoryItemId) {
    return request.get('/system/medical-item/laboratory/detail/list', {params: {laboratoryItemId}})
}

// 新增检验项目明细
export function createLaboratoryItemDetail(data) {
    return request.post('/system/medical-item/laboratory/detailUpsert', data)
}

// 修改检验项目明细
export function updateLaboratoryItemDetail(data) {
    return request.post('/system/medical-item/laboratory/detailUpsert', data)
}

// 删除检验项目明细
export function deleteLaboratoryItemDetail(id) {
    return request.delete('/system/medical-item/laboratory/detail/deleteById', {params: {id}})
}

// ========== 患者标签管理 ==========

// 查询患者标签列表
export function getPatientTagList(params) {
    return request.post('/system/patientTag/listPage', params)
}

// 查询患者标签列表（不分页）
export function getPatientTagListAll(params) {
    return request.post('/system/patientTag/list', params)
}

// 新增患者标签
export function createPatientTag(data) {
    return request.post('/system/patientTag/patientTagUpsert', data)
}

// 修改患者标签
export function updatePatientTag(data) {
    return request.post('/system/patientTag/patientTagUpsert', data)
}

// 删除患者标签
export function deletePatientTag(id) {
    return request.delete('/system/patientTag/deleteById', {params: {tagId: id}})
}

// ==================== 病区管理（病区-科室多对多） ====================

// 分页查询病区（deptId 过滤走多对多，含跨科收治的病区）
export function getWardListPage(params) {
    return request.post('/system/ward/listPage', params)
}

// 查询病区列表（不分页）
export function getWardList(params) {
    return request.post('/system/ward/list', params)
}

// 病区下拉：传 deptId 返回该科室可收治的病区，不传返回全部启用病区
export function getWardSelectList(deptId) {
    return request.get('/system/ward/selectList', {params: {deptId}})
}

// 病区详情（含收治科室清单与专科优先床数）
export function getWardDetail(wardId) {
    return request.get('/system/ward/getById', {params: {wardId}})
}

// 新增或修改病区
export function saveWard(data) {
    return request.post('/system/ward/wardUpsert', data)
}

// 删除病区（有病床/在院患者/挂人时被拦下，提示改为停用）
export function deleteWard(wardId) {
    return request.delete('/system/ward/deleteById', {params: {wardId}})
}

// ==================== 医疗组 / 主诊组 ====================

// 分页查询医疗组
export function getMedGroupListPage(params) {
    return request.post('/system/medGroup/listPage', params)
}

// 医疗组下拉：传 deptId 只返回该科室的医疗组
export function getMedGroupSelectList(deptId) {
    return request.get('/system/medGroup/selectList', {params: {deptId}})
}

// 医疗组详情
export function getMedGroupDetail(id) {
    return request.get('/system/medGroup/getById', {params: {id}})
}

// 新增或修改医疗组
export function saveMedGroup(data) {
    return request.post('/system/medGroup/medGroupUpsert', data)
}

// 删除医疗组（组内还有医师时被拦下）
export function deleteMedGroup(id) {
    return request.delete('/system/medGroup/deleteById', {params: {id}})
}

// ==================== 诊疗科目映射（病案首页/卫统/医保上报的标准科别） ====================

// 诊疗科目树（一级 + 二级），带已映射科室数
export function getMedSubjectTree() {
    return request.get('/system/medSubject/tree')
}

// 新增或修改诊疗科目
export function saveMedSubject(data) {
    return request.post('/system/medSubject/subjectUpsert', data)
}

// 删除诊疗科目（被科室引用或还有二级科目时被拦下）
export function deleteMedSubject(id) {
    return request.delete('/system/medSubject/deleteSubject', {params: {id}})
}

// 某科室的诊疗科目对照（整单替换：传什么就是什么）
export function getDeptSubjectMap(deptId) {
    return request.get('/system/medSubject/deptMap', {params: {deptId}})
}

// 保存某科室的诊疗科目对照
export function saveDeptSubjectMap(deptId, items) {
    return request.post('/system/medSubject/deptMapUpsert', {deptId, items})
}

// 反向：某科目被哪些科室当主科目用
export function getDeptMapBySubject(subjectCode) {
    return request.get('/system/medSubject/deptMapBySubject', {params: {subjectCode}})
}

// 已配过上报科目的科室ID（前端区分可维护节点 / 只读分组节点）
export function getMappedDeptIds() {
    return request.get('/system/medSubject/mappedDeptIds')
}

// 还没配科目的临床科室（数据治理待办）
export function getUnmappedDepts() {
    return request.get('/system/medSubject/unmappedDepts')
}
