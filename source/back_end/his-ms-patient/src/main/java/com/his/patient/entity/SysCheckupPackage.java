package com.his.patient.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.his.common.base.BaseEntity;
import lombok.EqualsAndHashCode;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 体检套餐实体（对齐 87 号建表体检套餐）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_checkup_package")
public class SysCheckupPackage extends BaseEntity {

    /**
     * 套餐名称
     */
    private String packageName;

    /**
     * 套餐编码
     */
    private String packageCode;

    /**
     * 适用性别:0-不限 1-男 2-女（性别字典口径）
     */
    private Integer genderLimit;

    /**
     * 套餐价格（元）
     */
    private BigDecimal price;

    /**
     * 原价（元）：保存时明细项目价格合计的快照。目录调价后仍保留当时的价格基线
     */
    private BigDecimal listPrice;

    /**
     * 套餐折扣率（套餐价/原价，1.0000 表示不打折）
     */
    private BigDecimal discountRate;

    /**
     * 最低折扣率（价格底线）：套餐价不得低于「原价 × 本值」
     */
    private BigDecimal floorRate;

    /**
     * 套餐说明
     */
    private String description;

    /**
     * his_enable_status:0-禁用 1-启用
     */
    private Integer status;

    /**
     * 定价审核状态（CheckupPackageReviewStatusEnum）：0-草稿 1-待审核 2-已生效 3-已驳回。
     * 只有「已生效 + 启用」的套餐才能用于体检登记
     */
    private Integer reviewStatus;

    /**
     * 提交审核人姓名
     */
    private String submitBy;

    /**
     * 提交审核时间
     */
    private LocalDateTime submitTime;

    /**
     * 审批人姓名
     */
    private String approveBy;

    /**
     * 审批时间
     */
    private LocalDateTime approveTime;

    /**
     * 审批意见（通过/驳回都留痕，驳回必填）
     */
    private String approveOpinion;

    /**
     * 删除标志（0-正常 1-删除）
     */
    private Integer delFlag;

    /**
     * 备注
     */
    private String remark;
}
