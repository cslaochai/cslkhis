package com.his.operation.support;

/**
 * 手术排台涉及的岗位角色编码（sys_role.role_code，与增量 SQL 298 / 544 一致）。
 * <p>审批两级不在此按角色名判断（一个账号可能多岗位），改按授权码
 * {@code ipd:surgery:approveDept} / {@code ipd:surgery:approve}，见 OperationApplyServiceImpl。
 */
public final class OperationRoleConst {

    private OperationRoleConst() {
    }

    /**
     * 麻醉医师
     */
    public static final String ANESTHETIST_ROLE_CODE = "10041";

    /**
     * 手术室护士
     */
    public static final String THEATRE_NURSE_ROLE_CODE = "10042";
}
