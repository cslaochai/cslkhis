package com.his.spi.service;

import com.his.spi.vo.GreenChannelBriefVO;

import java.util.Collection;
import java.util.List;

/**
 * 急诊绿色通道窄端口（表的宿主模块 = his-ms-outpatient）。
 *
 * <p>绿色通道登记在急诊记录上（胸痛中心 / 卒中中心 / 创伤中心），急诊转住院时回指入院记录。
 * 收费侧据此判断「这床是不是绿色通道病人」，从而不停费、不催缴。
 */
public interface GreenChannelFacadeService {

    /**
     * 该住院是否绿色通道入院。
     *
     * @return 胸痛中心 / 卒中中心 / 创伤中心；不是绿色通道或查不到返回 null
     */
    String greenChannelOf(Long admissionId);

    /**
     * 批量取绿色通道入院（只返回命中的行，非绿色通道的入院不在结果里）。
     */
    List<GreenChannelBriefVO> listGreenChannel(Collection<Long> admissionIds);
}
