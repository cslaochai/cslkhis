package com.his.charge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 费用日汇总：按日 × 科室 × 项目类型 × 就诊类型预聚合。
 *
 * <p>派生数据，不是业务实体——没有 del_flag，维护时按天整段物理重算
 * （{@code FeeDailySummaryTrigger}），不做软删。
 */
@Data
@TableName("biz_fee_daily_summary")
public class BizFeeDailySummary {

    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 记账日期
     */
    private LocalDate statDate;

    /**
     * 费用归属科室ID（无科室归0）
     */
    private Long deptId;

    /**
     * 项目类型（1-挂号费 2-西药 3-中成药 4-中药饮片 5-检查 6-检验 7-治疗 8-耗材 9-手术）
     */
    private Integer itemType;

    /**
     * 就诊类型（1-门诊 2-住院）
     */
    private Integer encounterType;

    /**
     * 金额合计（含红冲负行）
     */
    private BigDecimal amount;

    /**
     * 记账行数
     */
    private Integer feeCount;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
