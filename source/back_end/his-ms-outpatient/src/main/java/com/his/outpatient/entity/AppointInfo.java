package com.his.outpatient.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;


/**
 * 挂号信息
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_appoint_info")
public class AppointInfo extends BaseEntity {

    /**
     * 挂号单号（唯一）
     */
    private String registNo;

    /**
     * 患者ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    /**
     * 患者号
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
     * 手机号码
     */
    private String phone;

    /**
     * 科室ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 科室名称
     */
    private String deptName;

    /**
     * 医生ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long doctorId;

    /**
     * 医生姓名
     */
    private String doctorName;

    /**
     * 排班ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long scheduleId;

    /**
     * 排班时间片段ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long slotId;

    /**
     * 就诊时段开始快照 HH:mm
     */
    private String slotStart;

    /**
     * 就诊时段结束快照 HH:mm
     */
    private String slotEnd;

    /**
     * 挂号类型（1-普通号 2-专家号 3-急诊号 4-免费号）
     */
    private Integer registType;

    /**
     * 挂号来源（1-窗口挂号 2-自助机挂号 3-网上挂号 4-预约挂号）
     */
    private Integer registSource;

    /**
     * 时间段（1-上午 2-下午 3-全天 4-凌晨）
     */
    private Integer scheduleType;

    /**
     * 就诊时段（HH:mm，30 分钟粒度；轻量分时，号源仍按池扣）
     */
    private String slotTime;

    /**
     * 挂号时间
     */
    private LocalDateTime registTime;

    /**
     * 就诊日期
     */
    private LocalDate visitDate;

    /**
     * 费别/参保类型快照（自费/城镇职工医保/城乡居民医保/公费医疗/商业医疗保险）
     */
    private String medicalInsuranceType;

    /**
     * 医保卡号（联网结算时必填）
     */
    private String medicalInsuranceNo;

    /**
     * 医保就医登记号 mdtrt_id：挂号时经 2201 门诊挂号从医保端取回，
     * 门诊明细 2204、预结算 2206、结算 2207 都用它关联本次就诊。自费号为空。
     */
    private String mdtrtId;

    /**
     * 挂号状态（1-待签到 2-候诊中 3-就诊中 4-已完成 5-已取消 6-已过号）
     */
    private Integer registStatus;

    /**
     * 到达时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime arriveTime;

    /**
     * 就诊类型（号别）（1-初诊 2-复诊）
     */
    private Integer visitType;

    /**
     * 复诊来源（1-当日回诊 2-医嘱复诊预约 3-患者自助复诊 4-随访计划复诊），仅复诊有值。
     * <p>决定占不占号源、按哪条收费策略算钱，见 RevisitSourceEnum。
     */
    private Integer revisitSource;

    /**
     * 复诊关联的病历ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long revisitRecordId;

    /**
     * 就诊科室指引命中的规则ID（biz_triage_rule.id）；患者直接报科、复诊号为空。
     */
    private Long triageRuleId;

    /**
     * 科室选择来源（1-患者自述 2-系统建议 3-导诊建议 4-复诊）。
     */
    private Integer deptPickSource;

    /**
     * 退号时间
     */
    private LocalDateTime refundTime;

    /**
     * 退号原因
     */
    private String refundReason;

    /**
     * 挂号费结算账单ID（四层模型 L2，{@code bill_type=1}）。
     * 免收时恒为 NULL —— 没有应收就没有账单，签到门禁据此放行。
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long billId;

    /**
     * 账单号
     */
    private String billNo;

    /**
     * 非持久化：挂号时医保自动结算失败降级自费的提示（createRegistCharge 返回时带上）
     */
    @TableField(exist = false)
    private String insuranceWarning;

    /**
     * 逻辑删除标志（0 未删除 1 已删除）
     */
    @TableLogic
    private Integer delFlag;

    /**
     * 备注
     */
    private String remark;
}
