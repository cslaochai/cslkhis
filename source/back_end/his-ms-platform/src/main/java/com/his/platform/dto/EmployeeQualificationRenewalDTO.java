package com.his.platform.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 员工资格证书换证登记入参
 */
@Data
public class EmployeeQualificationRenewalDTO {

    /**
     * 资格证书ID
     */
    @NotNull(message = "证书ID不能为空")
    private Long qualificationId;

    /**
     * 新证书编号
     */
    @NotBlank(message = "新证书编号不能为空")
    @Size(max = 64, message = "证书编号不能超过64个字符")
    private String certNo;

    /**
     * 发证机关（字典 his_emp_cert_org）
     */
    @Size(max = 8, message = "发证机关取值不合法")
    private String issueOrg;

    /**
     * 新发证日期
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate issueDate;

    /**
     * 新有效期至（不传 = 长期有效）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validUntil;

    /**
     * 换证备注
     */
    @Size(max = 512, message = "备注不能超过512个字符")
    private String remark;
}