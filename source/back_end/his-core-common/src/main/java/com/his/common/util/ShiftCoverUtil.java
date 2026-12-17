package com.his.common.util;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 班次时段判定 —— 「此刻谁在岗」的唯一实现。
 */
public final class ShiftCoverUtil {

    /**
     * 解析排班时间字符串（"08:00" / "08:00:00" / "8:00" 补零后）。
     *
     * @return 解析成功返回 {@link LocalTime}；入参为空或格式非法返回 {@code null}
     */
    public static LocalTime parseShiftTime(String text) {
        if (!TextUtil.hasText(text)) {
            return null;
        }
        String value = text.trim();
        // 库里混存 "8:00" 与 "08:00"，LocalTime.parse 只认两位小时
        if (value.length() == 4) {
            value = "0" + value;
        }
        try {
            return LocalTime.parse(value);
        } catch (Exception ex) {
            return null;
        }
    }

    /**
     * 判断时刻 now 是否落在 [start, end) 这个班次内。
     *
     * <p>两种班次形态：
     * <ul>
     *   <li><b>普通班</b>（start &lt;= end，如 08:00-12:00）：now ∈ [start, end)；</li>
     *   <li><b>跨零点夜班</b>（start &gt; end，如 20:00-08:00）：now ∈ [start, 24:00) ∪ [00:00, end)。</li>
     * </ul>
     *
     * @param now   待判定时刻，null 视为不在岗
     * @param start 班次开始，null 或格式非法视为不在岗
     * @param end   班次结束，null 或格式非法视为不在岗
     */
    public static boolean covers(LocalTime now, LocalTime start, LocalTime end) {
        if (now == null || start == null || end == null) {
            return false;
        }
        if (start.compareTo(end) <= 0) {
            return !now.isBefore(start) && now.isBefore(end);
        }
        // 跨零点：now 在起点之后（含），或 now 在终点之前（不含）
        return !now.isBefore(start) || now.isBefore(end);
    }

    /**
     * 便捷方法：直接吃排班表的字符串列。
     */
    public static boolean covers(LocalTime now, String startTime, String endTime) {
        return covers(now, parseShiftTime(startTime), parseShiftTime(endTime));
    }

    /**
     * 带排班日期的班次判定 —— 排班行只有「日期 + 起止时刻」，只看时刻会把昨天的班
     * 在今天同一钟点再算一遍（实测：12-15 的 16:00-00:00 前夜班，到 12-16 晚上仍被当成
     * 「此刻在岗」，急诊登记于是继续派给已经下班一天的人）。
     * <ul>
     *   <li><b>普通班</b>：只算排班日期当天；</li>
     *   <li><b>跨零点夜班</b>：当天 start 之后，或次日 end 之前。</li>
     * </ul>
     *
     * @param scheduleDate 排班日期，null 时退化为只看时刻（兼容无日期的调用）
     */
    public static boolean coversOn(LocalDate scheduleDate, LocalDateTime at, LocalTime start, LocalTime end) {
        if (at == null) {
            return false;
        }
        if (scheduleDate == null) {
            return covers(at.toLocalTime(), start, end);
        }
        if (start == null || end == null) {
            return false;
        }
        LocalTime now = at.toLocalTime();
        LocalDate day = at.toLocalDate();
        if (start.compareTo(end) <= 0) {
            return day.equals(scheduleDate) && covers(now, start, end);
        }
        if (day.equals(scheduleDate)) {
            return !now.isBefore(start);
        }
        return day.minusDays(1).equals(scheduleDate) && now.isBefore(end);
    }

    /**
     * 便捷方法：直接吃排班表的日期与字符串时刻列。
     */
    public static boolean coversOn(LocalDate scheduleDate, LocalDateTime at, String startTime, String endTime) {
        return coversOn(scheduleDate, at, parseShiftTime(startTime), parseShiftTime(endTime));
    }
}
