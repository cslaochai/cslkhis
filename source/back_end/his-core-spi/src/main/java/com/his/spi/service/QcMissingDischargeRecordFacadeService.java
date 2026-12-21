package com.his.spi.service;

import com.his.spi.dto.QcMissingDischargeRecordDTO;

/**
 * 病案时限缺陷登记端口（实现在 his-ms-clinical）。
 *
 * <p>只承担一件事：把「出院后 24 小时仍未建立出院记录」登记成一条 F08 病案质控缺陷。
 * 住院侧负责判定「谁该写、超时多久」，质控域负责落单与评分，两边各守事实。
 */
public interface QcMissingDischargeRecordFacadeService {

    /**
     * 登记一条出院记录缺失的时限缺陷。
     *
     * <p>幂等：同一份病案首页已有 F08 明细时直接返回 false，不重复开单
     * （定时扫描每一轮都会把同一批患者捞出来，不幂等就是一小时一张重复质控单）。
     *
     * @return true = 本次新落了质控单；false = 已存在或入参不完整，跳过
     */
    boolean reportMissingDischargeRecord(QcMissingDischargeRecordDTO dto);
}
