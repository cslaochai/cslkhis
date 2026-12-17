package com.his.spi.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 患者当前责任归属（跨模块取数用）：主管医师线 + 责任护士线，均已去重。
 *
 * <p>门牌、床头卡这类展示口径按患者汇总，不按房间/床位存值。
 */
@Data
public class WardPatientDutyVO implements Serializable {

    /**
     * 患者ID
     */
    private Long patientId;

    /**
     * 责任医师姓名（主管医师优先，其后主诊组长）
     */
    private List<String> doctorNames = new ArrayList<>();

    /**
     * 责任护士姓名
     */
    private List<String> nurseNames = new ArrayList<>();
}
