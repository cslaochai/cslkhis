package com.his.pharmacy.support;

import java.util.Set;

/**
 * 抗菌药物处方权授予规则：《抗菌药物临床应用管理办法》（卫生部令第 84 号）第二十四条——
 * 具有高级专业技术职务任职资格的医师可授予特殊使用级；中级以上可授予限制使用级；初级可授予非限制使用级。
 *
 * <p>本院职称码取字典 {@code sys_hospital_title}：101 医士 / 102 医师 / 201 主治（主管）医师 /
 * 301 副主任医师 / 401 主任医师。药师、护师、技师的副主任档（302/303/304）不是医师职称，不能开处方，
 * 医士（员级）属未取得执业医师资格档，同样不授予。
 */
public final class AntibioticAuthRules {

    private AntibioticAuthRules() {
    }

    /**
     * 不予授予处方权（非医师序列、医士、职称为空）
     */
    public static final int NO_AUTH = 0;

    private static final Set<String> DOCTOR_TITLES = Set.of("101", "102", "201", "301", "401");

    /**
     * 该医师职称可授予的最高处方权级别（与 his_antibiotic_level 码值同口径：1 非限制 2 限制 3 特殊）；0 表示不授予。
     */
    public static int maxLevelOfTitle(String titleCode) {
        if (titleCode == null || titleCode.isBlank()) {
            return NO_AUTH;
        }
        return switch (titleCode.trim()) {
            // 高级（副主任/主任医师）→ 特殊使用级
            case "301", "401" -> 3;
            // 中级（主治/主管医师）→ 限制使用级
            case "201" -> 2;
            // 初级（医师）→ 非限制使用级；医士属员级，执业资格未定，留 NO_AUTH
            case "102" -> 1;
            default -> NO_AUTH;
        };
    }

    /**
     * 是否医师序列职称（有资格被授予处方权的前提，与级别上限分开判，报错文案才能说清是哪种不满足）
     */
    public static boolean isDoctorTitle(String titleCode) {
        return titleCode != null && DOCTOR_TITLES.contains(titleCode.trim());
    }
}
