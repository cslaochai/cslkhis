package com.his.outpatient.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 导诊台综合服务登记（失物招领 / 证明盖章 / 报告补打邮寄 / 陪诊志愿者）。
 *
 * <p>一条登记一件事：登记即待办，办结写办结人、办结时间、领用人；不办挂号收费与医保结算。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_frontdesk_service_record")
public class FrontDeskServiceRecord extends BaseEntity {

    /** 逻辑删除标志（0 未删除 1 已删除） */
    @TableLogic
    private Integer delFlag;

    /** 服务类型（1-失物招领 2-证明盖章 3-报告补打/邮寄 4-陪诊/志愿者） */
    private Integer serviceType;

    /** 事项内容（失物描述/证明名称/报告名称/陪诊事由） */
    private String itemDesc;

    /** 联系人姓名（患者或家属） */
    private String contactName;

    /** 联系人手机号（展示时脱敏） */
    private String contactPhone;

    /** 证明类型（诊断证明/病假条/病历复印，仅证明盖章用） */
    private String certType;

    /** 份数（证明盖章用） */
    private Integer copies;

    /** 报告号/检查号（报告补打用） */
    private String reportNo;

    /** 快递公司（报告邮寄用） */
    private String expressCompany;

    /** 快递单号（报告邮寄用） */
    private String expressNo;

    /** 发生时间（拾获/开具/申请时间） */
    private LocalDateTime occurTime;

    /** 领用人/认领人（办结时填） */
    private String receiverName;

    /** 办结时间 */
    private LocalDateTime closeTime;

    /** 办结人 */
    private String closeBy;

    /** 办结说明 */
    private String closeRemark;

    /** 状态（1-待办 2-已办结 3-已作废） */
    private Integer status;

    /** 备注 */
    private String remark;
}
