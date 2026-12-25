package com.his.common.constant;

import java.util.Set;

/**
 * 药学岗位角色码。
 */
public final class PharmacyRoleConst {

    /**
     * 可执行处方审核的药学岗位：药剂师、临床药师。
     */
    public static final Set<String> RX_AUDIT_ROLES = Set.of("10016", "10024");

    private PharmacyRoleConst() {
    }
}
