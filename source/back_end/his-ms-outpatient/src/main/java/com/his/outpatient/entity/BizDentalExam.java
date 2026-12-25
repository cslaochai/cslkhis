package com.his.outpatient.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 口腔牙位检查单：一次检查一张单，32 颗牙的状态整体压进 {@link #teethJson} 原地保存。
 *
 * <p>为什么不做牙位明细表：牙位是固定 32 格（恒牙）/ 20 格（乳牙），每次检查必然整图重写，
 * 明细行既不会单独查询也不会单独增删，拆表只会让「一次保存 32 条 delete+insert」变成常态。
 *
 * <p>{@link #abnormalCount} 落库而不是列表时解析 JSON：列表要按异常牙数展示与排序，
 * 逐行 Jackson 反序列化 32 个节点纯属浪费。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_dental_exam")
public class BizDentalExam extends BaseEntity {

    /**
     * 检查单号（DTC + 日期 + 序列）
     */
    private String examNo;

    private Long patientId;

    /**
     * 患者编号（快照）
     */
    private String patientNo;

    /**
     * 患者姓名（快照）：患者改名后历史检查单仍显示当时的名字
     */
    private String patientName;

    /**
     * 就诊 ID（门诊就诊或住院记录，可空：也可只按患者建档做口腔检查）
     */
    private Long visitId;

    private Long deptId;

    private String deptName;

    /**
     * 牙列（1-恒牙 2-乳牙，见 DentalDentitionEnum）
     */
    private Integer dentition;

    private LocalDateTime examTime;

    /**
     * 牙位明细 JSON：[{"toothCode":"16","status":2,"note":"..."}]
     */
    private String teethJson;

    /**
     * 异常牙数（status 非「正常」的牙位个数）
     */
    private Integer abnormalCount;

    private Long doctorId;

    private String doctorName;

    /**
     * 状态（1-草稿 2-已确认，见 DentalExamStatusEnum）
     */
    private Integer status;

    private String remark;

    @TableLogic
    private Integer delFlag;
}
