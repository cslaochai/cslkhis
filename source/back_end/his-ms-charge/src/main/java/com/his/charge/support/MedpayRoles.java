package com.his.charge.support;

/**
 * 医保付费域的岗位口径（sys_role.role_code）。
 *
 * <p>为什么这里要单独一把「岗位」尺子，而不是只用 sys_menu 的按钮权限码：
 * 分组模拟会写 {@code biz_drg_sim_result} / {@code biz_dip_sim_result}，出院结算还复用这批结果，
 * 它是医保经办岗的作业动作。而权限码是可以随时在「角色管理」里勾选的——系统管理员承担运维，
 * 习惯性会把按钮补齐，勾上就等于能跑（2026-11-29 就发生了一次：超管被授 9072/9074 后又能点模拟）。
 *
 * <p>所以模拟接口挂两道闸：{@code hasAuthority('report:drg:sim')}（能力开关）+ 岗位判定
 * （这是不是医保经办岗）。两道都过才放行，超管不再例外——超管要跑模拟，得先有一个医保经办岗。
 *
 * <p>新增医保经办岗（如医保办审核）时改这里一行即可；Controller 注解用 {@link #SETTLE_ROLE_EXPR}
 * 拼接，编译期常量，不要在各处写死角色编码。
 *
 * <p>只挂在 Controller 上：{@code SettlementBillServiceImpl} 出院结算内部复用的
 * {@code simulateByEncounter} 是服务间调用，不经过注解，不会因岗位闸把结算打断。
 */
public final class MedpayRoles {

    /**
     * 医保结算员（sys_role.role_code）
     */
    public static final String SETTLE_ROLE_CODE = "10027";

    /**
     * 模拟接口的岗位限定片段，与权限码拼成完整表达式：
     * {@code hasAuthority('report:drg:sim') and hasAnyAuthority('ROLE_10027')}。
     */
    public static final String SETTLE_ROLE_EXPR = "hasAnyAuthority('ROLE_" + SETTLE_ROLE_CODE + "')";

    private MedpayRoles() {
    }
}
