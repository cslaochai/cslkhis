package com.his.common.constant;

import java.util.Set;

/**
 * 医师岗位角色码。
 *
 * <p>出院评估签名、诊断证明/出院证开具这类「必须由医师本人完成」的动作共用这一份清单，
 * 避免各服务各写一份 Set，改角色码时漏改一处就放行护士代签。
 */
public final class DoctorRoleConst {

    /**
     * 可以签医师名 / 开具医疗证明的岗位：医生、急诊医生、科主任。
     */
    public static final Set<String> SIGN_ROLES = Set.of("10013", "10019", "10037");

    private DoctorRoleConst() {
    }
}