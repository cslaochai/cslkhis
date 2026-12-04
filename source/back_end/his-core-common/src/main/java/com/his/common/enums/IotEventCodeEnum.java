package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 物联网设备事件码（biz_iot_event.event_code）→ 中文文案。
 * <p>
 * 码值来自设备/模拟器 MQTT 报文 {@code event} 字段，全仓唯一映射处；前端只渲染 {@code eventCodeText}。
 */
@Getter
public enum IotEventCodeEnum {

    CYCLE_ABORTED("CYCLE_ABORTED", "消毒中断"),
    CYCLE_STARTED("CYCLE_STARTED", "开始消毒"),
    CYCLE_COMPLETE("CYCLE_COMPLETE", "消毒完成"),
    LAMP_NEED_REPLACE("LAMP_NEED_REPLACE", "灯管接近寿命"),
    FILTER_LOW("FILTER_LOW", "滤网余量低"),
    OUT_OF_AREA("OUT_OF_AREA", "离开授权区域"),
    RETURNED("RETURNED", "返回授权区域"),
    DEVICE_OFFLINE("DEVICE_OFFLINE", "设备离线"),
    SIGNAL_WEAK("SIGNAL_WEAK", "定位信号弱"),
    POSITION_UNKNOWN("POSITION_UNKNOWN", "位置未知"),
    LOW_BATTERY("LOW_BATTERY", "电量低，请更换电池"),
    TAG_TAMPER("TAG_TAMPER", "腕带被拆"),
    MATCH_LOST("MATCH_LOST", "母婴配对丢失"),
    MATCH_RESTORED("MATCH_RESTORED", "配对恢复"),
    BED_EXIT("BED_EXIT", "患者离床"),
    BED_RETURN("BED_RETURN", "患者回床"),
    VITAL_ABNORMAL("VITAL_ABNORMAL", "生命体征异常"),
    VITAL_RECOVER("VITAL_RECOVER", "生命体征恢复"),
    BED_EXIT_LONG("BED_EXIT_LONG", "离床超时"),
    DOOR_OPEN("DOOR_OPEN", "门开启"),
    DOOR_CLOSED("DOOR_CLOSED", "门关闭"),
    COMPRESSOR_FAULT("COMPRESSOR_FAULT", "压缩机异常"),
    TEMP_HIGH("TEMP_HIGH", "温度超上限"),
    TEMP_RECOVER("TEMP_RECOVER", "温度恢复"),
    TASK_START("TASK_START", "配送任务开始"),
    ELEVATOR_WAIT("ELEVATOR_WAIT", "机器人等电梯"),
    TASK_COMPLETE("TASK_COMPLETE", "配送任务完成"),
    TASK_RESUME("TASK_RESUME", "任务断点续跑"),
    CARGO_LOADED("CARGO_LOADED", "装车完成"),
    CARGO_UNLOAD("CARGO_UNLOAD", "货物转交暂存"),
    CHARGE_COMPLETE("CHARGE_COMPLETE", "充电完成"),
    CHARGE_RELEASE("CHARGE_RELEASE", "离桩发车待命"),
    BATTERY_LOW("BATTERY_LOW", "电量低"),
    BATTERY_EMPTY("BATTERY_EMPTY", "电量耗尽"),
    BATTERY_REPLACED("BATTERY_REPLACED", "已更换电池，电量恢复"),
    POWER_LOST("POWER_LOST", "市电断开，转后备电池"),
    POWER_BACK("POWER_BACK", "市电恢复"),
    SWAP_OUT("SWAP_OUT", "设备下机（换机）"),
    TREATMENT_DONE("TREATMENT_DONE", "透析疗程完成"),
    TMP_HIGH("TMP_HIGH", "跨膜压超限"),
    PRESSURE_LOW("PRESSURE_LOW", "压力偏低"),
    PRESSURE_RECOVER("PRESSURE_RECOVER", "压力恢复"),
    REGULATOR_FAULT("REGULATOR_FAULT", "减压阀异常"),
    OCCLUSION("OCCLUSION", "管路阻塞"),
    OCCLUSION_CLEARED("OCCLUSION_CLEARED", "阻塞解除"),
    INFUSION_DONE("INFUSION_DONE", "输液结束"),
    BAG_REPLACED("BAG_REPLACED", "已换瓶"),
    NEAR_EMPTY("NEAR_EMPTY", "余量不足"),
    CABINET_OPEN("CABINET_OPEN", "药柜开柜"),
    DRUG_PICKED("DRUG_PICKED", "取用药"),
    STOCK_LOW("STOCK_LOW", "库存不足"),
    STOCK_REFILLED("STOCK_REFILLED", "库存已补充"),
    // 生命支持：呼吸机/麻醉机
    AIRWAY_PRESSURE_HIGH("AIRWAY_PRESSURE_HIGH", "气道压过高"),
    O2_SUPPLY_LOW("O2_SUPPLY_LOW", "气源压力低"),
    VENT_DISCONNECT("VENT_DISCONNECT", "呼吸管路脱开"),
    // 床旁监护仪：患者病理状态（恢复事件 ROSC 与 VITAL_RECOVER 同类）
    HYPERTENSION("HYPERTENSION", "血压升高"),
    HYPOTENSION("HYPOTENSION", "血压偏低"),
    TACHYCARDIA("TACHYCARDIA", "窦性心动过速"),
    BRADYCARDIA("BRADYCARDIA", "窦性心动过缓"),
    TACHYPNEA("TACHYPNEA", "呼吸急促"),
    LOW_SPO2("LOW_SPO2", "低氧血症"),
    APNEA("APNEA", "呼吸暂停"),
    FEVER("FEVER", "体温升高"),
    AFIB("AFIB", "心房颤动"),
    PVC("PVC", "室性早搏"),
    VFIB("VFIB", "心室颤动"),
    CARDIAC_ARREST("CARDIAC_ARREST", "心脏停搏"),
    ROSC("ROSC", "自主循环恢复"),
    // 急救：除颤仪/AED
    SELFTEST_FAILED("SELFTEST_FAILED", "设备自检未通过"),
    PAD_EXPIRED("PAD_EXPIRED", "除颤电极片过期"),
    SHOCK_DELIVERED("SHOCK_DELIVERED", "已放电除颤"),
    // 新生儿：暖箱/辐射保暖台
    INCUBATOR_OVER_TEMP("INCUBATOR_OVER_TEMP", "箱温超限"),
    O2_CONC_LOW("O2_CONC_LOW", "氧浓度偏低"),
    // 消毒供应：灭菌器/洗消机
    STERILIZE_FAILED("STERILIZE_FAILED", "灭菌程序失败"),
    BI_POSITIVE("BI_POSITIVE", "生物监测阳性"),
    // 后勤保障：纯水/配电
    CONDUCTIVITY_HIGH("CONDUCTIVITY_HIGH", "电导率超标"),
    CHLORINE_HIGH("CHLORINE_HIGH", "余氯超标"),
    WATER_FLOW_LOW("WATER_FLOW_LOW", "产水量不足"),
    UPS_BATTERY_LOW("UPS_BATTERY_LOW", "后备电池电量低"),
    LOAD_HIGH("LOAD_HIGH", "配电负载率过高"),
    // 影像设备：检查流程与球管温度
    STUDY_START("STUDY_START", "检查开始"),
    STUDY_RECON("STUDY_RECON", "图像重建中"),
    STUDY_COMPLETE("STUDY_COMPLETE", "检查完成"),
    TUBE_HOT("TUBE_HOT", "球管过热");

    private final String code;
    private final String label;

    IotEventCodeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static IotEventCodeEnum fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (IotEventCodeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(String code) {
        IotEventCodeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(String code, String defaultValue) {
        IotEventCodeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(String code) {
        IotEventCodeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
