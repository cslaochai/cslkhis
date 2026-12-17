package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 医用气体监测区域类型。
 * <p>
 * 与 {@link GasPointLevelEnum} 组成点位两维：区域类型说明"哪一类用气区域"，点位层级说明
 * "是区域报警器还是终端传感器"。真实医院以区域报警点为主（一条二级减压箱支路一个点，
 * 三路气压 O2/VAC/AIR 同点监测），终端级只在重点间/隔离间抽样。
 * <p>
 * 码值与 {@code biz_iot_device.area_type} 列注释逐字对齐；改造范围外的区域（血透、介入导管室、
 * 高压氧）先留码值占位，医院有该科室时直接落点，不再新建枚举。
 */
@Getter
public enum GasAreaTypeEnum {

    OPERATION(1, "手术部"),
    ICU(2, "重症医学科"),
    RESUSCITATION(3, "抢救室"),
    PACU(4, "麻醉恢复室"),
    ENDOSCOPY(5, "内镜中心"),
    DELIVERY(6, "产房"),
    NEONATAL(7, "新生儿科"),
    HEMODIALYSIS(8, "血液透析"),
    INTERVENTION(9, "介入导管室"),
    HYPERBARIC(10, "高压氧"),
    WARD(11, "普通病区"),
    GAS_SOURCE(12, "气源站");

    private final int code;
    private final String label;

    GasAreaTypeEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static GasAreaTypeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (GasAreaTypeEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(Integer code) {
        GasAreaTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        GasAreaTypeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        GasAreaTypeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
