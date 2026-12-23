package com.his.inpatient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;

/**
 * 住院请假单出参（内层静态类组织同 CriticalNoticeVO）。
 */
public class InpatientLeaveVO {

    /**
     * 台账行（不含手写签名大字段，敏感联系方式列表根本不选）
     */
    @Data
    public static class Row implements Serializable {
        private static final long serialVersionUID = 1L;

        /**
         * 主键（雪花ID）
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long id;
        /**
         * 请假单号
         */
        private String leaveNo;
        /**
         * 住院记录ID
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long admissionId;
        /**
         * 患者ID
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long patientId;
        /**
         * 患者姓名
         */
        private String patientName;
        /**
         * 住院号
         */
        private String admissionNo;
        /**
         * 科室名称
         */
        private String deptName;
        /**
         * 病区名称
         */
        private String wardName;
        /**
         * 床位号
         */
        private String bedNo;
        /**
         * 请假类别（1-临时外出当日往返 2-离院过夜 9-其他）
         */
        private Integer leaveType;
        /**
         * 请假事由（必填）
         */
        private String reason;
        /**
         * 去向
         */
        private String destination;
        /**
         * 随行/联系人姓名（必填）
         */
        private String companionName;
        /**
         * 随行人与患者关系
         */
        private Integer companionRelation;
        /**
         * 预计离院时间
         */
        private String expectedLeaveTime;
        /**
         * 预计返回时间
         */
        private String expectedReturnTime;
        /**
         * 实际离院时间
         */
        private String actualLeaveTime;
        /**
         * 实际返回时间
         */
        private String actualReturnTime;
        /**
         * 申请时间
         */
        private String applyTime;
        /**
         * 申请人
         */
        private String applyBy;
        /**
         * 审批医师姓名
         */
        private String doctorName;
        /**
         * 状态（1-待审批 2-已批准 5-已拒绝 6-已取消）
         */
        private Integer leaveStatus;
        /**
         * 备案单打印次数
         */
        private Integer printCount;
        /**
         * 电子签名状态（0-未签名 1-已签名 2-签名已作废）
         */
        private Integer signStatus;
        /**
         * 备注
         */
        private String remark;
    }

    /**
     * 详情 = 离院登记/打印/审批数据源：含手写签名图与关联签名证据（承诺书注脚），电话出参脱敏
     */
    @Data
    public static class Detail implements Serializable {
        private static final long serialVersionUID = 1L;

        /**
         * 主键（雪花ID）
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long id;
        /**
         * 请假单号
         */
        private String leaveNo;
        /**
         * 住院记录ID
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long admissionId;
        /**
         * 患者ID
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long patientId;
        /**
         * 患者姓名
         */
        private String patientName;
        /**
         * 患者编号
         */
        private String patientNo;
        /**
         * 性别（1-男 2-女 9-未知）
         */
        private Integer gender;
        /**
         * 年龄
         */
        private Integer age;
        /**
         * 申请时点所在科室ID
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long deptId;
        /**
         * 科室名称
         */
        private String deptName;
        /**
         * 病区名称
         */
        private String wardName;
        /**
         * 床位号
         */
        private String bedNo;
        /**
         * 住院号
         */
        private String admissionNo;
        /**
         * 请假类别（1-临时外出当日往返 2-离院过夜 9-其他）
         */
        private Integer leaveType;
        /**
         * 请假事由（必填）
         */
        private String reason;
        /**
         * 去向
         */
        private String destination;
        /**
         * 随行/联系人姓名（必填）
         */
        private String companionName;
        /**
         * 随行人与患者关系
         */
        private Integer companionRelation;
        private String companionPhoneMasked;
        /**
         * 预计离院时间
         */
        private String expectedLeaveTime;
        /**
         * 预计返回时间
         */
        private String expectedReturnTime;
        /**
         * 申请时间
         */
        private String applyTime;
        /**
         * 申请人
         */
        private String applyBy;
        /**
         * 医师意见
         */
        private String doctorAdvice;
        /**
         * 审批时间
         */
        private String approveTime;
        /**
         * 审批医师ID
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long doctorId;
        /**
         * 审批医师姓名
         */
        private String doctorName;
        /**
         * 拒绝理由
         */
        private String rejectReason;
        /**
         * 实际离院时间
         */
        private String actualLeaveTime;
        /**
         * 实际返回时间
         */
        private String actualReturnTime;
        /**
         * 返回情况备注
         */
        private String returnNote;
        /**
         * 销假经办人
         */
        private String returnBy;
        /**
         * 状态（1-待审批 2-已批准 3-已离院 4-已返回 5-已拒绝 6-已取消）
         */
        private Integer leaveStatus;
        /**
         * 最后打印人
         */
        private String printerName;
        /**
         * 承诺书打印次数
         */
        private Integer printCount;
        /**
         * 最后打印时间
         */
        private String lastPrintTime;
        /**
         * 取消原因
         */
        private String cancelReason;
        /**
         * 取消经办人
         */
        private String cancelBy;
        /**
         * 取消时间
         */
        private String cancelTime;
        /**
         * 电子签名状态（0-未签名 1-已签名 2-签名已作废）
         */
        private Integer signStatus;
        /**
         * 当前有效签名ID
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long signId;
        /**
         * 签名时刻
         */
        private String signedTime;
        /**
         * 备注
         */
        private String remark;
        /**
         * 关联电子签名证据（签名验签页可回查）
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long signRefId;
        private String signNo;
        private String contentDigest;
        private String certNo;
        private String sigSignedTime;
        private Integer verifyStatus;
        /**
         * 动作可用性（前端不自判状态，全部读后端）
         */
        private Boolean canEdit;
        private Boolean canApprove;
        private Boolean canCancel;
        private Boolean canPrint;
        private Boolean canCheckOut;
        private Boolean canCheckIn;
    }

    /**
     * 开单底稿：住院 + 患者一般项目（科室/病区/床位取入院现值）
     */
    @Data
    public static class Base implements Serializable {
        private static final long serialVersionUID = 1L;

        /**
         * 住院记录ID
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long admissionId;
        /**
         * 住院号
         */
        private String admissionNo;
        /**
         * 患者ID
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long patientId;
        /**
         * 患者编号
         */
        private String patientNo;
        /**
         * 患者姓名
         */
        private String patientName;
        /**
         * 性别（1-男 2-女 9-未知）
         */
        private Integer gender;
        /**
         * 年龄
         */
        private Integer age;
        /**
         * 申请时点所在科室ID
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long deptId;
        /**
         * 科室名称
         */
        private String deptName;
        /**
         * 病区名称
         */
        private String wardName;
        /**
         * 床位号
         */
        private String bedNo;
        /**
         * 诊断
         */
        private String diagnosis;
        private Integer admitStatus;
        /**
         * 入院时间
         */
        private String admitTime;
        /**
         * 该住院当前待审批请假单张数（>0 时不可重复申请）
         */
        private Integer activeLeaveCount;
    }

    /**
     * 在院患者候选（护士站/医生站横幅数据源，含在途请假单状态）
     */
    @Data
    public static class Inpatient implements Serializable {
        private static final long serialVersionUID = 1L;

        /**
         * 住院记录ID
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long admissionId;
        /**
         * 住院号
         */
        private String admissionNo;
        /**
         * 患者ID
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long patientId;
        /**
         * 患者姓名
         */
        private String patientName;
        /**
         * 科室名称
         */
        private String deptName;
        /**
         * 病区名称
         */
        private String wardName;
        /**
         * 床位号
         */
        private String bedNo;
        /**
         * 待审批请假单张数（status=1）
         */
        private Integer activeLeaveCount;
    }

    /**
     * 统计卡：待审批 / 已批准 / 已拒绝 / 已取消
     */
    @Data
    public static class Stats implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long pendingCount;
        private Long approvedCount;
        private Long rejectedCount;
        private Long cancelledCount;
    }
}
