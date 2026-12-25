package com.his.medicaltech.dto;

import lombok.Data;

/**
 * 存量授权术式明细回填入参
 */
@Data
public class TechAuthBackfillDTO {

    /**
     * 只回填这一位员工的授权（为空=全部三、四级手术授权）
     */
    private Long employeeId;

    /**
     * 只算不写（医务科先看回填出来会是什么样，确认后再落库）
     */
    private Boolean dryRun;

    /**
     * 起始级别（默认 3：三、四级才逐项授权；填 1 表示连一、二级一起补明细）
     */
    private Integer fromLevel;
}
