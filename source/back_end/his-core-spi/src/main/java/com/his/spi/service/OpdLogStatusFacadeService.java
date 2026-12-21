package com.his.spi.service;

/**
 * 门诊日志状态端口：账单/队列状态一变，「就诊状态」冗余列（{@code biz_appoint_info.log_status}）
 * 要跟着刷新，否则门诊日志列表仍显示旧状态。
 *
 * <p>收费模块手里只有账单 ID，不引入挂号表，故按账单刷新；实现方是挂号表的宿主模块（门诊）。
 */
public interface OpdLogStatusFacadeService {

    /**
     * 按挂号费账单刷新对应挂号记录的就诊状态。
     *
     * @param billId 挂号费结算账单 ID，无账单传 null 直接忽略
     */
    void refreshByBill(Long billId);
}
