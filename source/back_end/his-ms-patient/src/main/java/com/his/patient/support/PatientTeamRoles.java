package com.his.patient.support;

/**
 * 管床团队（主管医师 / 责任护士）维护岗：{@code sys_role.role_code}。
 *
 * <p>为什么不能只靠 {@code ipd:inpatient:edit} 一把尺子：该码同时承担入院登记、换床、出院办理，
 * 住院处（本系统里由系统管理员兼办）与护士站都必须持有。可「变更主管医师」「变更责任护士」是两条
 * 不同的临床管理线，必须分权，不能任意医师/护士都能改：
 * <ul>
 *   <li>主管医师/主诊组长/协作关系：归科主任（{@link #CHIEF_DOCTOR}）；</li>
 *   <li>责任护士关系：归病区护士长（{@link #HEAD_NURSE}）。</li>
 * </ul>
 * 普通医师、护士与系统管理员在管床关系上只读。Controller 注解分别用
 * {@link #ATTENDING_EDIT_EXPR} / {@link #NURSE_EDIT_EXPR} 拼接，别在各处写死角色编码。
 *
 * <p>入院时的首次管床绑定走内部 SPI（{@code AdmissionTeamBindFacadeService}），不经这两个 HTTP 闸。
 */
public final class PatientTeamRoles {

    /**
     * 科主任：主管医师/主诊组长/协作关系的维护方
     */
    public static final String CHIEF_DOCTOR = "10037";

    /**
     * 病区护士长：责任护士关系的维护方（普通护士 10014 只读）
     */
    public static final String HEAD_NURSE = "10021";

    /**
     * 主管医师线写接口的岗位限定片段，与权限码拼成
     * {@code hasAuthority('ipd:inpatient:edit') and hasAnyAuthority('ROLE_10037')}。
     */
    public static final String ATTENDING_EDIT_EXPR = "hasAnyAuthority('ROLE_" + CHIEF_DOCTOR + "')";

    /**
     * 责任护士线写接口的岗位限定片段，与权限码拼成
     * {@code hasAuthority('ipd:inpatient:edit') and hasAnyAuthority('ROLE_10021')}。
     */
    public static final String NURSE_EDIT_EXPR = "hasAnyAuthority('ROLE_" + HEAD_NURSE + "')";

    private PatientTeamRoles() {
    }
}
