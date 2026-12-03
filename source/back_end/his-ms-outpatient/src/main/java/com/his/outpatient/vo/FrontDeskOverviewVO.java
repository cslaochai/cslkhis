package com.his.outpatient.vo;

import lombok.Data;

import java.io.Serializable;

/** 导诊服务台顶部概览 */
@Data
public class FrontDeskOverviewVO implements Serializable {

    /** 当前借出中（含超期） */
    private Long outCount;

    /** 超期未还 */
    private Long overdueCount;

    /** 今日借出 */
    private Long todayBorrowCount;

    /** 待办服务事项（失物/盖章/报告/陪诊合计） */
    private Long pendingServiceCount;

    /** 其中失物待认领 */
    private Long pendingLostCount;
}
