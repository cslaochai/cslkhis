package com.his.common.constant;

import java.util.Set;

/**
 * 入出院作业岗位角色码（{@code sys_role.role_code}）。
 *
 * <p>为什么不能只靠 {@code ipd:inpatient:edit} 一把尺子：该码同时承担入院登记、换床、出院办理，
 * 住院处（本系统里由系统管理员兼办）与护士站都必须持有；系统管理员为应急处置还持有全量业务码。
 * 而「换床」「开出院」「打腕带」是临床科室的作业动作，运维岗只读 —— 与 {@link DoctorRoleConst}、
 * {@code com.his.patient.support.PatientTeamRoles} 同口径：持码 ≠ 该干这件事，两道闸
 * （权限码 + 岗位）都过才放行。
 *
 * <p>Controller 用 {@code "hasAuthority('...') and " + XXX_EXPR} 拼接，别在各处写死角色编码。
 */
public final class InpatientOpsRoleConst {

    /**
     * 科主任：可代主管医师办理出院
     */
    public static final String CHIEF_DOCTOR = "10037";

    /**
     * 换床、打印住院腕带：护理单元（护士 / 护士长）
     */
    public static final Set<String> BED_OPS_ROLES = Set.of("10014", "10021");

    /**
     * 出院办理：医师岗（医生 / 急诊医生 / 科主任）
     */
    public static final Set<String> DISCHARGE_ROLES = Set.of("10013", "10019", CHIEF_DOCTOR);

    /**
     * 跨医疗组换床（换床同时转组）：与 PatientTeamRoles.TEAM_EDIT_EXPR 同一批岗位 ——
     * 普通护士只换床，不能替患者改主管医师
     */
    public static final Set<String> TEAM_SWITCH_ROLES = Set.of("10013", "10021");

    /**
     * 预交金收退：住院收费窗口 + 护士站代收
     */
    public static final Set<String> PREPAY_ROLES = Set.of("10015", "10014", "10021");

    /**
     * 注解属性必须是编译期常量，所以 SpEL 片段按字面量再写一遍。
     * 与上面 {@code *_ROLES} 是同一份口径，改角色码时两边一起改（
     * {@code PatientTeamRoles.TEAM_EDIT_EXPR} 也是这个写法）。
     */
    public static final String BED_OPS_EXPR = "hasAnyAuthority('ROLE_10014','ROLE_10021')";

    public static final String DISCHARGE_EXPR = "hasAnyAuthority('ROLE_10013','ROLE_10019','ROLE_10037')";

    public static final String TEAM_SWITCH_EXPR = "hasAnyAuthority('ROLE_10013','ROLE_10021')";

    public static final String PREPAY_EXPR = "hasAnyAuthority('ROLE_10015','ROLE_10014','ROLE_10021')";

    private InpatientOpsRoleConst() {
    }
}
