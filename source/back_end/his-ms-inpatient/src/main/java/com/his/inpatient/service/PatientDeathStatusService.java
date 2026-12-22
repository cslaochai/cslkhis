package com.his.inpatient.service;

import java.time.LocalDateTime;

/**
 * 患者死亡事实与患者主索引之间的桥梁。
 *
 * <p>主索引上的 {@code death_flag} 是全院唯一判据（挂号、预约、入院都看它），
 * 证据却分散在住院域三张事实表：死亡离院（biz_discharge.death_flag）、
 * 已开具的死亡证明、已确认的死亡登记。本服务负责在两者之间换算。</p>
 */
public interface PatientDeathStatusService {

    /**
     * 登记死亡事实：死亡离院、证明签发、死亡登记确认三处写入口各调一次。
     * 死亡时间以最早证据为准，后补入口不推翻先落的那一刻。
     */
    void markDeceased(Long patientId, LocalDateTime deathTime);

    /**
     * 按现存证据重算死亡标志：三条证据（死亡离院 / 已开具证明 / 已确认登记）任一仍在即保持死亡，
     * 全部不在才撤销。证明作废、登记作废调它——作废的是文书，不是「人已死亡」这一事实。
     */
    void refreshByEvidence(Long patientId);
}
