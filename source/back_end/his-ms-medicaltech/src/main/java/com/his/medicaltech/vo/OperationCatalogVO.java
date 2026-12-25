package com.his.medicaltech.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 手术分级目录台账行
 */
@Data
public class OperationCatalogVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String itemCode;

    private String itemName;

    private Integer operationLevel;

    /**
     * 手术级别中文（一级手术…四级手术）
     */
    private String operationLevelText;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String deptName;

    /**
     * 可开展科室ID列表（逗号分隔，空=全院通用）
     */
    private String deptScope;

    /**
     * 可开展科室名称（已翻译，逗号分隔；空=全院通用）
     */
    private String deptScopeText;

    private Integer isLimitedTech;

    private Integer filingStatus;

    private String filingStatusText;

    private Integer publishStatus;

    private String publishStatusText;

    private String adjustRound;

    private Integer status;

    private String statusText;

    /**
     * 是否可被授权：启用 + 已公示（未公示的术式不得授给医师）
     */
    private Boolean authorizable;

    private String remark;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}
