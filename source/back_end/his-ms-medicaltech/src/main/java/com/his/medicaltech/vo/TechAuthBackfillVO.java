package com.his.medicaltech.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

/**
 * 存量授权术式明细回填结果
 */
@Data
public class TechAuthBackfillVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long authId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    private String employeeName;

    private String deptName;

    private Integer techLevel;

    private String techLevelText;

    /**
     * 回填到的术式条数
     */
    private Integer itemCount;

    /**
     * 是否已写入（dryRun 时为 false）
     */
    private Boolean applied;

    /**
     * 跳过原因（本科室目录里没有不超过该级别的术式时给）
     */
    private String skipReason;
}
