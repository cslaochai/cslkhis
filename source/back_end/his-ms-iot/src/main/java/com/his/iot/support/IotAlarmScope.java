package com.his.iot.support;

/**
 * 事件归属范围判定：一条设备事件该不该进设备科的通知位。
 * <p>
 * 这里判的是「这是设备/资产本身出问题，还是患者状态变化」——设备科负责设备可用性，
 * 护理负责患者在床/体征。不做这个区分，设备科会被「患者离床」「体征恢复正常」这类
 * 每次翻身都产生的事件刷屏，真正要找的「泵坏了、信标没电了」反而被埋掉。
 * <p>
 * 注意：这是业务分类判断，不是码值→文案映射（文案唯一来源仍是 {@code IotEventCodeEnum}）。
 */
public final class IotAlarmScope {

    private IotAlarmScope() {
    }

    /**
     * true = 设备资产类异常，设备科必须收到；false = 患者状态类事件，只推使用科室。
     * 未知码按设备故障处理（宁多推一条，不漏一条真故障）。
     */
    public static boolean isDeviceFault(String eventCode) {
        if (eventCode == null || eventCode.isBlank()) {
            return true;
        }
        switch (eventCode) {
            // 患者状态：离床/回床/离床超时、体征异常与恢复、母婴配对状态、监护仪病理状态
            case "BED_EXIT":
            case "BED_RETURN":
            case "BED_EXIT_LONG":
            case "VITAL_ABNORMAL":
            case "VITAL_RECOVER":
            case "MATCH_LOST":
            case "MATCH_RESTORED":
            case "HYPERTENSION":
            case "HYPOTENSION":
            case "TACHYCARDIA":
            case "BRADYCARDIA":
            case "TACHYPNEA":
            case "LOW_SPO2":
            case "APNEA":
            case "CARDIAC_ARREST":
            case "FEVER":
            case "AFIB":
            case "PVC":
            case "VFIB":
            case "ROSC":
                return false;
            default:
                return true;
        }
    }
}
