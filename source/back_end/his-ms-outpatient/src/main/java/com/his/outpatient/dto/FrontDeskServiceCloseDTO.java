package com.his.outpatient.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/** 导诊台服务登记办结 */
@Data
public class FrontDeskServiceCloseDTO implements Serializable {

    /** 登记 id */
    @NotNull(message = "记录 id 不能为空")
    private Long id;

    /** 领用人/认领人（失物认领、证明领用必填，其他可空） */
    private String receiverName;

    /** 办结说明 */
    private String remark;
}
