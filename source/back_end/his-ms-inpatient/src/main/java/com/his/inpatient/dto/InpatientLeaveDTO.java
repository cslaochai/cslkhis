package com.his.inpatient.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.his.common.base.PageParam;
import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 住院请假单入参（外层空壳 + 内部静态类，同 CriticalNoticeDTO 组织方式）。
 */
public class InpatientLeaveDTO {

    /**
     * 分页查询
     */
    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class PageQuery extends PageParam {
        /**
         * 关键字
         */
        private String keyword;
        /**
         * 请假类别（1-临时外出当日往返 2-离院过夜 9-其他）
         */
        @AllowedValues(values = {"1", "2", "9"}, message = "请假类别取值不合法")
        private Integer leaveType;
        /**
         * 状态（1-待审批 2-已批准 5-已拒绝 6-已取消）
         */
        @AllowedValues(values = {"1", "2", "5", "6"}, message = "请假状态取值不合法")
        private Integer leaveStatus;
        /**
         * 申请时点所在科室ID
         */
        private Long deptId;
        /**
         * 开始日期
         */
        private LocalDate startDate;
        /**
         * 结束日期
         */
        private LocalDate endDate;
    }

    /**
     * 填写/修改申请单（一般项目由服务端按住院重查快照；审批医师不由前端指定）
     */
    @Data
    public static class Upsert {
        /**
         * 主键（雪花ID）
         */
        private Long id;
        /**
         * 住院记录ID
         */
        @NotNull(message = "必须挂在一次住院记录上")
        private Long admissionId;
        /**
         * 请假类别（1-临时外出当日往返 2-离院过夜 9-其他）
         */
        @NotNull(message = "请假类别不能为空")
        @AllowedValues(values = {"1", "2", "9"}, message = "请假类别取值不合法")
        private Integer leaveType;
        /**
         * 请假事由（必填）
         */
        @NotBlank(message = "请假事由不能为空")
        private String reason;
        /**
         * 去向
         */
        @NotBlank(message = "去向不能为空（写清去哪，责任界定的关键）")
        private String destination;
        /**
         * 随行/联系人姓名（必填）
         */
        @NotBlank(message = "随行/联系人不能为空")
        @Size(min = 1, max = 50, message = "随行/联系人长度须在 1~50 字")
        private String companionName;
        /**
         * 随行人与患者关系
         */
        @AllowedValues(values = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "99"},
                message = "随行人与患者的关系取值不合法")
        private Integer companionRelation;
        /**
         * 随行人电话：<b>刻意不加 @NotNull / @Size(min=1)</b> —— 列表 VO 不出联系方式、
         * 详情只出脱敏值，编辑草稿时前端拿不到明文回填，留空是合法的「沿用原值」语义。
         * 必填判定下沉到 Service（新建留空报错、编辑留空沿用），长度由服务端截断，
         * 入参层的 400 会抢在业务逻辑之前，等于把「编辑后直接保存」判成请求失败。
         */
        @Size(max = 20, message = "随行人电话不能超过 20 字")
        private String companionPhone;
        /**
         * 预计离院时间
         */
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @NotNull(message = "预计离院时间不能为空")
        private LocalDateTime expectedLeaveTime;
        /**
         * 预计返回时间
         */
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @NotNull(message = "预计返回时间不能为空")
        private LocalDateTime expectedReturnTime;
        /**
         * 备注
         */
        private String remark;
    }

    /**
     * 审批（allow=true 批准并电子签名锁定；allow=false 拒绝必填理由）
     */
    @Data
    public static class Approve {
        /**
         * 主键（雪花ID）
         */
        @NotNull(message = "缺少请假单ID")
        private Long id;
        @NotNull(message = "缺少审批结论（allow=true 批准 / false 拒绝）")
        private Boolean allow;
        /**
         * 医师意见是自由文本：批准时「必须有意见」由 Service 校验，长度由服务端截断到列宽
         */
        private String doctorAdvice;
        /**
         * 拒绝理由
         */
        private String rejectReason;
        /**
         * 签名留证 IP，由 Controller 从请求侧写入，不接受前端自报
         */
        private String clientIp;
        /**
         * 签名 PIN（软签二次确认）：签名人本人输入，明文不入库
         */
        private String pin;
    }

    /**
     * 取消（仅待审批/已批准；必填原因）
     */
    @Data
    public static class Cancel {
        /**
         * 主键（雪花ID）
         */
        @NotNull(message = "缺少请假单ID")
        private Long id;
        /**
         * 取消原因
         */
        @NotBlank(message = "取消原因不能为空（写清为什么取消）")
        private String cancelReason;
    }

    /**
     * 打印备案单计数
     */
    @Data
    public static class Print {
        /**
         * 主键（雪花ID）
         */
        @NotNull(message = "缺少请假单ID")
        private Long id;
    }

    /**
     * 登记离院（已批准 → 已离院）：患者凭批准单外出，护士站/当班登记实际离院时间
     */
    @Data
    public static class CheckOut {
        /**
         * 主键（雪花ID）
         */
        @NotNull(message = "缺少请假单ID")
        private Long id;
        /**
         * 实际离院时间（留空取服务端当前时间）
         */
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime actualLeaveTime;
        /**
         * 备注
         */
        private String remark;
    }

    /**
     * 登记回院（已离院 → 已返回）：回院销假闭环，登记实际返回时间与返回情况
     */
    @Data
    public static class CheckIn {
        /**
         * 主键（雪花ID）
         */
        @NotNull(message = "缺少请假单ID")
        private Long id;
        /**
         * 实际返回时间（留空取服务端当前时间）
         */
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime actualReturnTime;
        /**
         * 返回情况备注
         */
        private String returnNote;
    }
}
