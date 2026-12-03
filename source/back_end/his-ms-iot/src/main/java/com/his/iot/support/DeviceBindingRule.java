package com.his.iot.support;

import java.util.Set;

/**
 * 设备绑定规则：哪些设备可以挂到患者身上。
 *
 * <p>设备按"服务对象"分三类，绑定语义完全不同，不能一套逻辑套到底：
 * <ol>
 *   <li><b>随人设备</b>：一段时间内只服务一个患者——输液泵、床旁监护仪、呼吸机、透析机、暖箱。
 *       绑定对象是「在院就诊（admission_id）」，床位只作绑定当时的快照（患者会转床，床位本身也是设备）；</li>
 *   <li><b>随单设备</b>：共享资源，服务对象是"一单任务"——CT、MR、DR、超声。绑的是检查单
 *       （accessionNumber）而不是人，扫完即释放，永远不产生设备—患者绑定；</li>
 *   <li><b>无绑定</b>：冷链、环境、气体、药柜、消毒、纯水、配电、机器人、资产标签、除颤仪（急救共享）、
 *       床垫（跟床不跟人）。只报自身状态，不挂患者。</li>
 * </ol>
 *
 * <p>默认拒绝：未列入白名单的类型一律不能绑人。新增设备类型要绑人时，先在这里登记，
 * 避免共享设备被误绑到某个患者身上，产生"这台 CT 挂在张三名下"的假数据。
 */
public final class DeviceBindingRule {

    /** 允许绑定到患者（在院就诊）的设备类型 */
    private static final Set<String> PATIENT_BINDABLE = Set.of(
            "infusion",     // 输液泵：跟患者走，换泵才换绑
            "monitor",      // 床旁监护仪：监护的是人，不是这张床
            "respirator",   // 呼吸机/麻醉机：上机期间只属于这位患者
            "dialysis",     // 透析机：一次透析只服务一位患者
            "incubator"     // 暖箱/辐射保暖台：一个箱只放一个新生儿
    );

    private DeviceBindingRule() {
    }

    /**
     * 该类型设备能否绑定患者。未知类型按"不可绑"处理（fail closed）。
     */
    public static boolean isPatientBindable(String deviceType) {
        return deviceType != null && PATIENT_BINDABLE.contains(deviceType);
    }

    /** 报错文案里列出允许的类型，省得调用方去翻代码 */
    public static String patientBindableTypes() {
        return String.join("/", PATIENT_BINDABLE.stream().sorted().toList());
    }
}
