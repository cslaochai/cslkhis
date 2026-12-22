package com.his.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.BizTypeEnum;
import com.his.common.enums.PermApplyStatusEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.platform.dto.PermApplyApproveDTO;
import com.his.platform.dto.PermApplyPageQueryDTO;
import com.his.platform.dto.PermApplyUpsertDTO;
import com.his.platform.entity.SysDepartment;
import com.his.platform.entity.SysEmployee;
import com.his.platform.entity.SysEmployeePost;
import com.his.platform.entity.SysPermApply;
import com.his.platform.entity.SysRole;
import com.his.platform.mapper.SysDepartmentMapper;
import com.his.platform.mapper.SysEmployeeMapper;
import com.his.platform.mapper.SysEmployeePostMapper;
import com.his.platform.mapper.SysPermApplyMapper;
import com.his.platform.mapper.SysRoleMapper;
import com.his.platform.mapper.SysUserMapper;
import com.his.platform.service.SysMessageService;
import com.his.platform.service.SysPermApplyService;
import com.his.platform.service.UserIdentityCache;
import com.his.platform.vo.PermApplyDetailVO;
import com.his.platform.vo.PermApplyEmployeeVO;
import com.his.platform.vo.PermApplyListVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 权限申请（临时授权）实现。
 *
 * <p>设计口径：
 * ① 授权 = 落一条 sys_employee_post（grant_source=2），鉴权链路不用改一行代码；
 * ② 回收只删本单落地的那条岗位（post_id），人工配置的岗位不动；
 * ③ 状态机只走 1→2/3/4、2→5/6，任何一步都写申请单，删除一律不做。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysPermApplyServiceImpl extends ServiceImpl<SysPermApplyMapper, SysPermApply> implements SysPermApplyService {

    /**
     * 岗位来源：2-权限申请临时授权（与 EmployeePostServiceImpl 同一口径）
     */
    private static final int PERM_GRANT_SOURCE = 2;

    /**
     * 单次临时授权的时长上限（天）：超出就不是「应急顶班」，应走正式岗位调整
     */
    private static final int MAX_VALID_DAYS = 180;

    /**
     * 到期提醒提前量（天）
     */
    private static final int REMIND_AHEAD_DAYS = 3;

    /**
     * 审批权权限码：也用于圈定「待我审批」与审批人候选
     */
    private static final String PERM_APPROVE = "system:permApply:approve";

    /**
     * 系统管理员角色编码（sys_role.role_code）。超管为应急处置持有业务权限码（sql/412），
     * 按权限码圈审批待办时按角色排除，否则每条权限申请都会在信息科管理员收件箱里多一条。
     */
    private static final String SYSTEM_ADMIN_ROLE_CODE = "10012";

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final SysPermApplyMapper permApplyMapper;
    private final SysEmployeePostMapper employeePostMapper;
    private final SysEmployeeMapper employeeMapper;
    private final SysRoleMapper roleMapper;
    private final SysDepartmentMapper departmentMapper;
    private final SysUserMapper sysUserMapper;
    private final SysMessageService sysMessageService;
    private final UserIdentityCache userIdentityCache;

    @Override
    public PageResult<PermApplyListVO> listPage(PermApplyPageQueryDTO queryDTO) {
        CurrentUser user = requireLogin();
        LocalDate today = LocalDate.now();
        String scope = TextUtil.hasText(queryDTO.getScope()) ? queryDTO.getScope() : "ALL";

        LambdaQueryWrapper<SysPermApply> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(TextUtil.hasText(queryDTO.getEmployeeName()), SysPermApply::getEmployeeName, queryDTO.getEmployeeName())
                .like(TextUtil.hasText(queryDTO.getRoleName()), SysPermApply::getRoleName, queryDTO.getRoleName())
                .eq(queryDTO.getStatus() != null, SysPermApply::getStatus, queryDTO.getStatus())
                .ge(queryDTO.getValidFromStart() != null, SysPermApply::getValidFrom, queryDTO.getValidFromStart())
                .le(queryDTO.getValidFromEnd() != null, SysPermApply::getValidFrom, queryDTO.getValidFromEnd());

        if ("PENDING".equals(scope)) {
            wrapper.eq(SysPermApply::getStatus, PermApplyStatusEnum.PENDING.getCode());
        } else if ("MINE".equals(scope)) {
            wrapper.eq(SysPermApply::getCreateById, user.getEmployeeId());
        } else if ("EXPIRING".equals(scope)) {
            wrapper.eq(SysPermApply::getStatus, PermApplyStatusEnum.EFFECTIVE.getCode())
                    .le(SysPermApply::getValidUntil, today.plusDays(30));
        }
        wrapper.orderByAsc(SysPermApply::getStatus).orderByDesc(SysPermApply::getCreateTime);

        Page<SysPermApply> page = permApplyMapper.selectPage(
                new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize()), wrapper);
        List<PermApplyListVO> rows = page.getRecords().stream().map(item -> {
            PermApplyListVO vo = new PermApplyListVO();
            BeanUtils.copyProperties(item, vo);
            vo.setStatusLabel(PermApplyStatusEnum.getLabel(item.getStatus()));
            if (item.getValidUntil() != null) {
                vo.setDaysLeft(ChronoUnit.DAYS.between(today, item.getValidUntil()));
            }
            return vo;
        }).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), rows);
    }

    @Override
    public PermApplyDetailVO getDetailById(Long id) {
        SysPermApply apply = requireApply(id);
        PermApplyDetailVO vo = new PermApplyDetailVO();
        BeanUtils.copyProperties(apply, vo);
        vo.setStatusLabel(PermApplyStatusEnum.getLabel(apply.getStatus()));
        if (apply.getValidUntil() != null) {
            vo.setDaysLeft(ChronoUnit.DAYS.between(LocalDate.now(), apply.getValidUntil()));
        }
        return vo;
    }

    @Override
    public List<PermApplyEmployeeVO> selectEmployeeCandidates(String keyword) {
        CurrentUser user = requireLogin();
        Long deptId = hasApprovePermission(user) ? null : user.getDeptId();
        return permApplyMapper.selectEmployeeCandidates(deptId, keyword);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long submit(PermApplyUpsertDTO dto) {
        CurrentUser user = requireLogin();
        LocalDate today = LocalDate.now();

        if (dto.getValidUntil().isBefore(dto.getValidFrom())) {
            throw new BusinessException(400, "失效日期不能早于生效日期");
        }
        if (dto.getValidFrom().isBefore(today)) {
            throw new BusinessException(400, "生效日期不能早于今天");
        }
        if (ChronoUnit.DAYS.between(dto.getValidFrom(), dto.getValidUntil()) > MAX_VALID_DAYS) {
            throw new BusinessException(400, "临时授权最长 " + MAX_VALID_DAYS + " 天，超出请走正式岗位调整");
        }
        if (Objects.equals(dto.getEmployeeId(), user.getEmployeeId())) {
            throw new BusinessException(400, "不能给自己发起临时授权，请由本科室负责人提交");
        }

        SysEmployee employee = employeeMapper.selectById(dto.getEmployeeId());
        if (employee == null) {
            throw new BusinessException(400, "被授权员工不存在");
        }
        SysRole role = roleMapper.selectById(dto.getRoleId());
        if (role == null) {
            throw new BusinessException(400, "授权角色不存在");
        }
        SysDepartment dept = departmentMapper.selectById(dto.getDeptId());
        if (dept == null) {
            throw new BusinessException(400, "授权科室不存在");
        }
        if (permApplyMapper.countActivePostOfRole(dto.getEmployeeId(), dto.getRoleId(), today) > 0) {
            throw new BusinessException(400, "该员工已持有「" + role.getRoleName() + "」岗位且在生效期内，无需临时授权");
        }

        SysPermApply apply = new SysPermApply();
        apply.setApplyNo(nextApplyNo());
        apply.setApplyType(1);
        apply.setEmployeeId(employee.getId());
        apply.setEmployeeName(employee.getEmpName());
        apply.setDeptId(dept.getId());
        apply.setDeptName(dept.getDeptName());
        apply.setRoleId(role.getId());
        apply.setRoleName(role.getRoleName());
        apply.setValidFrom(dto.getValidFrom());
        apply.setValidUntil(dto.getValidUntil());
        apply.setReason(dto.getReason());
        apply.setStatus(PermApplyStatusEnum.PENDING.getCode());
        permApplyMapper.insert(apply);

        String payload = "{\"employeeName\":\"" + employee.getEmpName() + "\",\"roleName\":\""
                + role.getRoleName() + "\",\"validUntil\":\"" + dto.getValidUntil() + "\"}";
        List<Long> approvers = sysUserMapper.selectEmployeeIdsByPermissionExcludingRole(
                PERM_APPROVE, SYSTEM_ADMIN_ROLE_CODE);
        for (Long approverId : approvers) {
            if (Objects.equals(approverId, user.getEmployeeId())) {
                continue;
            }
            sysMessageService.sendSystemMessage(approverId, employeeNameOf(approverId),
                    "权限申请待审批：" + employee.getEmpName() + " · " + role.getRoleName(),
                    "申请单 " + apply.getApplyNo() + "，科室 " + dept.getDeptName()
                            + "，有效期 " + dto.getValidFrom() + " 至 " + dto.getValidUntil()
                            + "，理由：" + dto.getReason(),
                    BizTypeEnum.PERM_APPLY.getType(), apply.getId(), "warning", payload, 0);
        }
        return apply.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(PermApplyApproveDTO dto) {
        CurrentUser user = requireLogin();
        SysPermApply apply = requireApply(dto.getId());
        if (!Objects.equals(apply.getStatus(), PermApplyStatusEnum.PENDING.getCode())) {
            throw new BusinessException(400, "该申请单当前状态为「"
                    + PermApplyStatusEnum.getLabel(apply.getStatus()) + "」，不能重复审批");
        }
        if (Objects.equals(apply.getCreateById(), user.getEmployeeId())) {
            throw new BusinessException(400, "不能审批自己提交的申请单");
        }

        LocalDate today = LocalDate.now();
        boolean pass = Boolean.TRUE.equals(dto.getPass());
        if (!pass && !TextUtil.hasText(dto.getRemark())) {
            throw new BusinessException(400, "驳回必须填写意见");
        }

        apply.setApproverId(user.getEmployeeId());
        apply.setApproverName(user.getRealName());
        apply.setApproveTime(LocalDateTime.now());
        apply.setApproveRemark(dto.getRemark());

        if (!pass) {
            apply.setStatus(PermApplyStatusEnum.REJECTED.getCode());
            permApplyMapper.updateById(apply);
            notifyApplicant(apply, "权限申请已驳回", "驳回原因：" + dto.getRemark());
            return;
        }

        if (permApplyMapper.countActivePostOfRole(apply.getEmployeeId(), apply.getRoleId(), today) > 0) {
            throw new BusinessException(400, "该员工已持有该角色岗位且在生效期内，无需重复授权");
        }
        if (permApplyMapper.countSamePost(apply.getEmployeeId(), apply.getRoleId(),
                apply.getDeptId(), apply.getValidFrom()) > 0) {
            throw new BusinessException(400, "该员工在此科室、此生效日已有同角色岗位记录，请调整生效日期");
        }

        SysEmployeePost post = new SysEmployeePost();
        post.setEmployeeId(apply.getEmployeeId());
        post.setRoleId(apply.getRoleId());
        post.setDeptId(apply.getDeptId());
        post.setIsPrimary(0);
        post.setEffectiveDate(apply.getValidFrom());
        post.setExpireDate(apply.getValidUntil());
        post.setGrantSource(PERM_GRANT_SOURCE);
        post.setApplyId(apply.getId());
        employeePostMapper.insert(post);

        apply.setPostId(post.getId());
        apply.setStatus(PermApplyStatusEnum.EFFECTIVE.getCode());
        permApplyMapper.updateById(apply);
        // 岗位变了，名下账号的身份缓存必须清：否则最长 10 分钟内新权限不生效
        userIdentityCache.invalidateByEmployeeId(apply.getEmployeeId());
        notifyApplicant(apply, "权限申请已通过",
                "「" + apply.getRoleName() + "」岗位已生效，有效期至 " + apply.getValidUntil() + "，到期自动回收");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revoke(Long id) {
        CurrentUser user = requireLogin();
        SysPermApply apply = requireApply(id);
        boolean pending = Objects.equals(apply.getStatus(), PermApplyStatusEnum.PENDING.getCode());
        boolean effective = Objects.equals(apply.getStatus(), PermApplyStatusEnum.EFFECTIVE.getCode());

        if (pending) {
            // 待审批：只有申请人本人能撤回
            if (!Objects.equals(apply.getCreateById(), user.getEmployeeId()) && !hasApprovePermission(user)) {
                throw new BusinessException(403, "只有申请人本人可以撤回该申请");
            }
            apply.setStatus(PermApplyStatusEnum.CANCELLED.getCode());
            apply.setApproveRemark("申请人撤回");
            apply.setApproveTime(LocalDateTime.now());
            apply.setApproverId(user.getEmployeeId());
            apply.setApproverName(user.getRealName());
            permApplyMapper.updateById(apply);
            sysMessageService.closeTodoByBiz(BizTypeEnum.PERM_APPLY.getType(), apply.getId(), 2);
            return;
        }
        if (!effective) {
            throw new BusinessException(400, "该申请单当前状态为「"
                    + PermApplyStatusEnum.getLabel(apply.getStatus()) + "」，无需回收");
        }
        if (!hasApprovePermission(user)) {
            throw new BusinessException(403, "只有审批岗可以提前回收临时授权");
        }
        offlinePost(apply);
        apply.setStatus(PermApplyStatusEnum.REVOKED.getCode());
        apply.setRecycleTime(LocalDateTime.now());
        apply.setApproveRemark(TextUtil.hasText(apply.getApproveRemark())
                ? apply.getApproveRemark() : "提前回收：" + user.getRealName());
        permApplyMapper.updateById(apply);
        userIdentityCache.invalidateByEmployeeId(apply.getEmployeeId());
        notifyApplicant(apply, "临时授权已被提前回收",
                "「" + apply.getRoleName() + "」岗位已下线，回收人：" + user.getRealName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int expireAndRecycle() {
        LocalDate today = LocalDate.now();
        List<SysPermApply> due = permApplyMapper.selectList(new LambdaQueryWrapper<SysPermApply>()
                .eq(SysPermApply::getStatus, PermApplyStatusEnum.EFFECTIVE.getCode())
                .lt(SysPermApply::getValidUntil, today));
        int count = 0;
        for (SysPermApply apply : due) {
            try {
                offlinePost(apply);
                apply.setStatus(PermApplyStatusEnum.EXPIRED.getCode());
                apply.setRecycleTime(LocalDateTime.now());
                permApplyMapper.updateById(apply);
                userIdentityCache.invalidateByEmployeeId(apply.getEmployeeId());
                notifyApplicant(apply, "临时授权已到期回收",
                        "「" + apply.getRoleName() + "」岗位已于 " + apply.getValidUntil() + " 到期，系统已自动下线");
                count++;
            } catch (Exception e) {
                log.error("[权限回收] 申请单 {} 回收失败：{}", apply.getApplyNo(), e.getMessage(), e);
            }
        }
        return count;
    }

    @Override
    public int remindExpiring() {
        LocalDate today = LocalDate.now();
        List<SysPermApply> expiring = permApplyMapper.selectList(new LambdaQueryWrapper<SysPermApply>()
                .eq(SysPermApply::getStatus, PermApplyStatusEnum.EFFECTIVE.getCode())
                .isNull(SysPermApply::getRemindTime)
                .ge(SysPermApply::getValidUntil, today)
                .le(SysPermApply::getValidUntil, today.plusDays(REMIND_AHEAD_DAYS)));
        int count = 0;
        for (SysPermApply apply : expiring) {
            try {
                String content = "「" + apply.getRoleName() + "」岗位将于 " + apply.getValidUntil()
                        + " 到期，到期后系统自动回收；确需延长请重新提交申请。";
                notifyApplicant(apply, "临时授权即将到期", content);
                if (apply.getEmployeeId() != null) {
                    sysMessageService.sendSystemMessage(apply.getEmployeeId(), apply.getEmployeeName(),
                            "您的临时权限即将到期：" + apply.getRoleName(), content,
                            BizTypeEnum.PERM_APPLY.getType(), apply.getId(), "warning", null, null);
                }
                apply.setRemindTime(LocalDateTime.now());
                permApplyMapper.updateById(apply);
                count++;
            } catch (Exception e) {
                log.error("[权限提醒] 申请单 {} 提醒失败：{}", apply.getApplyNo(), e.getMessage(), e);
            }
        }
        return count;
    }

    /**
     * 下线本单落地的临时岗位：只按 post_id 删，且必须仍是 grant_source=2。
     */
    private void offlinePost(SysPermApply apply) {
        if (apply.getPostId() == null) {
            return;
        }
        SysEmployeePost post = employeePostMapper.selectById(apply.getPostId());
        if (post == null) {
            return;
        }
        if (!Objects.equals(post.getGrantSource(), PERM_GRANT_SOURCE)) {
            log.warn("[权限回收] 申请单 {} 指向的岗位 {} 已不是临时授权，跳过删除", apply.getApplyNo(), post.getId());
            return;
        }
        employeePostMapper.deleteById(post.getId());
    }

    private void notifyApplicant(SysPermApply apply, String title, String content) {
        if (apply.getCreateById() == null) {
            return;
        }
        sysMessageService.sendSystemMessage(apply.getCreateById(), apply.getCreateBy(),
                title, "申请单 " + apply.getApplyNo() + "（" + apply.getEmployeeName() + " · "
                        + apply.getRoleName() + "）：" + content,
                BizTypeEnum.PERM_APPLY.getType(), apply.getId(), null, null, null);
    }

    private String employeeNameOf(Long employeeId) {
        SysEmployee employee = employeeMapper.selectById(employeeId);
        return employee == null ? null : employee.getEmpName();
    }

    /**
     * 单号：PA + yyyyMMdd + 4 位当日序号。并发撞号时顺延重试（唯一索引兜底）。
     */
    private String nextApplyNo() {
        String prefix = "PA" + LocalDate.now().format(DAY);
        int seq = permApplyMapper.countByApplyNoPrefix(prefix) + 1;
        String candidate = prefix + String.format("%04d", seq);
        int guard = 0;
        while (guard++ < 20) {
            Long exists = permApplyMapper.selectCount(new LambdaQueryWrapper<SysPermApply>()
                    .eq(SysPermApply::getApplyNo, candidate));
            if (exists == null || exists == 0) {
                return candidate;
            }
            candidate = prefix + String.format("%04d", ++seq);
        }
        throw new BusinessException(500, "申请单号生成失败，请稍后重试");
    }

    private SysPermApply requireApply(Long id) {
        SysPermApply apply = permApplyMapper.selectById(id);
        if (apply == null) {
            throw new BusinessException(400, "申请单不存在");
        }
        return apply;
    }

    private CurrentUser requireLogin() {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null) {
            throw new BusinessException(401, "未登录");
        }
        return user;
    }

    private boolean hasApprovePermission(CurrentUser user) {
        List<String> permissions = user.getPermissions() == null ? Collections.emptyList() : user.getPermissions();
        return permissions.contains(PERM_APPROVE);
    }
}