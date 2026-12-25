package com.his.pharmacy.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 器械包需求单出参。
 */
@Data
public class CssdDemandVO implements Serializable {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String demandGroupNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long applyId;
    private String applyNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;
    private String patientName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;
    private String deptName;

    private String operationRoom;
    private String plannedOperationName;
    private LocalDateTime plannedStartTime;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long templateId;
    private String templateCode;
    private String packName;
    private Integer qty;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long packId;
    private String packNo;

    private Integer status;
    private String statusText;

    private Integer deliveryType;
    private String deliveryTypeText;

    private String prepBy;
    private LocalDateTime prepTime;
    private String issueBy;
    private LocalDateTime issueTime;
    private String signBy;
    private LocalDateTime signTime;
    private String receiveBy;
    private LocalDateTime receiveTime;

    private String cancelReason;
    private String remark;
}
