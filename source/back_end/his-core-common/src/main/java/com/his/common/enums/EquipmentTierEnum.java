package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 手术室装备配置档位（biz_operation_room_equipment.tier）。
 * <p>
 * 码值与档位口径取自 WS/T 835—2024《手术室医学装备配置标准》附录 A：
 * A 档为各级医院应配，B 档为三级医院应配，C 档为可选配。
 * 该列是清单条目的属性，不是设备台账状态（台账状态见 {@link EquipmentStatusEnum}）。
 */
@Getter
public enum EquipmentTierEnum {

    A(1, "A-基础必配"),
    B(2, "B-三级增配"),
    C(3, "C-选配");

    private final int code;
    private final String label;

    EquipmentTierEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static EquipmentTierEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (EquipmentTierEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /**
     * 展示：合法→label；null/脏值→空串，绝不返回 null
     */
    public static String getLabel(Integer code) {
        EquipmentTierEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /**
     * 调用方自带缺省文案
     */
    public static String getLabel(Integer code, String defaultValue) {
        EquipmentTierEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /**
     * 异常/审计/合规：null/脏值→未知(n)，保留原始码值便于排查，不喂前端展示
     */
    public static String getLabelOrUnknown(Integer code) {
        EquipmentTierEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
