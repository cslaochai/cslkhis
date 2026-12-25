package com.his.spi.service;

import com.his.spi.dto.CssdDemandGenerateDTO;

/**
 * 器械包需求端口（手术域 → 消毒供应域的跨模块唯一入口）。
 *
 * <p>真实口径：器械包按台次走「排台定版 → 供应室按模板配包/灭菌/发放 → 手术间签收 → 术中清点 → 术后回收」，
 * 常规手术不设审批，靠模板 + 基数包运转。本端口只负责把「这台手术要哪几个包」落成需求单，
 * 配包/发放/签收由供应室与手术间在自己的页面推进。
 */
public interface CssdDemandFacadeService {

    /**
     * 排台定版后按术式带出器械包需求。
     *
     * <p>幂等：同一 applyId 已生成过未取消的需求单则跳过，重复定版/重排不会翻倍。
     * 术式目录未挂默认器械包时不生成（不硬塞包），返回 0 并留日志供医务科补配。
     *
     * @return 本次新生成的需求单行数
     */
    int generateByApply(CssdDemandGenerateDTO dto);

    /**
     * 手术停台/取消：该台未签收的需求单整批置「已取消」，已签收的不动（包已经在台上用过了）。
     *
     * @return 被取消的行数
     */
    int cancelByApply(Long applyId, String reason);
}
