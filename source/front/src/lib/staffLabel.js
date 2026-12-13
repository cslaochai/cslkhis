/**
 * 岗位类别（sys_role.staff_type）：选人下拉按「岗位表→角色→类别」过滤，
 * 不用 sys_employee.emp_type —— 那是档案上的冗余分类，管理员、营养师都可能被标成“医生”。
 */
export const STAFF_TYPE_DOCTOR = 1;
export const STAFF_TYPE_NURSE = 2;
export const STAFF_TYPE_PHARMACY = 4;

/**
 * 人员选择框（医生 / 护士 / 编码员）统一文案：姓名（科室）。
 *
 * 工号是内部编号，选人时不看它；同名同姓靠科室区分。
 * 下拉、表格里的人员列共用这一份口径，避免各页各写一套括号。
 */
export function staffOptionLabel(name, deptName) {
    const text = name || '';
    return deptName ? `${text}（${deptName}）` : text;
}