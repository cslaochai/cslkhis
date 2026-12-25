package com.his.operation.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 手术人员改派留痕出参（医务科、病案质控事后审计口径）。
 */
@Data
public class OperationTeamChangeVO implements Serializable {

    /** 留痕ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 变更角色（1-主刀医师 2-助手 3-麻醉医师 4-巡回护士 5-洗手（器械）护士） */
    private Integer roleType;

    /** 变更角色文案 */
    private String roleLabel;

    /** 原担任人姓名（原为空显示「未派」） */
    private String oldEmployeeName;

    /** 新担任人姓名 */
    private String newEmployeeName;

    /** 变更原因 */
    private String reason;

    /** 患者知情同意重新确认（0-未涉及 1-已重新签署纸质同意书） */
    private Integer consentReconfirmed;

    /** 操作人姓名 */
    private String operatorName;

    /** 变更时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime changeTime;
}
