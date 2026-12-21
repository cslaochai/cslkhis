package com.his.pharmacy.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 供应室确认回收（0-待回收 → 1-已回收）。
 */
@Data
public class CssdPackConfirmDTO implements Serializable {

    @NotNull(message = "器械包ID不能为空")
    private Long packId;

    /** 交接差异说明（缺件/破损/临时加包；与申请不一致时必填，写进追溯节点） */
    private String diffNote;

    /** 回收备注 */
    private String remark;
}
