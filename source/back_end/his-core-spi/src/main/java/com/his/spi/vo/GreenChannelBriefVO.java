package com.his.spi.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 住院的绿色通道归属（跨模块出参）。
 *
 * <p>绿色通道登记在急诊记录上（胸痛中心 / 卒中中心 / 创伤中心），急诊转住院时
 * {@code biz_emergency.admission_id} 回指入院记录，本 VO 就是把这条关系带出急诊模块的口径。
 */
@Data
public class GreenChannelBriefVO implements Serializable {

    /** 入院记录ID */
    private Long admissionId;

    /** 绿色通道（胸痛中心 / 卒中中心 / 创伤中心） */
    private String greenChannel;
}
