package com.his.spi.service;

import com.his.spi.vo.YbChronicRegBriefVO;

import java.util.List;

/**
 * 医保慢特病备案的取数端口（纯读，实现只注入备案 mapper）。
 *
 * <p>用途：临床侧慢病建档列表要标出「认定了但没有医保备案」——认定是院内长处方资格，
 * 备案是医保待遇，两件事必须能一眼对上，否则患者拿了长处方去结算被拒，谁都说不清卡在哪一步。
 */
public interface YbChronicRegFacadeService {

    /**
     * 按患者批量取备案（含已注销/已驳回，供调用侧自行选优并展示原因）。
     *
     * @param patientIds 患者ID集合
     * @return 备案摘要，同一患者可能多条（不同病种/历史记录）；无备案返回空集合
     */
    List<YbChronicRegBriefVO> listByPatients(List<Long> patientIds);
}
