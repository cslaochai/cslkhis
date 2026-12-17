/**
 * 入出院作业岗位（sys_role.role_code）—— 与后端
 * `com.his.common.constant.InpatientOpsRoleConst` 同一份口径。
 *
 * 为什么不只看按钮权限码：`ipd:inpatient:edit` 同时盖住入院登记、换床、出院办理，
 * 住院处（本系统里由系统管理员兼办）与护士站都必须持有；而换床、开出院、打腕带是
 * 临床科室的作业动作，运维岗只读。持码 ≠ 该干这件事，两道闸（权限码 + 岗位）都过才放行。
 */

/** 换床、打印住院腕带：护理单元（护士 / 护士长） */
export const BED_OPS_ROLES = ['10014', '10021']

/** 出院办理：医师岗（医生 / 急诊医生 / 科主任） */
export const DISCHARGE_ROLES = ['10013', '10019', '10037']

/** 跨医疗组换床（换床同时转组）：与后端 PatientTeamRoles 同一批岗位 */
export const TEAM_SWITCH_ROLES = ['10013', '10021']

/** 预交金收退：住院收费窗口 + 护士站代收 */
export const PREPAY_ROLES = ['10015', '10014', '10021']

/** 科主任：可代本科室主管医师办理出院 */
export const CHIEF_DOCTOR_ROLE = '10037'

/** 当前角色是否命中某一批岗位 */
export function hasAnyRole(roleCode, roles) {
  return roles.includes(String(roleCode || ''))
}
