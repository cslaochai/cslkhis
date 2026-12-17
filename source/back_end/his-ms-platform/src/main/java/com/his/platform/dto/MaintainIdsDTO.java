package com.his.platform.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 按 id 批量操作（计划取消 / 派工单作废）。计划与派工单共用，语义由接口决定。
 */
@Data
public class MaintainIdsDTO implements Serializable {

    @NotEmpty(message = "请至少选择一条记录")
    private List<Long> ids;

    /** 取消/作废原因（写入备注，可选） */
    private String remark;
}
