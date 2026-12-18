package com.his.common.support;

import com.his.common.exception.BusinessException;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * 病区收治范围校验。
 *
 * <p>病区不是中性的容器：儿科病区不收成人、产科病区不收男性、新生儿病区只收出生 28 天内的患儿。
 * 床位分配（留观/入院登记/分床）必须在服务端拦住「81 岁心衰住进急诊儿科」这类错误，
 * 不能只在排床界面上提示一句——接口照样能传进来，静态数据、仿真、第三方调用都会把脏数据写进病案。
 *
 * <p>规则按科室/病区名称关键词判定，与 {@code DiagnosisFitPolicy} 的科室适配同一口径
 * （三甲医院的实际配置也是挂在科室属性上的，不在这里硬编码具体院区数据）：
 * <ul>
 *   <li>新生儿科 / 新生儿病区：出生 28 天以内</li>
 *   <li>儿科 / 小儿内科 / 小儿外科：14 周岁以内（青春期特殊病种走会诊/转科，不在收治层开口子）</li>
 *   <li>妇科 / 产科 / 妇产：仅女性</li>
 *   <li>男科：仅男性</li>
 *   <li>成人病区不设年龄上限：成人可以住任何成人病区，只挡「成人进儿科、男性进产科」这类方向性错误</li>
 * </ul>
 */
public final class WardAdmissionPolicy {

    /** 儿科收治年龄上限（周岁，含） */
    public static final int PEDIATRIC_MAX_AGE = 14;
    /** 新生儿科收治日龄上限（天，含） */
    public static final int NEONATAL_MAX_AGE_DAYS = 28;

    private WardAdmissionPolicy() {
    }

    /**
     * 校验患者能否收治进该病区。
     *
     * @param wardName 病区名称
     * @param deptName 科室名称（病区未绑科室时传 null）
     * @param ageYears 年龄（周岁），未知传 null 表示不判
     * @param ageDays  日龄（仅新生儿口径用），未知传 null 由年龄折算
     * @param gender   性别（HIS 口径 1-男 2-女 9-未知），未知传 null/9 表示不判
     * @throws BusinessException 超出病区收治范围
     */
    public static void assertAdmittable(String wardName, String deptName,
                                        Integer ageYears, Integer ageDays, Integer gender) {
        String name = trim(wardName) + trim(deptName);
        if (name.isEmpty()) {
            return;
        }
        if (name.contains("新生儿")) {
            Integer days = ageDays != null ? ageDays : (ageYears == null ? null : ageYears * 365);
            if (days != null && days > NEONATAL_MAX_AGE_DAYS) {
                throw new BusinessException("该病区为新生儿病区，仅收治出生 " + NEONATAL_MAX_AGE_DAYS
                        + " 天内的患儿（本例 " + describeAge(ageYears, days) + "），请改收儿科或成人病区");
            }
            return;
        }
        if (isPediatric(name)) {
            if (ageYears != null && ageYears > PEDIATRIC_MAX_AGE) {
                throw new BusinessException("该病区为儿科病区，仅收治 " + PEDIATRIC_MAX_AGE
                        + " 周岁以内患者（本例 " + ageYears + " 岁），请改收对应专科病区");
            }
            return;
        }
        if (name.contains("妇科") || name.contains("产科") || name.contains("妇产")) {
            if (gender != null && gender == 1) {
                throw new BusinessException("该病区为" + (name.contains("产科") ? "产科" : "妇科")
                        + "病区，仅收治女性患者（本例男性），请改收对应专科病区");
            }
            return;
        }
        if (name.contains("男科") && gender != null && gender == 2) {
            throw new BusinessException("该病区为男科病区，仅收治男性患者（本例女性），请改收对应专科病区");
        }
    }

    /** 由出生日期推算年龄/日龄并校验，入院登记用这个重载（病案里的 age 可能没刷新）。 */
    public static void assertAdmittable(String wardName, String deptName,
                                        LocalDate birthDate, Integer gender) {
        Integer ageYears = null;
        Integer ageDays = null;
        if (birthDate != null) {
            LocalDate today = LocalDate.now();
            ageDays = (int) ChronoUnit.DAYS.between(birthDate, today);
            ageYears = (int) ChronoUnit.YEARS.between(birthDate, today);
        }
        assertAdmittable(wardName, deptName, ageYears, ageDays, gender);
    }

    private static boolean isPediatric(String name) {
        return name.contains("小儿") || name.contains("儿科")
                || name.contains("儿内") || name.contains("儿外");
    }

    private static String describeAge(Integer ageYears, Integer ageDays) {
        if (ageDays != null && ageDays <= 60) {
            return ageDays + " 天";
        }
        return (ageYears == null ? ageDays : ageYears) + " 岁";
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
