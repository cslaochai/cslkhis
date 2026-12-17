/**
 * 员工档案（views/system/employee/**）共用的字典行取值口径与「员工类型 ↔ 职称/职位」收敛规则。
 *
 * 字典数据行的形状是 { dictValue, dictLabel }（后端 sys_dict_data），
 * 与 lib/dict.js 里那份 { label, value } 的静态常量表不是一个形状，所以单独一个函数。
 * 列表列与编辑表单都要用，留在页面里会让「新增/编辑」子组件各抄一份。
 */

/** 按 dictValue 取 dictLabel；空值显示「-」，字典里查不到时原样回显（脏码值看得见） */
export function getDictLabelByValue(options, value) {
    if (!value) return ''
    const item = options.find(item => item.dictValue === value)
    return item ? item.dictLabel : value
}

/** 员工类型码值（sys_employee.emp_type，与 DDL 列注释、EmployeeUpsertDTO 同一口径） */
export const EMP_TYPE = {
    DOCTOR: 1,
    NURSE: 2,
    CASHIER: 3,
    PHARMACIST: 4,
    ADMIN: 5,
    OTHER: 6,
}

/**
 * 职称码值 → 职称系列。码值来自 sys_dict_data（dict_type = sys_hospital_title）：
 * 1xx 医士/医师、2xx 中级、3xx 副高、4xx 正高（末位 1 医 2 药 3 护 4 技），
 * 5xx 是行政/营养/专科护士这类非卫技序列职称。
 */
const TITLE_SERIES = {
    // 医：医士、医师、主治（主管）医师、副主任医师、主任医师
    101: 'doctor', 102: 'doctor', 201: 'doctor', 301: 'doctor', 401: 'doctor',
    // 药：药士、药师、主管药师、副主任药师、主任药师
    103: 'pharmacy', 104: 'pharmacy', 202: 'pharmacy', 302: 'pharmacy', 402: 'pharmacy',
    // 护：护士、护师、主管护师、副主任护师、主任护师、专科护士、护士长
    105: 'nurse', 106: 'nurse', 203: 'nurse', 303: 'nurse', 403: 'nurse', 514: 'nurse', 515: 'nurse',
    // 技：技士、技师、主管技师、副主任技师、主任技师
    107: 'tech', 108: 'tech', 204: 'tech', 304: 'tech', 404: 'tech',
    // 营养师（临床营养科医师常用，随医生口径）
    508: 'doctor', 509: 'doctor', 510: 'doctor',
}

/**
 * 员工类型 → 允许的职称系列。
 *
 * 只约束「医护药」三个专业类型：医生不能挂护师/药师职称，护士不能挂医师/技师职称，药剂师不能挂医师/护师职称。
 * 收费员/管理员/其他不限——管理员常由护理部、医务科的人兼，职称保留原专业系列是正常人事事实
 * （护理部主任的职称就是主任护师）。该规则与后端 SysEmployeeServiceImpl 的写入校验同源，改一处必须同步另一处。
 */
const TITLE_SERIES_BY_EMP_TYPE = {
    [EMP_TYPE.DOCTOR]: ['doctor'],
    [EMP_TYPE.NURSE]: ['nurse'],
    [EMP_TYPE.PHARMACIST]: ['pharmacy'],
}

/** 某员工类型下该职称是否可选（类型为空/不限类型时全放行） */
export function isTitleAllowedForEmpType(empType, titleValue) {
    const allow = TITLE_SERIES_BY_EMP_TYPE[empType]
    if (!allow || !titleValue) return true
    const series = TITLE_SERIES[Number(titleValue)]
    // 5xx 行政序列职称（科员/工程师/会计师/编码员…）不属于任何专业系列，不参与收敛
    if (!series) return true
    return allow.includes(series)
}

/** 职称下拉候选：选了大类之后只留同系列职称 + 行政序列（5xx），其余不渲染 */
export function filterTitleOptions(empType, options) {
    if (!TITLE_SERIES_BY_EMP_TYPE[empType]) return options
    return options.filter(item => isTitleAllowedForEmpType(empType, item.dictValue))
}

/**
 * 职位码值 → 岗位大类。码值来自 sys_dict_data（dict_type = hospital_position）。
 * 1-6/31 临床医师岗、7-15 护理岗、16-20+28 医技药剂岗、21-30+32~47 职能与其他。
 */
const POSITION_GROUP = {
    1: 'clinic', 2: 'clinic', 3: 'clinic', 4: 'clinic', 5: 'clinic', 6: 'clinic', 31: 'clinic',
    7: 'nursing', 8: 'nursing', 9: 'nursing', 10: 'nursing', 11: 'nursing',
    12: 'nursing', 13: 'nursing', 14: 'nursing', 15: 'nursing',
    16: 'tech', 17: 'tech', 18: 'tech', 19: 'tech', 20: 'tech', 28: 'tech',
    21: 'admin', 22: 'admin', 23: 'admin', 24: 'admin', 25: 'admin', 26: 'admin', 27: 'admin',
    29: 'admin', 30: 'admin', 32: 'admin', 33: 'admin', 34: 'tech', 35: 'admin', 36: 'clinic',
    37: 'tech', 38: 'tech', 39: 'admin', 40: 'admin', 41: 'admin', 42: 'admin', 43: 'admin',
    44: 'admin', 45: 'admin', 46: 'admin', 47: 'admin',
}

/**
 * 员工类型 → 允许的岗位大类。
 *
 * 医生可兼职能岗（院领导、科主任、医务科、专业组组长）；
 * 护士止于护理岗与护理管理相关职能岗；药剂师在医技药剂岗。
 * 收费员/管理员/其他不收敛：他们的职位本身就是行政/支援岗。
 */
const POSITION_GROUP_BY_EMP_TYPE = {
    [EMP_TYPE.DOCTOR]: ['clinic', 'tech', 'admin'],
    [EMP_TYPE.NURSE]: ['nursing', 'admin'],
    [EMP_TYPE.PHARMACIST]: ['tech', 'admin'],
}

/** 某员工类型下该职位是否可选 */
export function isPositionAllowedForEmpType(empType, positionValue) {
    const allow = POSITION_GROUP_BY_EMP_TYPE[empType]
    if (!allow || !positionValue) return true
    const group = POSITION_GROUP[Number(positionValue)]
    if (!group) return true
    return allow.includes(group)
}

/** 职位下拉候选：按岗位大类收敛，护理岗不会出现在医生类型的候选里 */
export function filterPositionOptions(empType, options) {
    if (!POSITION_GROUP_BY_EMP_TYPE[empType]) return options
    return options.filter(item => isPositionAllowedForEmpType(empType, item.dictValue))
}
