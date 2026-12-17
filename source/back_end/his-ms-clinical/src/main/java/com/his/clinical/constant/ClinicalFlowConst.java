package com.his.clinical.constant;

/**
 * 临床/病案域发起的工作流编码。
 * <p>与 sys_flow_definition.flow_code 逐字一致，改这里必须同步铺底 SQL / 增量 SQL。
 */
public final class ClinicalFlowConst {

    /**
     * 病案借阅/复印审批：病案质控员（role:10026）或签。
     */
    public static final String ARCHIVE_BORROW = "ARCHIVE_BORROW";

    private ClinicalFlowConst() {
    }
}