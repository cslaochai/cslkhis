package com.his.patient.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.EqualsAndHashCode;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 体检结果明细实体（体检结果明细，登记时按套餐项目预生成空行）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_checkup_result")
public class BizCheckupResult extends BaseEntity {

    /**
     * 体检登记ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long recordId;

    /**
     * 项目来源（1-检验项目 2-检查项目 3-一般检查）
     */
    private Integer itemSource;

    /**
     * 来源目录项目ID（sys_laboratory_item / sys_inspection_item / sys_treatment_item）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long itemId;

    /**
     * 来源目录项目编码（结果回写与报告对码用）
     */
    private String itemCode;

    /**
     * 项目名称（取目录项目名，冗余快照）
     */
    private String itemName;

    /**
     * 组合/项目组名称（血常规、肝功能九项等；检查与一般检查等于项目名）
     */
    private String groupName;

    /**
     * 项目类别（1-检验 2-检查 3-一般）
     */
    private Integer itemType;

    /**
     * 参考范围
     */
    private String refStandard;

    /**
     * 计量单位
     */
    private String unit;

    /**
     * 结果值/所见
     */
    private String resultValue;

    /**
     * 异常标志（0-正常 1-异常 2-待查）
     */
    private Integer abnormalFlag;

    /**
     * 单项小结/建议
     */
    private String summaryText;

    /**
     * 检查/检验医师
     */
    private String checkerName;

    /**
     * 医技执行记录ID（0-未下医技单）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long techRecordId;

    /**
     * 医技记录类型（1-检验 2-检查）
     */
    private Integer techRecordType;

    /**
     * 医技执行记录号（快照，报告上展示“来自 XX 报告”）
     */
    private String techRecordNo;

    /**
     * 医技记录状态快照（检查1-7 / 检验1-8，含义由医技码表解释）
     */
    private Integer techRecordStatus;

    /**
     * 结果来源（1-体检录入 2-医技回传）
     */
    private Integer resultSource;

    /**
     * 防疫/传染病项目（0-否 1-是；签发前做报卡硬闸）
     */
    private Integer publicHealthFlag;

    /**
     * 结果录入时间
     */
    private LocalDateTime resultTime;

    /**
     * 删除标志（0-正常 1-删除）
     */
    private Integer delFlag;

    /**
     * 备注
     */
    private String remark;
}
