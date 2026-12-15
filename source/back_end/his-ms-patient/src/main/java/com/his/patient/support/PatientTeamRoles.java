package com.his.patient.support;

/**
 * 管床团队（主管医师 / 责任护士）维护岗：{@code sys_role.role_code}。
 *
 * <p>为什么不能只靠 {@code ipd:inpatient:edit} 一把尺子：该码同时承担入院登记、换床、出院办理，
 * 住院处（本系统里由系统管理员兼办）与护士站都必须持有；系统管理员为应急处置还持有全量业务码。
 * 可「变更主管医师」「结束责任护士关系」是临床科室的作业动作，运维岗与普通护士只读——
 * 与医保付费域 {@code MedpayRoles} 同口径（持码 ≠ 该干这件事），两道闸都过才放行。
 *
 * <p>Controller 注解用 {@link #TEAM_EDIT_EXPR} 拼接，别在各处写死角色编码。
 */
public final class PatientTeamRoles {

    /**
     * 医生：主管医师/主诊组长/协作关系的维护方
     */
    public static final String DOCTOR = "10013";

    /**
     * 护士长：责任护士关系的维护方（普通护士 10014 只读）
     */
    public static final String HEAD_NURSE = "10021";

    /**
     * 管床关系写接口的岗位限定片段，与权限码拼成
     * {@code hasAuthority('ipd:inpatient:edit') and hasAnyAuthority('ROLE_10013','ROLE_10021')}。
     */
    public static final String TEAM_EDIT_EXPR = "hasAnyAuthority('ROLE_" + DOCTOR + "','ROLE_" + HEAD_NURSE + "')";

    private PatientTeamRoles() {
    }
}
