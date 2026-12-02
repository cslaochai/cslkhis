package com.his.spi.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 参保核验结果（登记环节用：只查人在不在，不算费用）。
 */
@Data
public class InsuredVerifyVO implements Serializable {

    /**
     * 参保库是否查到此卡号
     */
    private boolean found;

    /**
     * 参保状态是否正常
     */
    private boolean active;

    /**
     * 险种（城镇职工医保/城乡居民医保/公费医疗）
     */
    private String insuranceType;

    /**
     * 参保人姓名
     */
    private String name;

    /**
     * 异常说明（未参保/停保/身份不符/平台不可用）
     */
    private String errMsg;

    /**
     * 参保地（中文名，如 长沙市/株洲市）
     */
    private String insuredArea;

    /**
     * 是否异地参保（参保地不是本市）
     */
    private boolean outArea;

    /**
     * 待遇是否成立（2001 的结论；未做待遇检查时为 null）
     */
    private Boolean entitled;

    /**
     * 待遇快照文案（写入入院记录 / 结算留痕：待遇正常或异地备案是否生效）
     */
    private String treatyMsg;
}
