package com.his.spi.service;

/**
 * 灭菌批次锁定端口：灭菌器遥测报「生物监测阳性 / 灭菌程序失败」时，
 * 把该锅次近期还没发放出去的器械包退回清洗，避免无菌包继续发放到临床。
 * <p>
 * 契约放 his-core-spi，实现放宿主模块 his-ms-pharmacy 的 spi 包（跨模块只走端口）。
 */
public interface CssdBatchLockService {

    /**
     * 按灭菌器设备编号锁定批次。
     *
     * @param sterilizerNo 灭菌器设备编号（与 biz_iot_device.device_no、biz_cssd_pack.sterilizer_no 同口径，如 STER-01）
     * @param eventCode    触发事件码（BI_POSITIVE / STERILIZE_FAILED），写进追溯备注便于回溯
     * @param detail       设备上报的描述原文
     * @return 本次退回清洗的器械包数量
     */
    int lockBySterilizer(String sterilizerNo, String eventCode, String detail);
}
