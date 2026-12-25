package com.his.outpatient.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 口腔牙位检查单新增/修改入参：整张牙位图一次提交。
 *
 * <p>{@code id} 为空走新增，否则修改。已确认的单不允许再改（service 判状态，属业务规则）。
 */
@Data
public class DentalExamUpsertDTO implements Serializable {

    private Long id;

    @NotNull(message = "患者不能为空")
    private Long patientId;

    private String patientNo;

    private String patientName;

    private Long visitId;

    private Long deptId;

    private String deptName;

    /**
     * 牙列（1-恒牙 2-乳牙）
     */
    @NotNull(message = "牙列不能为空")
    @AllowedValues(values = {"1", "2"}, message = "牙列取值不合法")
    private Integer dentition;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime examTime;

    /**
     * 牙位明细；不传表示本次未记录任何牙位（全口正常也要由前端显式给 32 条）
     */
    private List<DentalToothDTO> teeth;

    private Long doctorId;

    private String doctorName;

    /**
     * 状态（1-草稿 2-已确认）；不传按草稿
     */
    @AllowedValues(values = {"1", "2"}, message = "检查单状态取值不合法")
    private Integer status;

    /**
     * 备注。**不设 @Size(max=500)**：入参 400 会抢在服务端截断前把「粘贴长说明」变成请求失败，
     * 长度由 service 按列宽截断。
     */
    private String remark;
}
