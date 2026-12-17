package com.his.patient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 体检域 VO。
 */
public class CheckupVO {

    @Data
    public static class PackageVO {
        @JsonSerialize(using = ToStringSerializer.class)
        private Long id;
        private String packageName;
        private String packageCode;
        private Integer genderLimit;
        /**
         * 套餐价（实收价）
         */
        private BigDecimal price;
        /**
         * 原价（明细项目价格合计快照）
         */
        private BigDecimal listPrice;
        /**
         * 折扣率（套餐价/原价，1.0000 表示不打折）
         */
        private BigDecimal discountRate;
        /**
         * 最低折扣率（价格底线）
         */
        private BigDecimal floorRate;
        /**
         * 价格底线金额（原价 × 最低折扣率），便于前端直接提示
         */
        private BigDecimal floorPrice;
        /**
         * 当前目录价合计（按项目目录实时价重算，不是套餐快照）
         */
        private BigDecimal currentListPrice;
        /**
         * 原价是否已过期：套餐明细保存后项目目录价发生变化，或目录项已停用/删除
         */
        private Boolean priceOutdated;
        private String description;
        private Integer status;
        /**
         * 定价审核状态（0-草稿 1-待审核 2-已生效 3-已驳回）
         */
        private Integer reviewStatus;
        /**
         * 审核状态文案（后端按枚举出，前端不再硬编码码值）
         */
        private String reviewStatusText;
        /**
         * 提交审核人 / 时间
         */
        private String submitBy;
        private LocalDateTime submitTime;
        /**
         * 审批人 / 时间 / 意见
         */
        private String approveBy;
        private LocalDateTime approveTime;
        private String approveOpinion;
        /**
         * 是否可用于体检登记：审核已生效且套餐启用
         */
        private Boolean effective;
        /**
         * 备注
         */
        private String remark;
        /**
         * 明细项集合
         */
        private List<PackageItemVO> items;
    }

    @Data
    public static class PackageItemVO {
        @JsonSerialize(using = ToStringSerializer.class)
        private Long id;
        /**
         * 项目来源（1-检验项目 2-检查项目 3-一般检查）
         */
        private Integer itemSource;
        /**
         * 来源目录项目ID
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long itemId;
        /**
         * 来源目录项目编码
         */
        private String itemCode;
        /**
         * 项目名称
         */
        private String itemName;
        /**
         * 项目类型
         */
        private Integer itemType;
        private String refStandard;
        private BigDecimal amount;
        /**
         * 当前目录单价（实时取项目目录；目录项已停用/不存在时为空）
         */
        private BigDecimal currentAmount;
        /**
         * 目录单价是否已与保存时的快照金额不一致
         */
        private Boolean amountChanged;
    }

    @Data
    public static class RecordVO {
        @JsonSerialize(using = ToStringSerializer.class)
        private Long id;
        private String recordNo;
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
         * 性别（1-男 2-女 9-未知）
         */
        private Integer gender;
        /**
         * 年龄
         */
        private Integer age;
        private String phone;
        private Integer personType;
        @JsonSerialize(using = ToStringSerializer.class)
        private Long packageId;
        private String packageName;
        /**
         * 合计金额
         */
        private BigDecimal totalAmount;
        private LocalDate checkupDate;
        private Integer recordStatus;
        /**
         * 结论
         */
        private String conclusion;
        /**
         * 医生姓名
         */
        private String doctorName;
        private LocalDateTime reportTime;
        /**
         * 报告档案ID / 编号（未生成草稿时为空）
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long reportId;
        private String reportNo;
        /**
         * 报告状态（0-草稿 1-待审核 2-已签发 3-已退回；null=未生成）
         */
        private Integer reportStatus;
        private String reportStatusText;
        /**
         * 总检建议
         */
        private String suggestion;
        /**
         * 总检医师 / 提交时间
         */
        private String writeBy;
        private LocalDateTime writeTime;
        /**
         * 总检医师手写签名笔迹（base64 PNG，视觉落款）
         */
        private String writeBySignImage;
        /**
         * 终检医师 / 审核时间 / 审核意见
         */
        private String auditBy;
        private LocalDateTime auditTime;
        private String auditOpinion;
        /**
         * 终检医师手写签名笔迹（base64 PNG，视觉落款）
         */
        private String auditBySignImage;
        private LocalDateTime issueTime;
        /**
         * 异常项目汇总（报告签发快照）
         */
        private String abnormalSummary;
        /**
         * 防疫/传染病阳性汇总
         */
        private String infectiousSummary;
        /**
         * 已挂医技单但结果未回传/未审核的项目数（总检弹窗提示用）
         */
        private Integer techPendingCount;
        /**
         * 套餐项目数（报告分组数，一个套餐项目一组）
         */
        private Integer groupCount;
        /**
         * 项目数（结果明细行数，检验组合已拆到单项）
         */
        private Integer itemCount;
        /**
         * 异常项目数
         */
        private Integer abnormalCount;
        /**
         * 待查项目数
         */
        private Integer pendingCount;
        /**
         * 备注
         */
        private String remark;
        /**
         * 详情接口返回明细
         */
        private List<ResultVO> results;
    }

    @Data
    public static class ResultVO {
        @JsonSerialize(using = ToStringSerializer.class)
        private Long id;
        /**
         * 项目来源（1-检验项目 2-检查项目 3-一般检查）
         */
        private Integer itemSource;
        /**
         * 来源目录项目ID
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long itemId;
        /**
         * 来源目录项目编码
         */
        private String itemCode;
        /**
         * 项目名称
         */
        private String itemName;
        /**
         * 组合/项目组名称（血常规、肝功能九项等）
         */
        private String groupName;
        /**
         * 项目类型
         */
        private Integer itemType;
        private String refStandard;
        /**
         * 计量单位
         */
        private String unit;
        private String resultValue;
        private Integer abnormalFlag;
        private String summaryText;
        private String checkerName;
        /**
         * 医技执行记录（0/空=体检自录）
         */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long techRecordId;
        private Integer techRecordType;
        private String techRecordNo;
        private Integer techRecordStatus;
        /**
         * 结果来源（1-体检录入 2-医技回传）
         */
        private Integer resultSource;
        /**
         * 防疫/传染病项目（0-否 1-是）
         */
        private Integer publicHealthFlag;
        private LocalDateTime resultTime;
    }
}
