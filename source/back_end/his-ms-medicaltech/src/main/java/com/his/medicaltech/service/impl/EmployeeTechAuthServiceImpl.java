package com.his.medicaltech.service.impl;

import com.his.spi.dto.TechAuthGateDTO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.constant.DictTypeConst;
import com.his.common.enums.TechAuthCategoryEnum;
import com.his.common.enums.TechAuthStatusEnum;
import com.his.common.enums.TechLevelEnum;
import com.his.common.enums.TechOverrideConfirmEnum;
import com.his.common.enums.TechOverrideSourceEnum;
import com.his.common.enums.YesOrNoEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.medicaltech.dto.*;
import com.his.medicaltech.entity.BizTechAuthOverride;
import com.his.medicaltech.mapper.BizTechAuthOverrideMapper;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.EmployeeBriefVO;
import com.his.medicaltech.entity.SysEmployeeTechAuth;
import com.his.medicaltech.mapper.SysEmployeeTechAuthMapper;
import com.his.spi.service.DictCacheService;
import com.his.medicaltech.service.EmployeeTechAuthService;
import com.his.medicaltech.service.OperationCatalogService;
import com.his.common.utils.UserUtils;
import com.his.medicaltech.vo.EmployeeTechAuthVO;
import com.his.medicaltech.vo.TechAuthBackfillVO;
import com.his.medicaltech.vo.TechAuthCheckVO;
import com.his.medicaltech.vo.TechAuthOverrideVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 技术授权台账与准入闸实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmployeeTechAuthServiceImpl extends ServiceImpl<SysEmployeeTechAuthMapper, SysEmployeeTechAuth> implements EmployeeTechAuthService {

    private static final int REASON_MAX = 500;
    private static final int BASIS_MAX = 200;
    /**
     * 三、四级手术逐项授权的分界线。
     * <p>《医疗机构手术分级管理办法》（国卫医政发〔2022〕18 号）第十三条：三、四级手术应当
     * 逐项授予术者手术权限；一、二级可以按级别授予。低于这条线仍按级别上限判定。
     */
    private static final int ITEM_AUTH_FROM_LEVEL = 3;

    private final DictCacheService dictCacheService;
    private final SysEmployeeTechAuthMapper sysEmployeeTechAuthMapper;
    private final BizTechAuthOverrideMapper bizTechAuthOverrideMapper;
    private final SystemFacadeService systemFacadeService;
    private final OperationCatalogService operationCatalogService;

    // 一、台账查询

    @Override
    public PageResult<EmployeeTechAuthVO> listPage(TechAuthPageQueryDTO query) {
        LambdaQueryWrapper<SysEmployeeTechAuth> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(TextUtil.hasText(query.getEmployeeName()), SysEmployeeTechAuth::getEmployeeName, TextUtil.trimToNull(query.getEmployeeName()))
                .eq(query.getEmployeeId() != null, SysEmployeeTechAuth::getEmployeeId, query.getEmployeeId())
                .eq(query.getAuthCategory() != null, SysEmployeeTechAuth::getAuthCategory, query.getAuthCategory())
                .eq(query.getTechLevel() != null, SysEmployeeTechAuth::getTechLevel, query.getTechLevel())
                .eq(query.getAuthStatus() != null, SysEmployeeTechAuth::getAuthStatus, query.getAuthStatus())
                .eq(query.getAuthType() != null, SysEmployeeTechAuth::getAuthType, query.getAuthType());
        if (Objects.equals(YesOrNoEnum.YES.getCode(), query.getOnlyEffective())) {
            applyEffective(wrapper, LocalDate.now());
        }
        wrapper.orderByDesc(SysEmployeeTechAuth::getEmployeeId)
                .orderByAsc(SysEmployeeTechAuth::getAuthCategory)
                .orderByDesc(SysEmployeeTechAuth::getId);

        Page<SysEmployeeTechAuth> page = sysEmployeeTechAuthMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        List<EmployeeTechAuthVO> records = page.getRecords().stream().map(this::toVO).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public EmployeeTechAuthVO getById(Long id) {
        return toVO(mustGet(id));
    }

    // 二、登记 / 审批 / 收回 / 删除

    @Override
    public List<EmployeeTechAuthVO> listByEmployee(Long employeeId) {
        if (employeeId == null) {
            return List.of();
        }
        LambdaQueryWrapper<SysEmployeeTechAuth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysEmployeeTechAuth::getEmployeeId, employeeId)
                .orderByAsc(SysEmployeeTechAuth::getAuthCategory);
        return sysEmployeeTechAuthMapper.selectList(wrapper).stream().map(this::toVO).toList();
    }

    @Override
    public List<EmployeeTechAuthVO> mine() {
        Long empId = UserUtils.getCurrentUser().getEmployeeId();
        return listByEmployee(empId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void upsert(TechAuthUpsertDTO dto) {
        // 授权类别/授权级别码值白名单已由 DTO @AllowedValues 收口（web 入口 400；非空由 @NotNull 收口）
        if (dto.getValidUntil() != null && dto.getValidUntil().isBefore(dto.getValidFrom())) {
            throw new BusinessException("有效期至不能早于生效日期");
        }

        EmployeeBriefVO emp = systemFacadeService.findEmployee(dto.getEmployeeId());
        if (emp == null) {
            throw new BusinessException("员工不存在");
        }

        boolean create = dto.getId() == null;
        SysEmployeeTechAuth entity = create ? new SysEmployeeTechAuth() : mustGet(dto.getId());
        if (!create) {
            if (!Objects.equals(TechAuthStatusEnum.PENDING.getCode(), entity.getAuthStatus()) && !Objects.equals(TechAuthStatusEnum.REJECTED.getCode(), entity.getAuthStatus())) {
                throw new BusinessException(emp.getEmpName() + " 的「"
                        + TechAuthCategoryEnum.getLabel(entity.getAuthCategory()) + "」授权当前为「"
                        + TechAuthStatusEnum.getLabel(entity.getAuthStatus())
                        + "」，已生效的授权不允许改字段（需要变级别或换有效期请先收回，再重新授权一条 —— 台账必须保留当时授到几级）");
            }
            // 授权不允许改挂到另一个人名下：id 来自前端，归属只认库里原值
            if (!Objects.equals(entity.getEmployeeId(), dto.getEmployeeId())) {
                throw new BusinessException("不允许把授权记录改挂到另一个员工名下");
            }
        }

        // 同一人同类别同期只能有一条：两条「已授权」并存时闸门取哪条不确定
        if (hasSamePeriod(dto.getEmployeeId(), dto.getAuthCategory(), dto.getValidFrom(), dto.getId())) {
            throw new BusinessException(emp.getEmpName() + " 在 " + dto.getValidFrom() + " 已有一条「"
                    + TechAuthCategoryEnum.getLabel(dto.getAuthCategory()) + "」授权记录，同一天同类别只能授一条"
                    + "（要调整请先收回原记录）");
        }
        SysEmployeeTechAuth granted = findEffective(dto.getEmployeeId(), dto.getAuthCategory(), dto.getValidFrom());
        if (granted != null && (create || !Objects.equals(granted.getId(), dto.getId()))) {
            throw new BusinessException(emp.getEmpName() + " 的「"
                    + TechAuthCategoryEnum.getLabel(dto.getAuthCategory()) + "」已有一条生效中的授权（上限"
                    + TechLevelEnum.getLabel(granted.getTechLevel()) + "，有效期至 "
                    + (granted.getValidUntil() == null ? "长期" : granted.getValidUntil())
                    + "），不能并存第二条；如需变更级别请先收回");
        }

        entity.setEmployeeId(dto.getEmployeeId());
        entity.setEmployeeName(emp.getEmpName());
        entity.setDeptId(emp.getDeptId());
        entity.setDeptName(emp.getDeptName());
        entity.setTitle(emp.getTitle());
        entity.setAuthCategory(dto.getAuthCategory());
        entity.setTechLevel(dto.getTechLevel());
        entity.setItemScope(normalizeItemScope(dto, emp.getEmpName()));
        entity.setAuthType(dto.getAuthType() == null ? 1 : dto.getAuthType());
        entity.setAuthBasis(TextUtil.cutToNull(dto.getAuthBasis(), BASIS_MAX));
        entity.setValidFrom(dto.getValidFrom());
        entity.setValidUntil(dto.getValidUntil());
        entity.setRemark(TextUtil.cutToNull(dto.getRemark(), REASON_MAX));
        if (create) {
            entity.setAuthStatus(TechAuthStatusEnum.PENDING.getCode());
            entity.setApplyBy(UserUtils.getCurrentUser().getRealName());
            entity.setApplyTime(LocalDateTime.now());
            sysEmployeeTechAuthMapper.insert(entity);
        } else {
            sysEmployeeTechAuthMapper.updateById(entity);
        }
        log.info("{}技术授权 emp={} {} 上限={} {}~{}",
                create ? "登记" : "修改", emp.getEmpName(),
                TechAuthCategoryEnum.getLabel(dto.getAuthCategory()),
                TechLevelEnum.getLabel(dto.getTechLevel()), dto.getValidFrom(), dto.getValidUntil());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(TechAuthApproveDTO dto) {
        SysEmployeeTechAuth entity = mustGet(dto.getId());
        if (!Objects.equals(TechAuthStatusEnum.PENDING.getCode(), entity.getAuthStatus())) {
            throw new BusinessException("该授权记录当前为「" + TechAuthStatusEnum.getLabel(entity.getAuthStatus())
                    + "」，只有「待审批」可以审批");
        }
        entity.setAuthStatus(Boolean.TRUE.equals(dto.getApproved()) ? TechAuthStatusEnum.GRANTED.getCode() : TechAuthStatusEnum.REJECTED.getCode());
        entity.setApproverId(UserUtils.getCurrentUser().getEmployeeId());
        entity.setApproverName(UserUtils.getCurrentUser().getRealName());
        entity.setApproveTime(LocalDateTime.now());
        entity.setApproveOpinion(TextUtil.cutToNull(dto.getApproveOpinion(), REASON_MAX));
        // 审批即生效：原记录若授到更晚日期，收回旧的一律由人工做，这里不自动覆盖
        sysEmployeeTechAuthMapper.updateById(entity);
        log.info("技术授权审批 id={} 结论={} 审批人={}", entity.getId(),
                TechAuthStatusEnum.getLabel(entity.getAuthStatus()), entity.getApproverName());
    }

    // 三、准入闸

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revoke(TechAuthRevokeDTO dto) {
        SysEmployeeTechAuth entity = mustGet(dto.getId());
        if (!Objects.equals(TechAuthStatusEnum.GRANTED.getCode(), entity.getAuthStatus())) {
            throw new BusinessException("只有「已授权」的记录可以收回，当前为「"
                    + TechAuthStatusEnum.getLabel(entity.getAuthStatus()) + "」");
        }
        entity.setAuthStatus(TechAuthStatusEnum.REVOKED.getCode());
        entity.setRevokeBy(UserUtils.getCurrentUser().getRealName());
        entity.setRevokeTime(LocalDateTime.now());
        entity.setRevokeReason(TextUtil.cutToNull(dto.getRevokeReason(), REASON_MAX));
        sysEmployeeTechAuthMapper.updateById(entity);
        log.info("技术授权收回 id={} emp={} {} 原因={}", entity.getId(), entity.getEmployeeName(),
                TechAuthCategoryEnum.getLabel(entity.getAuthCategory()), entity.getRevokeReason());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Long id) {
        SysEmployeeTechAuth entity = mustGet(id);
        if (!Objects.equals(TechAuthStatusEnum.PENDING.getCode(), entity.getAuthStatus()) && !Objects.equals(TechAuthStatusEnum.REJECTED.getCode(), entity.getAuthStatus())) {
            throw new BusinessException("已授权/已收回的授权记录不许删除（台账留痕），请走「收回」");
        }
        // 本表无 del_flag，deleteById 即物理删，不会占着 uk_emp_cat_from
        sysEmployeeTechAuthMapper.deleteById(id);
    }

    @Override
    public SysEmployeeTechAuth findEffective(Long employeeId, Integer authCategory, LocalDate operateDate) {
        if (employeeId == null || authCategory == null) {
            return null;
        }
        LocalDate date = operateDate == null ? LocalDate.now() : operateDate;
        LambdaQueryWrapper<SysEmployeeTechAuth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysEmployeeTechAuth::getEmployeeId, employeeId)
                .eq(SysEmployeeTechAuth::getAuthCategory, authCategory)
                .eq(SysEmployeeTechAuth::getAuthStatus, TechAuthStatusEnum.GRANTED.getCode());
        applyEffective(wrapper, date);
        wrapper.orderByDesc(SysEmployeeTechAuth::getTechLevel).last("LIMIT 1");
        return sysEmployeeTechAuthMapper.selectOne(wrapper);
    }

    // 四、越权登记台账

    @Override
    public TechAuthCheckVO checkAuthorized(Long employeeId, Integer authCategory,
                                           Integer requiredLevel, String itemCode, LocalDate operateDate) {
        TechAuthCheckVO vo = new TechAuthCheckVO();
        vo.setEmployeeId(employeeId);
        vo.setAuthCategory(authCategory);
        vo.setAuthCategoryText(TechAuthCategoryEnum.getLabel(authCategory));
        vo.setRequiredLevel(requiredLevel);
        vo.setAuthorized(false);
        vo.setPassed(false);

        if (employeeId == null) {
            vo.setMessage("当前登录人没有关联员工档案，无法判定技术授权，请先在系统管理里补员工的员工档案");
            return vo;
        }
        EmployeeBriefVO emp = systemFacadeService.findEmployee(employeeId);
        vo.setEmployeeName(emp == null ? null : emp.getEmpName());
        if (emp == null) {
            vo.setMessage("操作者（员工ID " + employeeId + "）档案不存在，无法判定技术授权");
            return vo;
        }
        if (TechAuthCategoryEnum.fromCode(authCategory) == null) {
            vo.setMessage("授权类别不合法，无法判定");
            return vo;
        }

        SysEmployeeTechAuth held = findEffective(employeeId, authCategory, operateDate);
        if (held == null) {
            vo.setMessage(emp.getEmpName() + " 没有「" + TechAuthCategoryEnum.getLabel(authCategory)
                    + "」类在有效期内的技术授权，不能开展" + TechLevelEnum.getLabel(requiredLevel)
                    + "操作（《医疗机构手术分级管理办法》要求授权到医师本人）");
            return vo;
        }
        vo.setHeldLevel(held.getTechLevel());
        if (requiredLevel != null && held.getTechLevel() < requiredLevel) {
            vo.setMessage(emp.getEmpName() + " 的「" + TechAuthCategoryEnum.getLabel(authCategory)
                    + "」授权上限为" + TechLevelEnum.getLabel(held.getTechLevel())
                    + "，低于本次要求的" + TechLevelEnum.getLabel(requiredLevel) + "，不能开展");
            return vo;
        }
        String code = TextUtil.trimToNull(itemCode);
        boolean itemAuthRequired = itemAuthRequired(authCategory, requiredLevel);
        boolean scopeBlank = !TextUtil.hasText(held.getItemScope());
        if (scopeBlank) {
            if (itemAuthRequired) {
                vo.setMessage(emp.getEmpName() + " 的「" + TechAuthCategoryEnum.getLabel(authCategory)
                        + "」只授到" + TechLevelEnum.getLabel(held.getTechLevel())
                        + "整体，没有登记可做哪些术式；按《医疗机构手术分级管理办法》三、四级手术须"
                        + "逐项授权，请医务科在技术授权里为该医师勾选术式明细后再排台");
                return vo;
            }
        } else if (code == null) {
            if (itemAuthRequired) {
                vo.setMessage("本次" + TechLevelEnum.getLabel(requiredLevel) + "手术没有填术式编码，"
                        + "无法核对" + emp.getEmpName() + " 的逐项授权明细；请先在申请单上从手术分级目录里选术式");
                return vo;
            }
        } else if (!scopeContains(held.getItemScope(), code)) {
            String itemName = itemNameOf(code);
            vo.setMessage(emp.getEmpName() + " 的「" + TechAuthCategoryEnum.getLabel(authCategory)
                    + "」为逐项授权，明细里没有本次术式 "
                    + (itemName == null ? code : itemName + "（" + code + "）")
                    + "（已授 " + scopeCount(held.getItemScope()) + " 项，明细见技术授权台账）");
            return vo;
        }
        vo.setAuthorized(true);
        vo.setPassed(true);
        return vo;
    }

    @Override
    public List<Long> listQualifiedEmployeeIds(Integer authCategory, Integer requiredLevel, String itemCode, LocalDate operateDate) {
        if (authCategory == null) {
            return List.of();
        }
        LocalDate date = operateDate == null ? LocalDate.now() : operateDate;
        LambdaQueryWrapper<SysEmployeeTechAuth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysEmployeeTechAuth::getAuthCategory, authCategory)
                .eq(SysEmployeeTechAuth::getAuthStatus, TechAuthStatusEnum.GRANTED.getCode());
        applyEffective(wrapper, date);
        String code = TextUtil.trimToNull(itemCode);
        return sysEmployeeTechAuthMapper.selectList(wrapper).stream()
                .filter(row -> requiredLevel == null || (row.getTechLevel() != null && row.getTechLevel() >= requiredLevel))
                // 与 checkAuthorized 同一口径：三、四级手术必须先有术式明细且明细里含本次术式
                .filter(row -> itemScopePasses(authCategory, requiredLevel, row.getItemScope(), code))
                .map(SysEmployeeTechAuth::getEmployeeId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TechAuthCheckVO gate(TechAuthGateDTO gate) {
        if (gate == null) {
            throw new BusinessException("准入校验缺少入参");
        }
        if (gate.getEmployeeId() == null) {
            gate.setEmployeeId(resolveEmployeeIdByName(gate.getEmployeeName()));
        }
        if (gate.getEmployeeId() == null) {
            throw new BusinessException("准入校验缺少操作者（员工ID）");
        }
        LocalDate date = gate.getOperateDate() == null ? LocalDate.now() : gate.getOperateDate();
        TechAuthCheckVO check = checkAuthorized(gate.getEmployeeId(), gate.getAuthCategory(),
                gate.getRequiredLevel(), gate.getItemCode(), date);
        if (check.isAuthorized()) {
            return check;
        }
        if (!gate.isEmergency()) {
            throw new BusinessException(check.getMessage());
        }
        // 急诊/抢救：等不起，放行但必须留痕，事后由上级确认
        BizTechAuthOverride override = new BizTechAuthOverride();
        override.setSourceType(gate.getSourceType());
        override.setSourceId(gate.getSourceId());
        override.setSourceNo(gate.getSourceNo());
        override.setEmployeeId(gate.getEmployeeId());
        override.setEmployeeName(check.getEmployeeName());
        override.setAuthCategory(gate.getAuthCategory());
        override.setRequiredLevel(gate.getRequiredLevel() == null ? 0 : gate.getRequiredLevel());
        override.setHeldLevel(check.getHeldLevel());
        override.setReason(TextUtil.cutToNull(TextUtil.hasText(gate.getReason())
                ? gate.getReason() : "急诊/抢救越权：" + check.getMessage(), REASON_MAX));
        override.setOccurTime(LocalDateTime.now());
        override.setOverrideStatus(TechOverrideConfirmEnum.PENDING.getCode());
        bizTechAuthOverrideMapper.insert(override);
        check.setPassed(true);
        check.setOverrideId(override.getId());
        log.warn("急诊越权放行：emp={} {} 要求={} 现有={} 单据={} 登记ID={}",
                check.getEmployeeName(), TechAuthCategoryEnum.getLabel(gate.getAuthCategory()),
                TechLevelEnum.getLabel(gate.getRequiredLevel()), TechLevelEnum.getLabel(check.getHeldLevel()),
                TechOverrideSourceEnum.getLabel(gate.getSourceType()), override.getId());
        return check;
    }

    // 五、内部工具

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<TechAuthBackfillVO> backfillItemScope(TechAuthBackfillDTO dto) {
        TechAuthBackfillDTO query = dto == null ? new TechAuthBackfillDTO() : dto;
        int fromLevel = query.getFromLevel() == null ? ITEM_AUTH_FROM_LEVEL : query.getFromLevel();
        boolean dryRun = Boolean.TRUE.equals(query.getDryRun());
        LambdaQueryWrapper<SysEmployeeTechAuth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysEmployeeTechAuth::getAuthCategory, TechAuthCategoryEnum.SURGERY.getCode())
                .eq(SysEmployeeTechAuth::getAuthStatus, TechAuthStatusEnum.GRANTED.getCode())
                .ge(SysEmployeeTechAuth::getTechLevel, fromLevel)
                .eq(query.getEmployeeId() != null, SysEmployeeTechAuth::getEmployeeId, query.getEmployeeId())
                .and(w -> w.isNull(SysEmployeeTechAuth::getItemScope).or().eq(SysEmployeeTechAuth::getItemScope, ""))
                .orderByDesc(SysEmployeeTechAuth::getTechLevel)
                .orderByAsc(SysEmployeeTechAuth::getEmployeeId);
        List<SysEmployeeTechAuth> rows = sysEmployeeTechAuthMapper.selectList(wrapper);

        List<TechAuthBackfillVO> result = new java.util.ArrayList<>();
        for (SysEmployeeTechAuth row : rows) {
            List<String> codes = operationCatalogService.codesForDept(row.getDeptId(), row.getTechLevel());
            TechAuthBackfillVO vo = new TechAuthBackfillVO();
            vo.setAuthId(row.getId());
            vo.setEmployeeId(row.getEmployeeId());
            vo.setEmployeeName(row.getEmployeeName());
            vo.setDeptName(row.getDeptName());
            vo.setTechLevel(row.getTechLevel());
            vo.setTechLevelText(TechLevelEnum.getLabelOrUnknown(row.getTechLevel()));
            vo.setItemCount(codes.size());
            vo.setApplied(false);
            if (codes.isEmpty()) {
                vo.setSkipReason("本科室目录里没有级别不超过" + vo.getTechLevelText() + "的术式");
                result.add(vo);
                continue;
            }
            String joined = String.join(",", codes);
            if (joined.length() > 500) {
                vo.setSkipReason("明细超出 500 字符（" + codes.size() + " 项），请人工收窄后单独登记");
                result.add(vo);
                continue;
            }
            if (!dryRun) {
                sysEmployeeTechAuthMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SysEmployeeTechAuth>()
                        .eq(SysEmployeeTechAuth::getId, row.getId())
                        .set(SysEmployeeTechAuth::getItemScope, joined)
                        .set(SysEmployeeTechAuth::getRemark, TextUtil.cutToNull(
                                (TextUtil.hasText(row.getRemark()) ? row.getRemark() + "｜" : "")
                                        + "按科室目录回填术式明细（" + codes.size() + " 项）", REASON_MAX)));
                vo.setApplied(true);
            }
            result.add(vo);
        }
        log.info("存量手术授权回填术式明细：命中 {} 条，{}", result.size(), dryRun ? "仅试算未落库" : "已落库");
        return result;
    }

    @Override
    public PageResult<TechAuthOverrideVO> overrideListPage(TechAuthOverridePageQueryDTO query) {
        LambdaQueryWrapper<BizTechAuthOverride> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(TextUtil.hasText(query.getEmployeeName()), BizTechAuthOverride::getEmployeeName, TextUtil.trimToNull(query.getEmployeeName()))
                .eq(query.getAuthCategory() != null, BizTechAuthOverride::getAuthCategory, query.getAuthCategory())
                .eq(query.getSourceType() != null, BizTechAuthOverride::getSourceType, query.getSourceType())
                .eq(query.getOverrideStatus() != null, BizTechAuthOverride::getOverrideStatus, query.getOverrideStatus())
                .orderByDesc(BizTechAuthOverride::getId);
        Page<BizTechAuthOverride> page = bizTechAuthOverrideMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        List<TechAuthOverrideVO> records = page.getRecords().stream().map(this::toOverrideVO).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmOverride(TechAuthOverrideConfirmDTO dto) {
        BizTechAuthOverride entity = bizTechAuthOverrideMapper.selectById(dto.getId());
        if (entity == null) {
            throw new BusinessException("越权登记不存在");
        }
        if (!Objects.equals(TechOverrideConfirmEnum.PENDING.getCode(), entity.getOverrideStatus())) {
            throw new BusinessException("该越权登记已确认，不能重复确认");
        }
        Long supervisorId = UserUtils.getCurrentUser().getEmployeeId();
        if (supervisorId != null && supervisorId.equals(entity.getEmployeeId())) {
            throw new BusinessException("越权本人不能确认自己的越权登记（事后追认必须由上级或医务科做，否则等于自己给自己补授权）");
        }
        entity.setOverrideStatus(TechOverrideConfirmEnum.CONFIRMED.getCode());
        entity.setSupervisorId(supervisorId);
        entity.setSupervisorName(UserUtils.getCurrentUser().getRealName());
        entity.setConfirmTime(LocalDateTime.now());
        entity.setConfirmOpinion(TextUtil.cutToNull(dto.getConfirmOpinion(), REASON_MAX));
        bizTechAuthOverrideMapper.updateById(entity);
        log.info("越权登记确认 id={} emp={} 确认人={}", entity.getId(), entity.getEmployeeName(), entity.getSupervisorName());
    }

    /**
     * 按姓名回捞员工ID（术者/内镜医师在库里只有姓名字符串的历史单据用）。
     * <p>查不到与重名都拒：前者多半是外院专家没建档，后者根本判不出是谁，
     * 两种情况下放行都是「闸门形同虚设」。
     */
    private Long resolveEmployeeIdByName(String employeeName) {
        String name = TextUtil.trimToNull(employeeName);
        if (name == null) {
            return null;
        }
        List<EmployeeBriefVO> hits = systemFacadeService.listEmployeesByName(name);
        if (hits.isEmpty()) {
            throw new BusinessException("未找到医师「" + name + "」的员工档案，无法校验技术授权（请先在系统管理→员工档案建档，或改由选择具体员工）");
        }
        if (hits.size() > 1) {
            throw new BusinessException("医师「" + name + "」有 " + hits.size() + " 条同名员工档案，无法判定是谁的技术授权，请在单据上指定到具体员工");
        }
        return hits.get(0).getId();
    }

    /**
     * 有效期覆盖指定日期（含边界）：valid_from <= date <= valid_until，NULL 有效期 = 长期
     */
    private void applyEffective(LambdaQueryWrapper<SysEmployeeTechAuth> wrapper, LocalDate date) {
        wrapper.le(SysEmployeeTechAuth::getValidFrom, date)
                .and(w -> w.isNull(SysEmployeeTechAuth::getValidUntil)
                        .or().ge(SysEmployeeTechAuth::getValidUntil, date));
    }

    private boolean hasSamePeriod(Long employeeId, Integer category, LocalDate validFrom, Long excludeId) {
        LambdaQueryWrapper<SysEmployeeTechAuth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysEmployeeTechAuth::getEmployeeId, employeeId)
                .eq(SysEmployeeTechAuth::getAuthCategory, category)
                .eq(SysEmployeeTechAuth::getValidFrom, validFrom)
                .ne(excludeId != null, SysEmployeeTechAuth::getId, excludeId);
        return sysEmployeeTechAuthMapper.exists(wrapper);
    }

    private boolean scopeContains(String itemScope, String itemCode) {
        return Arrays.stream(itemScope.split(","))
                .map(String::trim)
                .anyMatch(s -> s.equalsIgnoreCase(itemCode.trim()));
    }

    /**
     * 是否走「逐项授权」：只有手术类别、且本次要求级别达到三、四级才逐项判。
     * <p>麻醉按级别授（一台手术的麻醉级别由术式级别带来，不存在「这台麻醉能做、那台不能做」的术式白名单），
     * 介入另按目录管理，都不套手术的术式明细规则。
     */
    private boolean itemAuthRequired(Integer authCategory, Integer requiredLevel) {
        return Objects.equals(TechAuthCategoryEnum.SURGERY.getCode(), authCategory)
                && requiredLevel != null && requiredLevel >= ITEM_AUTH_FROM_LEVEL;
    }

    /**
     * 批量候选用的逐项判定（与 {@link #checkAuthorized} 同口径的布尔版）。
     */
    private boolean itemScopePasses(Integer authCategory, Integer requiredLevel, String itemScope, String itemCode) {
        boolean needItem = itemAuthRequired(authCategory, requiredLevel);
        boolean scopeBlank = !TextUtil.hasText(itemScope);
        if (scopeBlank) {
            return !needItem;
        }
        if (!TextUtil.hasText(itemCode)) {
            return !needItem;
        }
        return scopeContains(itemScope, itemCode);
    }

    private String itemNameOf(String itemCode) {
        return operationCatalogService.nameOf(itemCode);
    }

    /**
     * 术式明细落库前的收口。
     *
     * <p>规则（《医疗机构手术分级管理办法》第十三条 + 本院目录口径）：
     * <ol>
     *   <li>只有「手术」类别谈术式明细；麻醉按级别授、介入按目录另管，明细列留空；</li>
     *   <li>授到<b>三、四级</b>必须逐项选术式——不选就退，不允许再用「授到几级就等于能做该级全部术式」；</li>
     *   <li>明细里的每个编码都必须在手术分级管理目录里存在且启用（自己编编码=绕过闸门）；</li>
     *   <li>明细术式的级别不得超过本次授权上限（否则等于借三级授权做四级台）。</li>
     * </ol>
     * 一级、二级可以留空，表示该级别术式整级可做。
     */
    private String normalizeItemScope(TechAuthUpsertDTO dto, String empName) {
        String raw = TextUtil.trimToNull(dto.getItemScope());
        boolean surgery = Objects.equals(TechAuthCategoryEnum.SURGERY.getCode(), dto.getAuthCategory());
        if (!surgery) {
            // 非手术类别不套术式明细：已有值原样保留，避免编辑时把历史备注冲掉
            return TextUtil.cutToNull(raw, 500);
        }
        Integer level = dto.getTechLevel();
        if (raw == null) {
            if (level != null && level >= ITEM_AUTH_FROM_LEVEL) {
                throw new BusinessException("授到「" + TechLevelEnum.getLabel(level) + "」必须逐项选择术式明细"
                        + "（三、四级手术按《医疗机构手术分级管理办法》逐项授予，不再整级授权）；"
                        + "请从手术分级目录里勾选该医师实际能做的术式");
            }
            return null;
        }
        Set<String> codes = new LinkedHashSet<>();
        for (String part : raw.split("[,，;；\\s]+")) {
            String code = part.trim();
            if (!code.isEmpty()) {
                codes.add(code);
            }
        }
        if (codes.isEmpty()) {
            if (level != null && level >= ITEM_AUTH_FROM_LEVEL) {
                throw new BusinessException("授到「" + TechLevelEnum.getLabel(level) + "」的术式明细不能为空");
            }
            return null;
        }
        for (String code : codes) {
            Integer itemLevel = operationCatalogService.levelOf(code);
            if (itemLevel == null) {
                throw new BusinessException("术式编码 " + code + " 不在手术分级管理目录内（或已停用），"
                        + "不能授给" + empName + "：授权明细只能填目录里的术式，否则闸门判不出它的级别");
            }
            if (level != null && itemLevel > level) {
                throw new BusinessException("术式 " + code + "（" + operationCatalogService.nameOf(code) + "）是"
                        + TechLevelEnum.getLabel(itemLevel) + "，高于本次授权上限"
                        + TechLevelEnum.getLabel(level) + "，不能授（要授请先把级别上限提到"
                        + TechLevelEnum.getLabel(itemLevel) + "）");
            }
        }
        String joined = String.join(",", codes);
        if (joined.length() > 500) {
            throw new BusinessException("术式明细过长（" + joined.length() + " 字符，上限 500）：共 " + codes.size()
                    + " 项，请只保留该医师实际独立开展的术式");
        }
        return joined;
    }

    private long scopeCount(String itemScope) {
        return Arrays.stream(itemScope.split(",")).map(String::trim).filter(s -> !s.isEmpty()).count();
    }

    private SysEmployeeTechAuth mustGet(Long id) {
        // C-非 web 入参：私有守卫，除 GET 标量参数外还被多个审批 DTO 的内部调用共用（传 dto.getId()），Bean Validation 不覆盖，保留
        if (id == null) {
            throw new BusinessException("授权记录ID不能为空");
        }
        SysEmployeeTechAuth entity = sysEmployeeTechAuthMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException("授权记录不存在或已删除");
        }
        return entity;
    }

    private EmployeeTechAuthVO toVO(SysEmployeeTechAuth entity) {
        EmployeeTechAuthVO vo = new EmployeeTechAuthVO();
        vo.setId(entity.getId());
        vo.setEmployeeId(entity.getEmployeeId());
        vo.setEmployeeName(entity.getEmployeeName());
        vo.setDeptId(entity.getDeptId());
        vo.setDeptName(entity.getDeptName());
        vo.setTitle(entity.getTitle());
        vo.setAuthCategory(entity.getAuthCategory());
        vo.setAuthCategoryText(TechAuthCategoryEnum.getLabel(entity.getAuthCategory()));
        vo.setTechLevel(entity.getTechLevel());
        vo.setTechLevelText(TechLevelEnum.getLabel(entity.getTechLevel()));
        vo.setItemScope(entity.getItemScope());
        vo.setAuthType(entity.getAuthType());
        vo.setAuthTypeText(authTypeText(entity.getAuthType()));
        vo.setAuthBasis(entity.getAuthBasis());
        vo.setValidFrom(entity.getValidFrom());
        vo.setValidUntil(entity.getValidUntil());
        vo.setIndefinite(entity.getValidUntil() == null);
        vo.setAuthStatus(entity.getAuthStatus());
        vo.setAuthStatusText(TechAuthStatusEnum.getLabel(entity.getAuthStatus()));
        LocalDate today = LocalDate.now();
        vo.setEffective(Objects.equals(TechAuthStatusEnum.GRANTED.getCode(), entity.getAuthStatus())
                && !entity.getValidFrom().isAfter(today)
                && (entity.getValidUntil() == null || !entity.getValidUntil().isBefore(today)));
        vo.setCanApprove(Objects.equals(TechAuthStatusEnum.PENDING.getCode(), entity.getAuthStatus()));
        vo.setCanRevoke(Objects.equals(TechAuthStatusEnum.GRANTED.getCode(), entity.getAuthStatus()));
        vo.setCanEdit(Objects.equals(TechAuthStatusEnum.PENDING.getCode(), entity.getAuthStatus()) || Objects.equals(TechAuthStatusEnum.REJECTED.getCode(), entity.getAuthStatus()));
        vo.setApplyBy(entity.getApplyBy());
        vo.setApplyTime(entity.getApplyTime());
        vo.setApproverId(entity.getApproverId());
        vo.setApproverName(entity.getApproverName());
        vo.setApproveTime(entity.getApproveTime());
        vo.setApproveOpinion(entity.getApproveOpinion());
        vo.setRevokeBy(entity.getRevokeBy());
        vo.setRevokeTime(entity.getRevokeTime());
        vo.setRevokeReason(entity.getRevokeReason());
        vo.setRemark(entity.getRemark());
        return vo;
    }

    private TechAuthOverrideVO toOverrideVO(BizTechAuthOverride entity) {
        TechAuthOverrideVO vo = new TechAuthOverrideVO();
        vo.setId(entity.getId());
        vo.setSourceType(entity.getSourceType());
        vo.setSourceTypeText(TechOverrideSourceEnum.getLabel(entity.getSourceType()));
        vo.setSourceId(entity.getSourceId());
        vo.setSourceNo(entity.getSourceNo());
        vo.setEmployeeId(entity.getEmployeeId());
        vo.setEmployeeName(entity.getEmployeeName());
        vo.setAuthCategory(entity.getAuthCategory());
        vo.setAuthCategoryText(TechAuthCategoryEnum.getLabel(entity.getAuthCategory()));
        vo.setRequiredLevel(entity.getRequiredLevel());
        vo.setRequiredLevelText(TechLevelEnum.getLabel(entity.getRequiredLevel()));
        vo.setHeldLevel(entity.getHeldLevel());
        vo.setHeldLevelText(entity.getHeldLevel() == null ? "无该类别授权" : TechLevelEnum.getLabel(entity.getHeldLevel()));
        vo.setReason(entity.getReason());
        vo.setOccurTime(entity.getOccurTime());
        vo.setOverrideStatus(entity.getOverrideStatus());
        vo.setOverrideStatusText(Objects.equals(TechOverrideConfirmEnum.CONFIRMED.getCode(), entity.getOverrideStatus())
                ? TechOverrideConfirmEnum.CONFIRMED.getLabel() : TechOverrideConfirmEnum.PENDING.getLabel());
        vo.setSupervisorId(entity.getSupervisorId());
        vo.setSupervisorName(entity.getSupervisorName());
        vo.setConfirmTime(entity.getConfirmTime());
        vo.setConfirmOpinion(entity.getConfirmOpinion());
        vo.setCreateTime(entity.getCreateTime());
        // 确认键与写入侧同一条规矩：越权本人不能追认自己（否则等于自己给自己补授权），界面上也就不给这个按钮
        Long me = UserUtils.getCurrentUser().getEmployeeId();
        vo.setCanConfirm(Objects.equals(TechOverrideConfirmEnum.PENDING.getCode(), entity.getOverrideStatus())
                && !(me != null && me.equals(entity.getEmployeeId())));
        return vo;
    }

    private String authTypeText(Integer type) {
        if (type == null) {
            return "";
        }
        return dictCacheService.getDicDataLabel(DictTypeConst.TECH_AUTH_TYPE, type);
    }
}