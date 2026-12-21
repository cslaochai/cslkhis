package com.his.clinical.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.his.common.base.PageParam;
import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

import java.time.LocalDate;

/**
 * 门诊治疗室入参（治疗申请 / 按次流水）。
 */
public class TreatmentDTO {

    // 申请单
    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class ApplyQuery extends PageParam {

        /**
         * 关键字
         */
        private String keyword;
        /**
         * 患者ID
         */
        private Long patientId;
        private Long registId;
        /**
         * 申请状态（0-待执行 1-已执行 2-已取消）
         */
        private Integer applyStatus;
        private Long treatmentItemId;

        /**
         * 开始日期
         */
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate startDate;

        /**
         * 结束日期
         */
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate endDate;

        /**
         * 执行工位类别（7-治疗室）。给了就只出该工位项目开出的疗程，且不再按开单科室切数据
         * ——门诊治疗室是全院公共执行区（换药/拆线/雾化/导尿/导管维护），各科门诊患者都来做。
         */
        @AllowedValues(values = {"1", "2", "3", "4", "5", "6", "7", "9"}, message = "工位类别取值不合法")
        private Integer stationKind;
    }

    @Data
    public static class ApplyUpsertDTO {
        /**
         * 空=新开疗程；非空=改期/改次数（仅未打过任何一次卡时允许）
         */
        private Long applyId;

        @NotNull(message = "挂号ID不能为空（门诊治疗必须挂在一次就诊上）")
        private Long registId;

        @NotNull(message = "治疗项目不能为空")
        private Long treatmentItemId;

        @NotNull(message = "疗程总次数不能为空")
        @Min(value = 1, message = "疗程总次数至少 1 次")
        @Max(value = 60, message = "疗程总次数不得超过 60 次")
        private Integer totalTimes;

        /**
         * 相邻两次间隔天数，默认 1（每日一次）
         */
        @Min(value = 1, message = "间隔天数至少 1 天")
        @Max(value = 30, message = "间隔天数不得超过 30 天")
        private Integer intervalDays;

        /**
         * 开始日期
         */
        @NotNull(message = "疗程开始日期不能为空")
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate startDate;

        /**
         * 备注
         */
        private String remark;

        /**
         * 处置部位（新开单必填：护士照着「换药」不知道换哪儿）
         */
        private String bodyPart;

        /**
         * 临床诊断（选填，医生站会把本次诊断带过来）
         */
        private String diagnosis;

        /**
         * 条件必填：只对新开单（applyId 为空）强制部位；改期只动日期与次数，不该被部位拦住
         */
        @AssertTrue(message = "请填写处置部位（护士按部位执行）")
        public boolean isBodyPartValid() {
            return applyId != null || StringUtils.isNotBlank(bodyPart);
        }
    }

    @Data
    public static class ApplyCancel {
        @NotNull(message = "治疗申请单不能为空")
        private Long applyId;

        /**
         * 原因
         */
        @NotBlank(message = "取消原因不能为空")
        private String reason;
    }

    // 按次流水

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class ExecQuery extends PageParam {

        /**
         * 关键字
         */
        private String keyword;
        private Long applyId;
        /**
         * 患者ID
         */
        private Long patientId;
        /**
         * 执行状态（0-待执行 1-已执行 2-已取消）
         */
        private Integer execStatus;
        /**
         * 计费状态（0-未计费 1-已计费 2-计费失败 3-无需计费）
         */
        private Integer chargeStatus;

        /**
         * 只看"逾期未打卡"（exec_status=0 且 plan_date < 今天）
         */
        private Boolean overdueOnly;

        /**
         * 只看"已执行但钱没记上"（exec_status=1 且 charge_status in (0,2)）
         */
        private Boolean unbilledOnly;

        /**
         * 计划日期（治疗台用它锁定"今天"，只影响查询，不参与任何写动作）
         */
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate planDate;

        /**
         * 开始日期
         */
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate startDate;

        /**
         * 结束日期
         */
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate endDate;

        /**
         * 执行工位类别（7-治疗室）。给了就按治疗项目归口收口，且不再按开单科室切数据——
         * 门诊治疗室是全院公共执行区，患者来自各科门诊。
         */
        @AllowedValues(values = {"1", "2", "3", "4", "5", "6", "7", "9"}, message = "工位类别取值不合法")
        private Integer stationKind;
    }

    @Data
    public static class ExecReschedule {
        @NotNull(message = "执行流水不能为空")
        private Long recordId;

        @NotNull(message = "改期后的计划日期不能为空")
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate planDate;

        /**
         * 原因
         */
        @NotBlank(message = "改期原因不能为空")
        private String reason;
    }

    /**
     * 打卡：这一次实际做了，顺带记录患者反应
     */
    @Data
    public static class ExecExecute {
        @NotNull(message = "执行流水不能为空")
        private Long recordId;

        /**
         * 0-异常 1-正常，默认 1
         */
        @AllowedValues(values = {"0", "1"}, message = "打卡结果取值不合法")
        private Integer recordStatus;

        private String result;

        /**
         * 备注
         */
        private String remark;
    }

    /**
     * 计费补记：只针对"已执行但未计费/计费失败"的行
     */
    @Data
    public static class ExecRetryCharge {
        @NotNull(message = "执行流水不能为空")
        private Long recordId;
    }
}
