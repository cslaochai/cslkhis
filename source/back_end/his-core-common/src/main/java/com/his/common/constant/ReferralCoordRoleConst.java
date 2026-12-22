package com.his.common.constant;

import java.util.List;

/**
 * 转诊协调岗角色码（{@code sys_role.role_code}）。
 *
 * <p>转诊的业务归属是<b>医务科</b>，不是当日行政总值班。依据 国卫办医政发〔2024〕21 号
 * 《关于加强首诊和转诊服务提升医疗服务连续性的通知》：医疗机构要设立转诊中心，或指定固定职能部门
 * 承担患者转诊服务工作，接诊医师把转诊需求上传至该职能部门，由其对外联系协调。院内落地口径与
 * 济南市第一人民医院（医务科监管、门诊部/急诊科实施）、宁阳县华丰镇卫生院（上转单上报双向转诊
 * 办公室即医务科）一致。
 *
 * <p>行政总值班按职能科室滚动排班（湘雅二院桂林医院、济南五院等制度：党群/行政/后勤中层轮流），
 * 轮到信息科就是信息科接单 —— 那等于没有归属。总值班的定位是「<b>非办公时间</b>代表院长处理事务」，
 * 所以只在非办公时间代接，次日回交医务科。
 *
 * <p>两个角色是<b>同一个岗位集合</b>的两个来源（医务科管理员 + 医务调配员），在岗人员都发：
 * 谁先办谁闭环，办完由 closeTodoByBiz 把其他人的同名待办一起收口。
 */
public final class ReferralCoordRoleConst {

    /**
     * 医务科管理员：双向转诊办公室主岗
     */
    public static final String MEDICAL_ADMIN = "10036";

    /**
     * 医务调配员：跨院转运与接收机构调配
     */
    public static final String MEDICAL_DISPATCH = "10045";

    /**
     * 转诊协调岗角色码：在此列出的角色，其在岗人员都承接转诊协调待办
     */
    public static final List<String> COORDINATOR_ROLES = List.of(MEDICAL_ADMIN, MEDICAL_DISPATCH);

    private ReferralCoordRoleConst() {
    }
}
