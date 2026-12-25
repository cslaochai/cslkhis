package com.his.charge.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

/**
 * 慢特病待遇申请提交入参。
 */
@Data
public class ChronicApplySubmitDTO {

    @NotNull(message = "患者不能为空")
    private Long patientId;

    @NotNull(message = "病种不能为空")
    private Long catalogId;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @NotNull(message = "诊断日期不能为空")
    private LocalDate certifyDate;

    @NotBlank(message = "诊断依据不能为空")
    private String certifyBasis;

    /**
     * 窗口受理外部纸质材料时填写原诊断科室；医生申请由服务端取当前科室。
     */
    private String certifyDeptName;

    /**
     * 窗口受理外部纸质材料时填写原诊断医师；医生申请由服务端取当前医师。
     */
    private String certifyDoctorName;

    private String remark;
}
