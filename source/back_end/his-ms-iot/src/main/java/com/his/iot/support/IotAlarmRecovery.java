package com.his.iot.support;

import com.his.common.enums.IotEventCodeEnum;

import java.util.List;
import java.util.Map;

/**
 * 告警码 ← 设备侧「恢复事件」配对表。
 * <p>
 * 设备上报恢复事件（回区、配对恢复、温度回落…）时，把同设备同码的未处理告警自动销掉——
 * 这是告警闭环的第一条路（第二条是人工处理，第三条见 {@code IotAlarmAutoResolveTask} 的超时兜底）。
 * <p>
 * 只收「设备自己能证明故障已消失」的配对：灭菌程序失败、生物监测阳性、腕带被拆这类必须人工到现场确认，
 * 设备发个「正常」报文不代表问题解决，不进这张表。
 * <p>
 * 输液泵的 {@code BAG_REPLACED → NEAR_EMPTY/INFUSION_DONE} 不在这里：它已经由
 * {@code IotEventServiceImpl#closeBagTasksOnBagReplaced} 处理，两处都改同一批行会互相覆盖备注。
 */
public final class IotAlarmRecovery {

    /** 恢复事件码 → 需要一并销掉的告警码 */
    private static final Map<String, List<String>> RECOVERY_TO_ALARMS = Map.ofEntries(
            Map.entry(code(IotEventCodeEnum.RETURNED), List.of(code(IotEventCodeEnum.OUT_OF_AREA))),
            Map.entry(code(IotEventCodeEnum.MATCH_RESTORED), List.of(code(IotEventCodeEnum.MATCH_LOST))),
            Map.entry(code(IotEventCodeEnum.VITAL_RECOVER), List.of(code(IotEventCodeEnum.VITAL_ABNORMAL))),
            Map.entry(code(IotEventCodeEnum.BED_RETURN),
                    List.of(code(IotEventCodeEnum.BED_EXIT), code(IotEventCodeEnum.BED_EXIT_LONG))),
            Map.entry(code(IotEventCodeEnum.TEMP_RECOVER), List.of(code(IotEventCodeEnum.TEMP_HIGH))),
            Map.entry(code(IotEventCodeEnum.POWER_BACK), List.of(code(IotEventCodeEnum.POWER_LOST))),
            Map.entry(code(IotEventCodeEnum.BATTERY_REPLACED),
                    List.of(code(IotEventCodeEnum.BATTERY_LOW), code(IotEventCodeEnum.BATTERY_EMPTY))),
            Map.entry(code(IotEventCodeEnum.CHARGE_COMPLETE),
                    List.of(code(IotEventCodeEnum.BATTERY_LOW), code(IotEventCodeEnum.BATTERY_EMPTY))),
            Map.entry(code(IotEventCodeEnum.OCCLUSION_CLEARED), List.of(code(IotEventCodeEnum.OCCLUSION))),
            Map.entry(code(IotEventCodeEnum.PRESSURE_RECOVER), List.of(code(IotEventCodeEnum.PRESSURE_LOW))),
            Map.entry(code(IotEventCodeEnum.STOCK_REFILLED), List.of(code(IotEventCodeEnum.STOCK_LOW))),
            Map.entry(code(IotEventCodeEnum.ROSC),
                    List.of(code(IotEventCodeEnum.CARDIAC_ARREST), code(IotEventCodeEnum.VFIB)))
    );

    /**
     * 心跳判活类告警：没有对应的恢复报文，靠巡检查到「设备重新上报」来销警，
     * 由 {@code IotEventService#resolveRecoveredAlarms} 消费。
     */
    private static final List<String> HEARTBEAT_ALARMS = List.of(
            code(IotEventCodeEnum.DEVICE_OFFLINE),
            code(IotEventCodeEnum.SIGNAL_WEAK),
            code(IotEventCodeEnum.POSITION_UNKNOWN));

    private IotAlarmRecovery() {
    }

    /** 该恢复事件需要销掉的告警码清单；不是恢复事件则返回 null */
    public static List<String> alarmCodesOf(String recoveryCode) {
        return recoveryCode == null ? null : RECOVERY_TO_ALARMS.get(recoveryCode);
    }

    /** 心跳类告警码（设备重新上报即视为恢复） */
    public static List<String> heartbeatAlarms() {
        return HEARTBEAT_ALARMS;
    }

    private static String code(IotEventCodeEnum item) {
        return item.getCode();
    }
}