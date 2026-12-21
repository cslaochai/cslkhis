package com.his.inpatient.dto;

import com.his.common.validation.AllowedValues;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 出院记录（死亡记录）的诊断明细行：主诊断 + 其他诊断，均带 ICD-10 编码。
 *
 * <p>与病案首页诊断明细（{@code biz_inpatient_diagnosis}）同形但不是同一张表：
 * 这里是**临床文书里的诊断快照**，签后冻结；首页那份由编码员继续修订（补医保贯标、CC/MCC 级别）。
 */
@Data
public class InpatientRecordDiagnosisItemDTO implements Serializable {

    /**
     * 诊断类型：1-主要诊断 2-其他诊断
     */
    @Schema(description = "诊断类型：1-主要诊断 2-其他诊断")
    @AllowedValues(values = {"1", "2"}, message = "诊断类型取值不合法")
    private Integer diagType;

    /**
     * ICD-10 编码
     */
    private String icdCode;

    /**
     * 诊断名称（必须与病历书写一致）
     */
    private String icdName;
}
