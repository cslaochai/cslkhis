package com.his.medicaltech.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 门诊输液室出参集合（M10）。
 */
public class InfusionRoomVO {

    /**
     * 座位（含占用输液单摘要）
     */
    @Data
    public static class Seat {
        @JsonSerialize(using = ToStringSerializer.class)
        private Long id;
        private String seatNo;
        private String area;
        /**
         * 1-空闲 2-占用 3-停用
         */
        private Integer seatStatus;
        /**
         * 占用输液单ID（空闲为空）
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long infusionId;
        /**
         * 占用患者姓名（空闲为空）
         */
        private String patientName;
        /**
         * 占用输液状态（空闲为空）
         */
        private Integer infusionStatus;
        /**
         * 备注
         */
        private String remark;
    }

    /**
     * 输液单
     */
    @Data
    public static class Infusion {
        @JsonSerialize(using = ToStringSerializer.class)
        private Long id;
        private String infusionNo;
        @JsonSerialize(using = ToStringSerializer.class)
        private Long treatmentRecordId;
        /**
         * 来源处方ID（签到建单时写入）
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long prescriptionId;
        /**
         * 处方号
         */
        private String prescriptionNo;
        /**
         * 处方组合组号（一组=一瓶）
         */
        private Integer comboGroup;
        /**
         * 挂号ID（输液费记账就诊）
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long registId;
        /**
         * 开单科室名称
         */
        private String deptName;
        /**
         * 开单医师姓名
         */
        private String doctorName;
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
        private String drugSummary;
        /**
         * 药品明细快照（药名/规格/剂量，供逐条核对）
         */
        private String drugDetail;
        @JsonSerialize(using = ToStringSerializer.class)
        private Long seatId;
        private String seatNo;
        @JsonSerialize(using = ToStringSerializer.class)
        private Long skinTestId;
        /**
         * 皮试判读结果（无皮试为空）
         */
        private Integer skinTestResult;
        /**
         * 皮试药物（无皮试为空）
         */
        private String skinTestDrug;
        /**
         * 1-待皮试 2-待输注 3-输液中 4-已完成 5-已取消
         */
        private Integer status;
        /**
         * 签到时间（接单时刻）
         */
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime signTime;
        /**
         * 输液费计费状态（0-未计费 1-已计费 2-计费失败 3-无需计费）
         */
        private Integer chargeStatus;
        /**
         * 输液费金额
         */
        private java.math.BigDecimal chargeAmount;
        /**
         * 计费失败原因
         */
        private String chargeFailReason;
        /**
         * 开始时间
         */
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime startTime;
        private Integer dripRate;
        /**
         * 结束时间
         */
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime endTime;
        private Integer adverseFlag;
        private String adverseDesc;
        private String nurseName;
        /**
         * 取消原因
         */
        private String cancelReason;
        /**
         * 创建时间
         */
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
        /**
         * 备注
         */
        private String remark;
    }

    /**
     * 待接单的一瓶输液（来源：医生已缴费的静滴处方，按 处方+组合组 聚合）
     */
    @Data
    public static class PendingBottle {
        @JsonSerialize(using = ToStringSerializer.class)
        private Long prescriptionId;
        private String prescriptionNo;
        /**
         * 组合组号（空/0 = 整单默认一组）
         */
        private Integer comboGroup;
        @JsonSerialize(using = ToStringSerializer.class)
        private Long patientId;
        private String patientNo;
        private String patientName;
        private Integer gender;
        private Integer age;
        @JsonSerialize(using = ToStringSerializer.class)
        private Long registId;
        private String deptName;
        private String doctorName;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime payTime;
        /**
         * 是否需要皮试（0-否 1-是）：签到后先做皮试
         */
        private Integer needSkinTest;
        private String drugSummary;
        /**
         * 瓶内药品明细（护士核对药名/剂量用）
         */
        private List<PendingDrug> drugs;
    }

    /**
     * 待接单瓶内的单条药
     */
    @Data
    public static class PendingDrug {
        private String drugName;
        private String specification;
        private String singleDosage;
        private java.math.BigDecimal quantity;
        private String unit;
        private String frequency;
        private String route;
    }

    /**
     * 巡视记录
     */
    @Data
    public static class Round {
        @JsonSerialize(using = ToStringSerializer.class)
        private Long id;
        @JsonSerialize(using = ToStringSerializer.class)
        private Long infusionId;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime roundTime;
        private Integer dripRate;
        private Integer remainingVolume;
        private String nurseName;
        /**
         * 备注
         */
        private String remark;
    }

    /**
     * 今日看板：座位图 + 队列统计
     */
    @Data
    public static class Board {
        private List<Seat> seats;
        /**
         * 今日各状态计数（含取消/完成）
         */
        private Integer pendingTest;
        /**
         * 待接单（已缴费静滴处方、还没签到的瓶数）
         */
        private Integer pendingSign;
        private Integer waiting;
        private Integer infusing;
        private Integer finished;
        private Integer cancelled;
    }
}
