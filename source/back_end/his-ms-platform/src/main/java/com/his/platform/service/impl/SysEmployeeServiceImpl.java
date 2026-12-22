package com.his.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.BizTypeEnum;
import com.his.common.enums.EnableStatusEnum;
import com.his.common.enums.EmploymentStatusEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.SensitiveMaskUtil;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.platform.constant.SignConst;
import com.his.platform.dto.EmployeeLeaveDTO;
import com.his.platform.dto.EmployeePostDTO;
import com.his.platform.dto.EmployeeQueryDTO;
import com.his.platform.dto.EmployeeUpsertDTO;
import com.his.platform.entity.SysDepartment;
import com.his.platform.entity.SysEmployee;
import com.his.platform.entity.SysMedGroup;
import com.his.platform.entity.SysUser;
import com.his.platform.entity.SysWard;
import com.his.platform.mapper.SysDepartmentMapper;
import com.his.platform.mapper.SysEmployeeMapper;
import com.his.platform.mapper.SysMedGroupMapper;
import com.his.platform.mapper.SysUserMapper;
import com.his.platform.mapper.SysWardMapper;
import com.his.platform.service.DeptScopeService;
import com.his.platform.service.EmployeePostService;
import com.his.platform.service.RedisSequenceService;
import com.his.platform.service.SignCertService;
import com.his.platform.service.SysEmployeeService;
import com.his.platform.service.SysMessageService;
import com.his.platform.service.UserIdentityCache;
import com.his.platform.support.EmployeeDispatchScope;
import com.his.platform.vo.EmployeePostVO;
import com.his.platform.vo.EmployeeVO;
import com.his.platform.vo.SignCertVO;
import com.his.spi.dto.SignCertKeygenDTO;
import com.his.spi.dto.SignCertRevokeDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class SysEmployeeServiceImpl extends ServiceImpl<SysEmployeeMapper, SysEmployee> implements SysEmployeeService {

    private final SysEmployeeMapper sysEmployeeMapper;
    private final SysUserMapper sysUserMapper;
    private final SysMessageService sysMessageService;
    private final SysDepartmentMapper sysDepartmentMapper;
    private final SysWardMapper sysWardMapper;
    private final SysMedGroupMapper sysMedGroupMapper;
    private final RedisSequenceService redisSequenceService;
    private final EmployeePostService employeePostService;
    private final DeptScopeService deptScopeService;
    private final UserIdentityCache userIdentityCache;
    private final SignCertService signCertService;

    /**
     * 系统管理员角色编码（sys_role.role_code）：离职备案待办按权限码圈人时排除超管，
     * 否则每条离职都会给信息科管理员多推一条「请医务科备案」。
     */
    private static final String SYSTEM_ADMIN_ROLE_CODE = "10012";

    @Override
    public PageResult<EmployeeVO> listPage(EmployeeQueryDTO queryDTO) {
        LambdaQueryWrapper<SysEmployee> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(TextUtil.hasText(queryDTO.getEmpName()), SysEmployee::getEmpName, queryDTO.getEmpName())
                .like(TextUtil.hasText(queryDTO.getEmpCode()), SysEmployee::getEmpCode, queryDTO.getEmpCode())
                .eq(queryDTO.getEmpType() != null, SysEmployee::getEmpType, queryDTO.getEmpType())
                .eq(queryDTO.getStatus() != null, SysEmployee::getStatus, queryDTO.getStatus())
                .eq(queryDTO.getEmploymentStatus() != null, SysEmployee::getEmploymentStatus, queryDTO.getEmploymentStatus())
                .eq(TextUtil.hasText(queryDTO.getTitle()), SysEmployee::getTitle, queryDTO.getTitle())
                                .eq(TextUtil.hasText(queryDTO.getEducation()), SysEmployee::getEducation, queryDTO.getEducation())
                .like(TextUtil.hasText(queryDTO.getPhone()), SysEmployee::getPhone, queryDTO.getPhone())
                .ge(queryDTO.getHireDateStart() != null, SysEmployee::getHireDate, queryDTO.getHireDateStart())
                .le(queryDTO.getHireDateEnd() != null, SysEmployee::getHireDate, queryDTO.getHireDateEnd());
        applyDeptScope(wrapper, queryDTO);
        applyDispatchScope(wrapper);
        applyStaffTypeFilter(wrapper, queryDTO);
        applyRoleFilter(wrapper, queryDTO);
        wrapper.orderByAsc(SysEmployee::getEmpCode);

        Page<SysEmployee> page = sysEmployeeMapper.selectPage(
                new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize()), wrapper);

        List<EmployeeVO> resultList = page.getRecords().stream()
                .map(this::convertToVO)
                .peek(this::maskSensitive)
                .toList();

        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), resultList);
    }

    @Override
    public List<EmployeeVO> selectList(EmployeeQueryDTO queryDTO) {
        LambdaQueryWrapper<SysEmployee> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(TextUtil.hasText(queryDTO.getEmpName()), SysEmployee::getEmpName, queryDTO.getEmpName())
                .eq(queryDTO.getEmpType() != null, SysEmployee::getEmpType, queryDTO.getEmpType())
                .eq(queryDTO.getStatus() != null, SysEmployee::getStatus, queryDTO.getStatus())
                .eq(queryDTO.getEmploymentStatus() != null, SysEmployee::getEmploymentStatus, queryDTO.getEmploymentStatus());
        if (Boolean.TRUE.equals(queryDTO.getOnlyScheduled())) {
            applyScheduledFilter(wrapper, queryDTO);
        } else {
            if (!TextUtil.hasText(queryDTO.getRoleCode())) {
                applyDeptScope(wrapper, queryDTO);
            } else if (queryDTO.getDeptId() != null) {
                deptScopeService.resolveDeptId(queryDTO.getDeptId());
            }
            applyStaffTypeFilter(wrapper, queryDTO);
            applyRoleFilter(wrapper, queryDTO);
            applyScheduleScopeFilter(wrapper, queryDTO);
        }

        wrapper.last("ORDER BY id ASC");
        return sysEmployeeMapper.selectList(wrapper).stream()
                .map(this::convertToVO)
                .peek(this::maskSensitive)
                .toList();
    }

    /**
     * 「已排班员工」过滤（{@code onlyScheduled=true} 时走这里，替代默认的主科室/岗位科室口径）：
     * 区间内（startDate/endDate，可单边省略）在门诊号源表 {@code biz_clinic_source}（del_flag=0）
     * 存在排班记录的员工才返回。
     *
     * <p>与默认口径的两点区别：
     * <ul>
     *   <li>deptId 不再过滤员工主科室，而是过滤<b>排班的出诊科室</b>（cs.dept_id）——医生在哪个
     *       科室出诊是排班事实，与档案主科室无关（多点执业在同一表里各占一条排班）；</li>
     *   <li>数据权限按「授权科室内的排班」收口：传 deptId 先过
     *       {@link DeptScopeService#resolveDeptId}（越权科室直接报错）；没传 deptId 收口到
     *       {@code allowedDeptIds()}（全院角色物化为全科室集合，IN 条件不改变结果）。</li>
     * </ul>
     *
     * <p>日期是受控的 {@link LocalDate}，{@code toString()} 恒为 yyyy-MM-dd，直接拼 SQL 无注入面。
     */
    private void applyScheduledFilter(LambdaQueryWrapper<SysEmployee> wrapper, EmployeeQueryDTO queryDTO) {
        StringBuilder sql = new StringBuilder(256)
                .append("SELECT 1 FROM biz_clinic_source cs WHERE cs.doctor_id = sys_employee.id AND cs.del_flag = 0");
        if (queryDTO.getStartDate() != null || queryDTO.getEndDate() != null) {
            LocalDate start = queryDTO.getStartDate() != null ? queryDTO.getStartDate() : LocalDate.of(1900, 1, 1);
            LocalDate end = queryDTO.getEndDate() != null ? queryDTO.getEndDate() : LocalDate.of(9999, 12, 31);
            sql.append(" AND cs.schedule_date BETWEEN '").append(start).append("' AND '").append(end).append("'");
        }
        if (queryDTO.getDeptId() != null) {
            // 受限岗位传越权科室直接报错；全院角色（allowedDeptIds 物化为全集）返回原值
            deptScopeService.resolveDeptId(queryDTO.getDeptId());
            sql.append(" AND cs.dept_id = ").append(queryDTO.getDeptId());
            wrapper.exists(sql.toString());
            return;
        }
        Set<Long> allowed = deptScopeService.allowedDeptIds();
        if (allowed.isEmpty()) {
            throw new BusinessException("当前岗位未绑定任何科室，无法查看员工数据（请在系统管理为岗位分配科室）");
        }
        String deptIds = allowed.stream().map(String::valueOf).collect(Collectors.joining(","));
        sql.append(" AND cs.dept_id IN (").append(deptIds).append(")");
        wrapper.exists(sql.toString());
    }

    @Override
    public EmployeeVO getInfo(Long id) {
        SysEmployee emp = sysEmployeeMapper.selectById(id);
        EmployeeVO vo = convertToVO(emp);
        // 详情回显才带签名笔迹（base64 大字段）；列表/下拉的 convertToVO 不填它
        if (vo != null) {
            vo.setSignImage(emp.getSignImage());
            // 病区 / 医疗组名称只在详情补：列表按人查名是 N+1，而列表本身不展示这两列
            if (emp.getWardId() != null) {
                SysWard ward = sysWardMapper.selectById(emp.getWardId());
                vo.setWardName(ward == null ? null : ward.getWardName());
            }
            if (emp.getGroupId() != null) {
                SysMedGroup group = sysMedGroupMapper.selectById(emp.getGroupId());
                vo.setGroupName(group == null ? null : group.getGroupName());
            }
        }
        return vo;
    }

    @Override
    public EmployeeVO currentInfo() {
        Long employeeId = UserUtils.getCurrentUser().getEmployeeId();
        if (employeeId == null) {
            return null;
        }
        return getInfo(employeeId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String upsert(EmployeeUpsertDTO upsertDTO) {
        SysEmployee emp = new SysEmployee();
        emp.setEmpName(upsertDTO.getEmpName());
        emp.setEmpType(upsertDTO.getEmpType());
        emp.setGender(upsertDTO.getGender());
        emp.setBirthDate(upsertDTO.getBirthDate());
        emp.setHireDate(upsertDTO.getHireDate());
        emp.setIdCard(upsertDTO.getIdCard() == null ? null : upsertDTO.getIdCard().trim());
        emp.setPhone(upsertDTO.getPhone());
        emp.setEmail(upsertDTO.getEmail());
        emp.setTitle(upsertDTO.getTitle());
        emp.setSpecialty(upsertDTO.getSpecialty());
        emp.setEducation(upsertDTO.getEducation());
        emp.setAvatar(upsertDTO.getAvatar());
        emp.setSignImage(upsertDTO.getSignImage());
        emp.setIsExpert(upsertDTO.getIsExpert());
        emp.setExpertPrice(upsertDTO.getExpertPrice());
        emp.setStatus(upsertDTO.getStatus());
        // 病区（护理用）/ 医疗组（医生用）：与科室是两个正交维度，护士挂病区、医生挂科室+医疗组
        emp.setWardId(upsertDTO.getWardId());
        emp.setGroupId(upsertDTO.getGroupId());
        // 主科室快照两个字段不从入参写：它们由 replacePosts 按主岗位回填。
        // MyBatis-Plus 的 updateById 跳过 null 字段，所以未提交岗位的部分更新（如名册切换启用状态）
        // 也不会把主科室洗掉。

        Long empId = upsertDTO.getId();
        boolean isNew = empId == null;
        assertIdCardPresent(isNew, upsertDTO.getIdCard());
        assertTitleMatchesEmpType(upsertDTO.getEmpType(), upsertDTO.getTitle());
        if (isNew) {
            emp.setEmpCode(redisSequenceService.generateEmployeeNo());
            sysEmployeeMapper.insert(emp);
            empId = emp.getId();
        } else {
            emp.setId(empId);
            sysEmployeeMapper.updateById(emp);
            // updateById 走 NOT_NULL 策略会跳过 null —— 护士调离病区后 ward_id 就清不掉。
            // 表单整单提交（posts != null）时显式补一次，允许置空；名册切启用状态那种
            // 部分更新（posts = null）不动这两个字段。
            if (upsertDTO.getPosts() != null) {
                sysEmployeeMapper.update(null, new LambdaUpdateWrapper<SysEmployee>()
                        .eq(SysEmployee::getId, empId)
                        .set(SysEmployee::getWardId, upsertDTO.getWardId())
                        .set(SysEmployee::getGroupId, upsertDTO.getGroupId()));
            }
        }

        // 岗位（角色 × 科室）整体替换：鉴权直接 join 岗位表，主科室由主岗位回填。
        // posts=null 表示本次不带岗位字段，原样保留。
        EmployeePostVO primaryPost = employeePostService.replacePosts(empId, upsertDTO.getPosts());

        // 员工资料（姓名/科室等）也在身份缓存里；posts=null 的部分更新（如名册切启用状态）
        // 不会走 replacePosts 的失效分支，这里无条件清一次，确保改完立即生效。
        userIdentityCache.invalidateByEmployeeId(empId);

        // 新建医生随建号自动生成签名密钥对（CA 线下签发第一步）：私钥本地加密托管不出 HIS，
        // 公钥随「CA 签发申请单」进签名验签页，操作员拿去 CA 平台提交申请，审核发证后回填。
        // 同事务内执行：造钥失败（如未配签名主口令）账号一并回滚，错误信息指明原因，不留"有账号无证书"的哑巴数据。
        if (isNew && Integer.valueOf(1).equals(upsertDTO.getEmpType())) {
            keygenForNewDoctor(emp, primaryPost);
        }

        return isNew ? "新增成功" : "修改成功";
    }

    /**
     * 身份证号必填（服务层口径：脚本、仿真系统、跨模块调用都绕不过去）。
     *
     * <p>新增：空即拒；修改：null = 本次不带该字段（名册只切启用状态这种部分更新），原值不动；
     * 空串 = 显式清空，同样拒。既有档案里的历史空值在补齐前仍可编辑其它字段。
     */
    private void assertIdCardPresent(boolean isNew, String idCard) {
        if (isNew) {
            if (idCard == null || idCard.isBlank()) {
                throw new BusinessException("身份证号必填");
            }
            return;
        }
        if (idCard != null && idCard.isBlank()) {
            throw new BusinessException("身份证号不能清空，请填写 18 位身份证号");
        }
    }

    /**
     * 职称系列必须与员工类型一致：医生挂不了护师/药师职称，护士挂不了医师/技师职称。
     *
     * <p>只约束医（1）/护（2）/药（4）三个专业类型——收费员、管理员、其他常由业务科室的人兼，
     * 保留原专业职称是正常人事事实（护理部主任的职称就是主任护师）。
     * 码值口径见 sys_dict_data 的 sys_hospital_title：1xx 医士/医师/药士/药师/护士/护师/技士/技师，
     * 2xx~4xx 每级 1 医 2 药 3 护 4 技，5xx 是行政/营养/专科护士序列（不参与收敛）。
     * 与前端 {@code src/lib/employeeDict.js} 的候选收敛同源，改一处必须同步另一处。
     */
    private void assertTitleMatchesEmpType(Integer empType, String title) {
        if (empType == null || title == null || title.isBlank()) {
            return;
        }
        String required = switch (empType) {
            case 1 -> "doctor";
            case 2 -> "nurse";
            case 4 -> "pharmacy";
            default -> null;
        };
        if (required == null) {
            return;
        }
        int code;
        try {
            code = Integer.parseInt(title.trim());
        } catch (NumberFormatException e) {
            return;  // 非数字码值由字典翻译阶段暴露，不在这里判字典合法性
        }
        String series = titleSeriesOf(code);
        if (series != null && !series.equals(required)) {
            throw new BusinessException("职称与员工类型不匹配，请选择同类专业的职称");
        }
    }

    /** 职称码值 → 专业系列；5xx 行政/营养/专科护士序列返回 null（不参与收敛） */
    private String titleSeriesOf(int code) {
        int level = code / 100;
        int branch = code % 100;
        if (level == 1) {
            return switch (branch) {
                case 1, 2 -> "doctor";
                case 3, 4 -> "pharmacy";
                case 5, 6 -> "nurse";
                case 7, 8 -> "tech";
                default -> null;
            };
        }
        if (level >= 2 && level <= 4) {
            return switch (branch) {
                case 1 -> "doctor";
                case 2 -> "pharmacy";
                case 3 -> "nurse";
                case 4 -> "tech";
                default -> null;
            };
        }
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String leave(EmployeeLeaveDTO leaveDTO) {
        SysEmployee emp = sysEmployeeMapper.selectById(leaveDTO.getId());
        if (emp == null) {
            throw new BusinessException("员工不存在");
        }
        EmploymentStatusEnum target = EmploymentStatusEnum.fromCode(leaveDTO.getEmploymentStatus());
        if (target == null || target == EmploymentStatusEnum.ON_JOB) {
            throw new BusinessException("离职类型只能是离职或退休");
        }
        if (emp.getEmploymentStatus() != null
                && !Objects.equals(EmploymentStatusEnum.ON_JOB.getCode(), emp.getEmploymentStatus())) {
            throw new BusinessException("该员工已办理过" + EmploymentStatusEnum.getLabel(emp.getEmploymentStatus()) + "，不能重复办理");
        }
        LocalDate leaveDate = leaveDTO.getLeaveDate() == null ? LocalDate.now() : leaveDTO.getLeaveDate();
        if (emp.getHireDate() != null && leaveDate.isBefore(emp.getHireDate())) {
            throw new BusinessException("离职日期不能早于入职日期（" + emp.getHireDate() + "）");
        }
        String reason = leaveDTO.getLeaveReason().trim();

        // 1. 终止任职关系并停用档案状态。账号状态与任职状态分开：单纯停用不走本方法，也不会动证书。
        sysEmployeeMapper.update(null, new LambdaUpdateWrapper<SysEmployee>()
                .eq(SysEmployee::getId, emp.getId())
                .set(SysEmployee::getEmploymentStatus, target.getCode())
                .set(SysEmployee::getLeaveDate, leaveDate)
                .set(SysEmployee::getLeaveReason, reason)
                .set(SysEmployee::getStatus, 0));

        // 2. 关联账号一并停用，否则 sys_user.status 仍为启用时还能登录（员工状态本身不参与登录校验）
        sysUserMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                .eq(SysUser::getEmpId, emp.getId())
                .set(SysUser::getStatus, 0));

        // 3. 有效签名证书直接吊销：离职是既定人事事实，不需要医务科再判断一次；
        //    但吊销要留痕、要推 CA，仍走签名证书服务，不能绕过它改状态。
        SignCertVO cert = signCertService.getActiveCertVO(emp.getId());
        if (cert != null) {
            SignCertRevokeDTO revokeDTO = new SignCertRevokeDTO();
            revokeDTO.setCertId(cert.getId());
            revokeDTO.setReason(target.getLabel() + "（" + leaveDate + "）：" + reason);
            CurrentUser operator = UserUtils.getCurrentUser();
            signCertService.revokeForLeave(revokeDTO,
                    operator == null ? null : operator.getEmployeeId(),
                    operator == null ? "unknown" : operator.getRealName());
        }

        // 账号/身份缓存必须立刻失效，否则已登录会话在 token 到期前还能继续用
        userIdentityCache.invalidateByEmployeeId(emp.getId());

        afterCommit(() -> notifyLeave(emp, target, leaveDate, reason, cert));
        return target.getLabel() + "办理成功" + (cert == null ? "（名下无有效签名证书）" : "，签名证书已吊销");
    }

    private void afterCommit(Runnable task) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }

    /**
     * 离职备案通知医务科（只备案，不再要求其审批；证书已吊销）。
     * 二级动作失败只记日志，不回滚离职事务。
     */
    private void notifyLeave(SysEmployee emp, EmploymentStatusEnum target, LocalDate leaveDate,
                             String reason, SignCertVO cert) {
        try {
            List<Long> empIds = sysUserMapper.selectEmployeeIdsByPermissionExcludingRole(
                    "sign:cert:revoke", SYSTEM_ADMIN_ROLE_CODE);
            if (empIds == null || empIds.isEmpty()) {
                log.warn("离职备案通知无接收人 permission=sign:cert:revoke empId={}", emp.getId());
                return;
            }
            String title = "员工" + target.getLabel() + "备案：" + emp.getEmpName();
            String content = cert == null
                    ? String.format("已办理 %s 的%s（%s，原因：%s），账号已停用；其名下无有效签名证书，无需吊销。",
                    emp.getEmpName(), target.getLabel(), leaveDate, reason)
                    : String.format("已办理 %s 的%s（%s，原因：%s），账号已停用，签名证书 %s 已吊销。请医务科备案。",
                    emp.getEmpName(), target.getLabel(), leaveDate, reason, cert.getCertNo());
            List<SysEmployee> receivers = sysEmployeeMapper.selectList(new LambdaQueryWrapper<SysEmployee>()
                    .in(SysEmployee::getId, empIds)
                    .eq(SysEmployee::getStatus, EnableStatusEnum.ENABLED.getCode()));
            for (SysEmployee receiver : receivers) {
                sysMessageService.sendSystemMessage(receiver.getId(), receiver.getEmpName(), title, content,
                        BizTypeEnum.SIGN_CERT.getType(), cert == null ? emp.getId() : cert.getId(), "warning", null, 0);
            }
        } catch (Exception e) {
            log.warn("离职备案通知发送失败 empId={}", emp.getId(), e);
        }
    }

    private void keygenForNewDoctor(SysEmployee emp, EmployeePostVO primaryPost) {
        SignCertKeygenDTO kdto = new SignCertKeygenDTO();
        kdto.setEmpId(emp.getId());
        kdto.setEmpName(emp.getEmpName());
        kdto.setDeptId(primaryPost != null ? primaryPost.getDeptId() : null);
        kdto.setDeptName(primaryPost != null ? primaryPost.getDeptName() : null);
        kdto.setPin(SignConst.INITIAL_SIGN_PIN);
        kdto.setRemark("建号自动生成，初始签名 PIN 由信息科线下告知本人，首次签名前必须改掉；CA 申请单见 组织与资源-签名证书");
        var current = UserUtils.getCurrentUser();
        signCertService.keygen(kdto, current != null ? current.getUserId() : null,
                current != null ? current.getUsername() : null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        sysEmployeeMapper.deleteById(id);
        // 岗位一并清掉（显式空集合 = 清空，见 replacePosts 的 null/空语义）
        employeePostService.replacePosts(id, List.of());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String savePosts(Long employeeId, List<EmployeePostDTO> posts) {
        SysEmployee emp = sysEmployeeMapper.selectById(employeeId);
        if (emp == null) {
            throw new BusinessException("员工不存在");
        }
        // 只整体替换岗位；档案上的病区/医疗组等字段不在本入口更新（独立弹框不带这些字段，
        // 走 employeeUpsert 的 posts != null 分支会把它们洗成空）
        EmployeePostVO primary = employeePostService.replacePosts(employeeId, posts);
        userIdentityCache.invalidateByEmployeeId(employeeId);
        return primary == null ? null : primary.getScheduleWarning();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveSignImage(Long employeeId, String signImage) {
        SysEmployee emp = sysEmployeeMapper.selectById(employeeId);
        if (emp == null) {
            throw new BusinessException("员工不存在");
        }
        sysEmployeeMapper.update(null, new LambdaUpdateWrapper<SysEmployee>()
                .eq(SysEmployee::getId, employeeId)
                .set(SysEmployee::getSignImage, signImage));
        userIdentityCache.invalidateByEmployeeId(employeeId);
    }

    /**
     * 员工数据权限收口（listPage / selectList 下拉共用）。
     *
     * <p>全院角色（data_scope=1）不收口；受限岗位：
     * <ul>
     *   <li>传了 deptId → 先过 {@link DeptScopeService#resolveDeptId}，越权科室直接报错
     *       （不静默改写），科室过滤本身仍由 {@link #applyStaffTypeFilter} 负责；</li>
     *   <li>没传 deptId → 收口到授权科室：员工主科室在授权集合内 <b>或</b> 任一岗位科室在
     *       授权集合内（OR 口径）——按岗位收是排班挑人的实际口径，主科室在 A、本科室兼职的
     *       人也要能被本科室的场次挑到，只按主科室过滤会把兼职人员漏掉。</li>
     * </ul>
     */
    private void applyDeptScope(LambdaQueryWrapper<SysEmployee> wrapper, EmployeeQueryDTO queryDTO) {
        Set<Long> allowed = deptScopeService.allowedDeptIds();
        if (allowed == null) {
            return;
        }
        if (allowed.isEmpty()) {
            throw new BusinessException("当前岗位未绑定任何科室，无法查看员工数据（请在系统管理为岗位分配科室）");
        }
        if (queryDTO.getDeptId() != null) {
            deptScopeService.resolveDeptId(queryDTO.getDeptId());
            return;
        }
        // exists 子查询里拼的是 Long 集合（无注入面），写法同 applyStaffTypeFilter 的岗位子查询
        String deptIds = allowed.stream().map(String::valueOf).collect(Collectors.joining(","));
        wrapper.and(w -> w.in(SysEmployee::getDeptId, allowed)
                .or().exists("SELECT 1 FROM sys_employee_post p WHERE p.employee_id = sys_employee.id "
                        + "AND p.dept_id IN (" + deptIds + ")"));
    }

    /**
     * 调配岗可见类别收口（仅名册分页）：护理部干事只见护理岗，医务调配员见医生/医技/药学。
     *
     * <p>口径与 {@link #applyStaffTypeFilter} 同一张岗位表、同一套岗位有效期；按当前生效角色判定，
     * 不是调配员角色不注入条件。角色自身 staff_type 是行政其他，不能反推主管类别，映射见
     * {@link EmployeeDispatchScope}。
     */
    private void applyDispatchScope(LambdaQueryWrapper<SysEmployee> wrapper) {
        var current = UserUtils.getCurrentUser();
        Set<Integer> staffTypes = EmployeeDispatchScope.managedStaffTypes(
                current == null ? null : current.getCurrentRole());
        if (staffTypes == null) {
            return;
        }
        String csv = staffTypes.stream().map(String::valueOf).collect(Collectors.joining(","));
        wrapper.exists("SELECT 1 FROM sys_employee_post p INNER JOIN sys_role r ON r.id = p.role_id "
                + "WHERE p.employee_id = sys_employee.id AND r.staff_type IN (" + csv + ")"
                + " AND (p.effective_date IS NULL OR p.effective_date <= CURDATE())"
                + " AND (p.expire_date IS NULL OR p.expire_date >= CURDATE())");
    }

    /**
     * 按「人事岗位类别」过滤：存在性子查询走人 × 科室 × 角色的岗位表联角色表上的岗位类别。
     *
     * <p>为什么不直接用档案上的员工类别：那是冗余分类，与岗位表不一致
     * （档案说他是护士、岗位表里他是收费员），排班挑人按岗位表为准——
     * 排错了班次比挑错人更难发现：名册里选得到，排上去才发现这个人根本不属于这个岗位。
     *
     * <p>传了 staffType 时，deptId 走<b>岗位所在科室</b>；没传时保持原行为（主科室快照），不动存量调用方。
     */
    private void applyStaffTypeFilter(LambdaQueryWrapper<SysEmployee> wrapper, EmployeeQueryDTO queryDTO) {
        if (queryDTO.getStaffType() == null) {
            wrapper.eq(queryDTO.getDeptId() != null, SysEmployee::getDeptId, queryDTO.getDeptId());
            return;
        }
        StringBuilder sb = new StringBuilder(256)
                .append("SELECT 1 FROM sys_employee_post p INNER JOIN sys_role r ON r.id = p.role_id ")
                .append("WHERE p.employee_id = sys_employee.id AND r.staff_type = ").append(queryDTO.getStaffType())
                // 岗位有效期：未到生效日的还没上岗，已过失效日的不能再排
                .append(" AND (p.effective_date IS NULL OR p.effective_date <= CURDATE())")
                .append(" AND (p.expire_date IS NULL OR p.expire_date >= CURDATE())");
        if (queryDTO.getDeptId() != null) {
            sb.append(" AND p.dept_id = ").append(queryDTO.getDeptId());
        }
        wrapper.exists(sb.toString());
    }

    /**
     * 按「具体岗位角色」过滤（{@code roleCode} 见 {@link EmployeeQueryDTO}）：
     * 与 {@link #applyStaffTypeFilter} 同一张岗位表、同一套岗位有效期口径，只是把粒度从
     * 「岗位类别」（医生/护理/医技…）收到单个角色（麻醉医师 / 手术室护士）。
     *
     * <p>典型用途：手术排台把麻醉医师、巡回/器械护士的候选从全院 535 人收到真实岗位上的人。
     * 只传 roleCode 不传 staffType 时，deptId 仍按主科室快照过滤（走 applyStaffTypeFilter 的 else 分支），
     * 两者互不干扰——roleCode 已经足够窄，不再叠岗位科室条件。
     *
     * <p>用 {@code apply(...{0}...)} 参数化，不把角色编码拼进 SQL 字符串。
     */
    private void applyRoleFilter(LambdaQueryWrapper<SysEmployee> wrapper, EmployeeQueryDTO queryDTO) {
        if (!TextUtil.hasText(queryDTO.getRoleCode())) {
            return;
        }
        wrapper.apply("EXISTS (SELECT 1 FROM sys_employee_post p INNER JOIN sys_role r ON r.id = p.role_id "
                        + "WHERE p.employee_id = sys_employee.id AND r.role_code = {0} AND r.del_flag = 0"
                        // 岗位有效期：未到生效日的还没上岗，已过失效日的不能再排
                        + " AND (p.effective_date IS NULL OR p.effective_date <= CURDATE())"
                        + " AND (p.expire_date IS NULL OR p.expire_date >= CURDATE()))",
                queryDTO.getRoleCode());
    }

    /**
     * 排班域候选过滤（{@code scheduleScope} 见 {@link EmployeeQueryDTO}）：
     * <ul>
     *   <li>1-岗位出勤：排除医生/护理/护工岗（那些域有专用排班页）与急诊科室员工
     *       （主科室或任一岗位科室命中即排除）；</li>
     *   <li>2-急诊值班：只出急诊<b>叶子</b>科室的医生（虚父级不当排班单元）；</li>
     *   <li>3-门诊出诊：排除护理/护工岗与急诊科室员工，医生放行（门诊排班页标休息用）。</li>
     * </ul>
     * 与保存侧 StaffScheduleServiceImpl.assertScope 同一份域口径 ——
     * 候选藏人 + 保存拦截双闸，直调绕得过前者绕不过后者。
     */
    private void applyScheduleScopeFilter(LambdaQueryWrapper<SysEmployee> wrapper, EmployeeQueryDTO queryDTO) {
        Integer scope = queryDTO.getScheduleScope();
        if (scope == null) {
            return;
        }
        if (Integer.valueOf(1).equals(scope) || Integer.valueOf(3).equals(scope)) {
            boolean opd = Integer.valueOf(3).equals(scope);
            if (!opd) {
                wrapper.notExists("SELECT 1 FROM sys_employee_post p INNER JOIN sys_role r ON r.id = p.role_id "
                        + "WHERE p.employee_id = sys_employee.id AND r.staff_type IN (1, 2, 7) "
                        + "AND (p.effective_date IS NULL OR p.effective_date <= CURDATE()) "
                        + "AND (p.expire_date IS NULL OR p.expire_date >= CURDATE())");
            } else {
                // 门诊出诊域只排除护理/护工岗，医生是主角（标休息/请假）
                wrapper.notExists("SELECT 1 FROM sys_employee_post p INNER JOIN sys_role r ON r.id = p.role_id "
                        + "WHERE p.employee_id = sys_employee.id AND r.staff_type IN (2, 7) "
                        + "AND (p.effective_date IS NULL OR p.effective_date <= CURDATE()) "
                        + "AND (p.expire_date IS NULL OR p.expire_date >= CURDATE())");
            }
            Set<Long> erIds = erTypeDeptIds();
            if (!erIds.isEmpty()) {
                String csv = erIds.stream().map(String::valueOf).collect(Collectors.joining(","));
                wrapper.and(w -> w.notIn(SysEmployee::getDeptId, erIds)
                        .and(w2 -> w2.notExists("SELECT 1 FROM sys_employee_post p "
                                + "WHERE p.employee_id = sys_employee.id AND p.dept_id IN (" + csv + ")")));
            }
            return;
        }
        if (Integer.valueOf(2).equals(scope)) {
            Set<Long> leafIds = erTypeDeptIds(true);
            if (leafIds.isEmpty()) {
                wrapper.apply("1 = 0");
                return;
            }
            String csv = leafIds.stream().map(String::valueOf).collect(Collectors.joining(","));
            wrapper.and(w -> w.in(SysEmployee::getDeptId, leafIds)
                    .or().exists("SELECT 1 FROM sys_employee_post p "
                            + "WHERE p.employee_id = sys_employee.id AND p.dept_id IN (" + csv + ")"));
            wrapper.exists("SELECT 1 FROM sys_employee_post p INNER JOIN sys_role r ON r.id = p.role_id "
                    + "WHERE p.employee_id = sys_employee.id AND r.staff_type = 1 "
                    + "AND (p.effective_date IS NULL OR p.effective_date <= CURDATE()) "
                    + "AND (p.expire_date IS NULL OR p.expire_date >= CURDATE())");
        }
    }

    /**
     * 急诊科室ID集合（dept_type 含 6，字典 his_dept_type，增量 SQL 295）。
     *
     * @param leafOnly true=只出叶子（排除被其他急诊科室指为父级的虚父级），与值班公开表同口径
     */
    private Set<Long> erTypeDeptIds(boolean leafOnly) {
        List<SysDepartment> rows = sysDepartmentMapper.selectList(new LambdaQueryWrapper<SysDepartment>()
                .select(SysDepartment::getId, SysDepartment::getParentId)
                .eq(SysDepartment::getDelFlag, 0)
                .apply("FIND_IN_SET('6', dept_type) > 0"));
        if (rows.isEmpty()) {
            return Collections.emptySet();
        }
        if (!leafOnly) {
            return rows.stream().map(SysDepartment::getId).collect(Collectors.toSet());
        }
        Set<Long> parentIds = rows.stream().map(SysDepartment::getParentId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        return rows.stream().map(SysDepartment::getId)
                .filter(id -> !parentIds.contains(id))
                .collect(Collectors.toSet());
    }

    private Set<Long> erTypeDeptIds() {
        return erTypeDeptIds(false);
    }

    /**
     * 列表/下拉口径的敏感字段脱敏。
     * ⚠ {@link #getInfo(Long)} **不脱敏**：员工编辑表单用详情回显后再整对象写回，
     * 脱敏值 {@code 188****5678} 会被当成真实号码存库。
     */
    private void maskSensitive(EmployeeVO vo) {
        if (vo == null) {
            return;
        }
        vo.setPhone(SensitiveMaskUtil.maskPhone(vo.getPhone()));
        vo.setIdCard(SensitiveMaskUtil.maskIdCard(vo.getIdCard()));
        vo.setEmail(SensitiveMaskUtil.maskEmail(vo.getEmail()));
    }

    private EmployeeVO convertToVO(SysEmployee emp) {
        if (emp == null) {
            return null;
        }
        EmployeeVO vo = new EmployeeVO();
        vo.setId(emp.getId());
        vo.setEmpCode(emp.getEmpCode());
        vo.setEmpName(emp.getEmpName());
        vo.setEmpType(emp.getEmpType());
        vo.setGender(emp.getGender());
        vo.setBirthDate(emp.getBirthDate());
        vo.setHireDate(emp.getHireDate());
        vo.setIdCard(emp.getIdCard());
        vo.setPhone(emp.getPhone());
        vo.setEmail(emp.getEmail());
        vo.setTitle(emp.getTitle());
        vo.setSpecialty(emp.getSpecialty());
        vo.setEducation(emp.getEducation());
        vo.setAvatar(emp.getAvatar());
        vo.setIsExpert(emp.getIsExpert());
        vo.setExpertPrice(emp.getExpertPrice());
        vo.setStatus(emp.getStatus());
        vo.setEmploymentStatus(emp.getEmploymentStatus());
        vo.setEmploymentStatusText(EmploymentStatusEnum.getLabel(emp.getEmploymentStatus()));
        vo.setLeaveDate(emp.getLeaveDate());
        vo.setLeaveReason(emp.getLeaveReason());
        vo.setDeptId(emp.getDeptId());
        vo.setDeptName(emp.getDeptName());
        // 病区与医疗组只填 ID：列表页按人查名会变成 N+1，名称在 getInfo 里补
        vo.setWardId(emp.getWardId());
        vo.setGroupId(emp.getGroupId());

        // 岗位（角色 × 科室）是唯一的授权口径：科室清单与角色编码都从它派生，
        // 免得「档案里 4 个科室、3 个角色，但组合出来的岗位只有 2 个」两处数据各说各话。
        List<EmployeePostVO> posts = employeePostService.listPosts(emp.getId());
        vo.setPosts(posts);
        vo.setDeptIds(posts.stream().map(item -> {
            if (item.getDeptId() != null) {
                return item.getDeptId().toString();
            }
            return null;
        }).filter(Objects::nonNull).distinct().toList());
        vo.setDeptNames(posts.stream().map(EmployeePostVO::getDeptName)
                .filter(TextUtil::hasText).distinct().toList());
        vo.setRoleCodes(posts.stream().map(EmployeePostVO::getRoleCode)
                .filter(TextUtil::hasText).distinct().toList());
        return vo;
    }
}
