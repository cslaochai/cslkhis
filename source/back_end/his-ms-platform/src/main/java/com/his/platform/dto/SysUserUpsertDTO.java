package com.his.platform.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 用户新增/编辑DTO
 */
@Data
public class SysUserUpsertDTO {

    /**
     * 用户ID，新增时为空，修改时必填
     */
    private Long id;

    /**
     * 用户名（登录账号）：无需前端传值，服务层按「姓名全拼、重名加数字后缀」生成。
     *
     * <p>空串/空值一律视为「按真实姓名生成」；传了值则作为基串（历史账号、内部脚本用），重复时自动顺延编号。
     */
    private String userName;

    /**
     * 真实姓名
     */
    private String realName;

    /**
     * 用户类型（1-系统用户 2-外部用户）
     */
    @AllowedValues(values = {"1", "2"}, message = "用户类型取值不合法")
    private Integer userType;

    /**
     * 启用状态（his_enable_status：0-禁用 1-启用）
     */
    @AllowedValues(values = {"0", "1"}, message = "启用状态取值不合法")
    private Integer status;

    /**
     * 性别（性别字典口径：1-男 2-女 9-未知）
     */
    @AllowedValues(values = {"1", "2", "9"}, message = "性别取值不合法")
    private Integer gender;

    /**
     * 手机号码
     */
    private String phone;

    /**
     * 电子邮箱
     */
    private String email;

    /**
     * 岗位列表（角色 × 科室）：执业科室与角色的唯一配置入口。
     *
     * <p>不再单独接收 deptIds / roleCodes / deptId —— 那三份是同一件事的四个说法，
     * 各自能配出一份互不对应的数据，拼出「医生 · 药房」这种不存在的身份。
     * 主科室由后端取主岗位所在科室回填，见 {@code SysUserServiceImpl#syncPrimaryDept}。
     */
    @Valid
    private List<EmployeePostDTO> posts;

    /**
     * 员工类型（1-医生 2-护士 3-收费员 4-药剂师 5-管理员 6-其他）。
     *
     * <p>院内用户建号会同时建员工档案，类型由调用方给：仿真/批量建号按人传（护士传 2），
     * 界面不传按 1。缺这一维时档案一律落默认 1，护士会被记成医生。
     */
    @AllowedValues(values = {"1", "2", "3", "4", "5", "6"}, message = "员工类型取值不合法")
    private Integer empType;

    /**
     * 职称
     */
    private String title;

    /**
     * 职位
     */
    private String position;

    /**
     * 专业特长
     */
    private String specialty;

    /**
     * 学历（字典 his_education：1博士 2硕士 3本科 4大专 5中专）
     */
    @AllowedValues(values = {"1", "2", "3", "4", "5"}, message = "学历不合法")
    private String education;

    /**
     * 出生日期
     */
    private LocalDate birthDate;

    /**
     * 身份证号（院内用户必填，18 位）。
     *
     * <p>必填由服务层判（{@code SysUserServiceImpl#addUser}）：新建院内用户会同时建员工档案，
     * 没有身份证的档案对不上人。编辑时传空表示「本次不改」，不会把已登记的证件号洗掉。
     */
    @Pattern(regexp = "^$|^[0-9]{17}[0-9Xx]$", message = "身份证号须为 18 位（末位可为 X）")
    private String idCard;

    /**
     * 是否专家：0-否 1-是
     */
    @AllowedValues(values = {"0", "1"}, message = "是否专家取值不合法")
    private Integer isExpert;

    /**
     * 专家号价格，单位：元
     */
    private BigDecimal expertPrice;

    /**
     * 变更原因（审计登记用，不落 sys_user）。
     *
     * <p>账号是权限的载体：新开一个能登录的账号、把停用的人重新启用，都要能回答"谁申请的、为什么"。
     * 只写进 sys_field_change_log.remark，故这里不挂 @NotBlank —— 脚本/内部调用没有原因不应 400，
     * 必填由界面表单把关。
     */
    private String reason;
}
