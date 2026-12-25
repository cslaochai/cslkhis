package com.his.charge.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

/**
 * 慢特病待遇申请审核通过并登记待遇入参。
 */
@Data
public class ChronicApplyApproveDTO {

    @NotNull(message = "申请ID不能为空")
    private Long id;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @NotNull(message = "备案日期不能为空")
    private LocalDate registerDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @NotNull(message = "待遇生效日不能为空")
    private LocalDate validStart;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validEnd;

    private String remark;
}
