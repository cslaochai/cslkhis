package com.his.spi.service;

import com.his.spi.dto.AdmissionTeamBindDTO;

/**
 * 住院管床团队自动带出端口。
 *
 * <p>由住院模块在分床、换床时调用：按病区包床配置把「主管医师 / 主诊组长 / 责任护士」
 * 落到患者级的 biz_attending_relation / biz_charge_nurse_relation 上。
 * 已存在有效关系的角色不覆盖 —— 人工改过的归属优先于配置层默认值。
 */
public interface AdmissionTeamBindFacadeService {

    /**
     * 自动带出管床团队（幂等：已有有效关系的角色跳过）
     *
     * @return 实际新建的关系条数
     */
    int autoBindTeam(AdmissionTeamBindDTO dto);
}