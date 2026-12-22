package com.his.spi.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

/**
 * 手术申请单摘要（供消毒供应等外部模块挂接器械包回收来源）。
 *
 * <p>只带"这只包来自哪台手术、患者是谁、这台手术的器械清点结果如何"三类事实，
 * 手术模块的病程、术式细节不出这个端口。
 */
@Data
public class OperationPackSourceVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long applyId;

    /** 手术申请单号 */
    private String applyNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    /** 患者姓名（快照） */
    private String patientName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    /** 手术名称（计划） */
    private String plannedOperationName;

    /** 申请科室ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long applyDeptId;

    /** 申请科室名称 */
    private String applyDeptName;

    /** 手术间 */
    private String operationRoom;

    /** 洗手护士ID（本人是这台手术的洗手护士即可挂单送交，不必是申请科室的人） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long scrubNurseId;

    /** 巡回护士ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long circulatingNurseId;

    /** 手术状态码（OperationApplyStatusEnum） */
    private Integer operationStatus;

    /** 计划开始时间（yyyy-MM-dd HH:mm:ss） */
    private String plannedStartTime;

    /** 器械清点状态（0-清点中 1-三轮一致完成 2-存在差异待处理 3-异常终止；null=尚未建清点单） */
    private Integer countStatus;

    /** 是否存在清点差异（0-无 1-有） */
    private Integer discrepancyFlag;

    /** 清点差异说明（有差异时给回收登记做提示） */
    private String countDiffNote;
}
