package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 手术排台阶段：占位与定版分开。
 *
 * <p>占位 = 先把手术间与时段锁住（可在审批未完成时先抢资源），24 小时内未定版自动释放；
 * 定版 = 审批与麻醉派工都到位后对外承诺（发通知单、备台、备血）。这条边界就是「排台」与「审核」的闸门。
 */
@Getter
public enum OperationScheduleStageEnum {
    /** 未排台 */
    UNSCHEDULED(0, "未排台"),
    /** 已占位（待审批 / 待定版，超时自动释放） */
    OCCUPIED(1, "已占位"),
    /** 已定版（对外承诺，可术前核对、可发通知） */
    CONFIRMED(2, "已定版");

    private final int code;
    private final String label;

    OperationScheduleStageEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static OperationScheduleStageEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (OperationScheduleStageEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /** 展示：合法→label；null/脏值→空串 */
    public static String getLabel(Integer code) {
        OperationScheduleStageEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /** 调用方自带缺省文案 */
    public static String getLabel(Integer code, String defaultValue) {
        OperationScheduleStageEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /** 异常/审计：保留原始码值便于排查 */
    public static String getLabelOrUnknown(Integer code) {
        OperationScheduleStageEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}