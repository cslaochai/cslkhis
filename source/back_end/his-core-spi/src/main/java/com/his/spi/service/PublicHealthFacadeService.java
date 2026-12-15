package com.his.spi.service;

import java.time.LocalDateTime;

/**
 * 公共卫生端口（实现落在 his-ms-clinical）：体检签发前判断防疫/传染病阳性是否已开报卡。
 */
public interface PublicHealthFacadeService {

    /**
     * 患者在某时点之后是否开过有效传染病报卡（已退报的不算）。
     *
     * <p>体检签发用：PPD/乙肝/梅毒/HIV 等防疫项目阳性，必须有报卡才允许出报告。
     * 报卡与体检登记不做字段强绑（报卡是临床医生填的），按「同一患者 + 体检日之后开卡」认。</p>
     *
     * @param patientId 患者ID
     * @param since     起始时间（含）
     * @return true=存在有效报卡
     */
    boolean hasActiveInfectiousReport(Long patientId, LocalDateTime since);
}