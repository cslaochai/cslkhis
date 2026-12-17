package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 医保目录对照表（biz_yb_mapping）的院内项目类型。
 *
 * <p>与 {@link PaymentItemTypeEnum} 不是同一套口径：后者是收费记账的项目大类（西药／中成药／饮片各占一码、
 * 手术单独一码），本枚举是医保四大目录的归口，只在「拿院内项目反查国家医保编码」时使用。
 * 两套之间的转换唯一点在 {@code YbMappingService#mappingItemTypeOf}（charge 模块），
 * 实时结算与 4101 结算清单共用同一份，别在别处再抄。
 */
@Getter
public enum YbMappingItemTypeEnum {

    DRUG(1, "药品"),
    TREATMENT(2, "诊疗项目"),
    LABORATORY(3, "检验项目"),
    CONSUMABLE(4, "耗材"),
    /**
     * 检查项目（院内字典 sys_inspection_item：CT／MR／DR／超声／内镜／心电）。
     *
     * <p>单列一类而不是并进诊疗：两张字典表的主键有交集（实测 5 个 id 相同），
     * 并进去会让 (item_type, item_id) 无法区分来源，LATERAL 等值 join 直接串行。
     * 国家目录侧这类项目同属「医疗服务项目」（catalog_type=3），不影响报盘口径。
     */
    EXAMINATION(5, "检查项目"),

    /**
     * 账单项目（字典外）：只出现在 {@code biz_settlement_bill_item}、五张院内字典都查不到的编码
     * （急诊诊查费 JZCF、住院床位费 BED-STD-3、早期英文码 LAB-CBC 等）。
     *
     * <p>不代表新的院内字典，item_id 恒为 0、按 item_code 挂对照；作用是把历史上绕过字典
     * 直接记账的编码收进对照台账，让 2206 明细也能带国家码。报盘时作为兜底口径：
     * 先按字典类型查，查不到再按本类型查（见 InsuranceRealTimeSettleServiceImpl#toFeeItems）。
     */
    LEDGER(6, "账单项目");

    private final int code;
    private final String label;

    YbMappingItemTypeEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static YbMappingItemTypeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (YbMappingItemTypeEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /**
     * 展示：合法→label；null/脏值→空串，绝不返回 null。
     */
    public static String getLabel(Integer code) {
        YbMappingItemTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /**
     * 调用方自带缺省文案。
     */
    public static String getLabel(Integer code, String defaultValue) {
        YbMappingItemTypeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /**
     * 异常/审计/合规：null/脏值→未知(n)，保留原始码值便于排查，绝不喂前端展示。
     */
    public static String getLabelOrUnknown(Integer code) {
        YbMappingItemTypeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
