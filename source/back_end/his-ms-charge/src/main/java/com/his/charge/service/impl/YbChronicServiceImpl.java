package com.his.charge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.spi.service.PatientFacadeService;
import com.his.charge.dto.*;
import com.his.charge.entity.BizYbChronicCatalog;
import com.his.charge.entity.BizYbChronicReg;
import com.his.charge.mapper.BizYbChronicCatalogMapper;
import com.his.charge.mapper.BizYbChronicRegMapper;
import com.his.charge.service.YbChronicService;
import com.his.charge.vo.ChronicCatalogVO;
import com.his.charge.vo.ChronicRegListVO;
import com.his.charge.vo.ChronicRegSummaryVO;
import com.his.common.enums.BizTypeEnum;
import com.his.common.enums.EnableStatusEnum;
import com.his.common.enums.YbChronicApplySourceEnum;
import com.his.common.enums.YbChronicDisplayStatusEnum;
import com.his.common.enums.YbChronicRegStatusEnum;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.service.SysMessageService;
import com.his.spi.vo.EmployeeBriefVO;
import com.his.spi.vo.PatientBriefVO;
import com.his.common.base.PageResult;
import com.his.common.entity.CurrentUser;
import com.his.common.exception.BusinessException;
import com.his.spi.service.RedisSequenceService;
import com.his.common.util.SensitiveMaskUtil;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 门诊慢特病服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class YbChronicServiceImpl extends ServiceImpl<BizYbChronicRegMapper, BizYbChronicReg> implements YbChronicService {

    private static final String AUDIT_PERMISSION = "finance:insuranceChronic:audit";

    private final BizYbChronicCatalogMapper bizYbChronicCatalogMapper;

    private final BizYbChronicRegMapper bizYbChronicRegMapper;

    private final PatientFacadeService patientFacadeService;

    private final RedisSequenceService redisSequenceService;

    private final SystemFacadeService systemFacadeService;

    private final SysMessageService sysMessageService;

    @Override
    public PageResult<ChronicCatalogVO> catalogListPage(ChronicCatalogPageQueryDTO queryDTO) {
        IPage<BizYbChronicCatalog> page = bizYbChronicCatalogMapper.selectPage(
                new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize()), catalogWrapper(queryDTO));
        List<ChronicCatalogVO> voList = page.getRecords().stream().map(this::toCatalogVO).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), voList);
    }

    @Override
    public List<ChronicCatalogVO> selectCatalogList() {
        ChronicCatalogPageQueryDTO query = new ChronicCatalogPageQueryDTO();
        query.setStatus(1);
        return bizYbChronicCatalogMapper.selectList(catalogWrapper(query)).stream().map(this::toCatalogVO).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChronicCatalogVO catalogUpsert(ChronicCatalogUpsertDTO dto) {
        String code = dto.getDiseaseCode().trim();
        BizYbChronicCatalog dup = bizYbChronicCatalogMapper.selectOne(new LambdaQueryWrapper<BizYbChronicCatalog>()
                .eq(BizYbChronicCatalog::getDiseaseCode, code)
                .ne(dto.getId() != null, BizYbChronicCatalog::getId, dto.getId())
                .last("LIMIT 1"));
        if (dup != null) {
            throw new BusinessException("病种编码已存在：" + code);
        }
        BizYbChronicCatalog entity;
        boolean creating = dto.getId() == null;
        if (creating) {
            entity = new BizYbChronicCatalog();
            entity.setStatus(dto.getStatus());
        } else {
            entity = requireCatalog(dto.getId());
            if (dto.getStatus() != null) {
                entity.setStatus(dto.getStatus());
            }
        }
        entity.setDiseaseCode(code);
        entity.setDiseaseName(TextUtil.cut(dto.getDiseaseName(), 200));
        entity.setDiseaseType(dto.getDiseaseType());
        entity.setIcdCode(TextUtil.cut(dto.getIcdCode(), 32));
        entity.setDefaultValidMonths(dto.getDefaultValidMonths());
        entity.setRemark(TextUtil.cut(dto.getRemark(), 500));
        entity.setUpdateBy(UserUtils.getCurrentUser().getRealName());
        if (creating) {
            bizYbChronicCatalogMapper.insert(entity);
        } else {
            bizYbChronicCatalogMapper.updateById(entity);
        }
        return toCatalogVO(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeCatalogStatus(Long id, Integer status) {
        // D-业务规则：id/status 必填与 status 0/1 码值合法性写在同一条件里，整条保留不拆（拆分会把一条 500 拆成 400+500 两条路径，收益为零）
        if (id == null || status == null || (status != 0 && status != 1)) {
            throw new BusinessException("参数不合法：id 与 status(0/1) 必填");
        }
        BizYbChronicCatalog entity = requireCatalog(id);
        entity.setStatus(status);
        entity.setUpdateBy(UserUtils.getCurrentUser().getRealName());
        bizYbChronicCatalogMapper.updateById(entity);
    }

    @Override
    public PageResult<ChronicRegListVO> regListPage(ChronicRegPageQueryDTO queryDTO) {
        LocalDate today = LocalDate.now();
        LambdaQueryWrapper<BizYbChronicReg> wrapper = new LambdaQueryWrapper<BizYbChronicReg>()
                .eq(queryDTO.getRegStatus() != null, BizYbChronicReg::getRegStatus, queryDTO.getRegStatus())
                .eq(queryDTO.getDiseaseType() != null, BizYbChronicReg::getDiseaseType, queryDTO.getDiseaseType())
                .eq(queryDTO.getCatalogId() != null, BizYbChronicReg::getCatalogId, queryDTO.getCatalogId())
                .eq(queryDTO.getPatientId() != null, BizYbChronicReg::getPatientId, queryDTO.getPatientId())
                .eq(queryDTO.getApplicantEmpId() != null, BizYbChronicReg::getApplicantEmpId, queryDTO.getApplicantEmpId())
                .and(TextUtil.hasText(queryDTO.getKeyword()), w -> w
                        .like(BizYbChronicReg::getRegNo, queryDTO.getKeyword())
                        .or().like(BizYbChronicReg::getPatientName, queryDTO.getKeyword())
                        .or().like(BizYbChronicReg::getPatientNo, queryDTO.getKeyword())
                        .or().like(BizYbChronicReg::getDiseaseName, queryDTO.getKeyword())
                        .or().like(BizYbChronicReg::getApplicantName, queryDTO.getKeyword())
                        .or().like(BizYbChronicReg::getRegisterEmpName, queryDTO.getKeyword()))
                // 列表不捞诊断依据长文本；待审核按提交时间置顶，台账按备案日期倒序。
                .select(BizYbChronicReg.class, field -> !"certifyBasis".equals(field.getProperty()))
                .orderByAsc(BizYbChronicReg::getRegStatus)
                .orderByDesc(BizYbChronicReg::getSubmitTime)
                .orderByDesc(BizYbChronicReg::getRegisterDate)
                .orderByDesc(BizYbChronicReg::getId);
        if (Boolean.TRUE.equals(queryDTO.getOnlyExpired())) {
            wrapper.eq(BizYbChronicReg::getRegStatus, YbChronicRegStatusEnum.VALID.getCode())
                    .isNotNull(BizYbChronicReg::getValidEnd)
                    .lt(BizYbChronicReg::getValidEnd, today);
        }
        IPage<BizYbChronicReg> page = bizYbChronicRegMapper.selectPage(new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize()), wrapper);
        List<ChronicRegListVO> voList = page.getRecords().stream().map(entity -> toRegVO(entity, today)).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), voList);
    }

    @Override
    public ChronicRegListVO regGetById(Long id) {
        return toRegVO(requireReg(id), LocalDate.now());
    }

    @Override
    public List<ChronicRegListVO> regActiveOfPatient(Long patientId) {
        if (patientId == null) {
            return List.of();
        }
        LocalDate today = LocalDate.now();
        return bizYbChronicRegMapper.selectList(new LambdaQueryWrapper<BizYbChronicReg>()
                        .eq(BizYbChronicReg::getPatientId, patientId)
                        .eq(BizYbChronicReg::getRegStatus, YbChronicRegStatusEnum.VALID.getCode())
                        .orderByDesc(BizYbChronicReg::getRegisterDate))
                .stream().map(entity -> toRegVO(entity, today)).toList();
    }

    @Override
    public ChronicRegSummaryVO regSummary() {
        ChronicRegSummaryVO vo = bizYbChronicRegMapper.summary();
        if (vo == null) {
            vo = new ChronicRegSummaryVO();
        }
        if (vo.getPendingCount() == null) {
            vo.setPendingCount(0);
        }
        return vo;
    }

    @Override
    public PageResult<ChronicRegListVO> applyMyPage(ChronicRegPageQueryDTO queryDTO) {
        CurrentUser user = requireUser();
        queryDTO.setApplicantEmpId(user.getEmployeeId());
        return regListPage(queryDTO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChronicRegListVO applySubmit(ChronicApplySubmitDTO dto, Integer sourceType) {
        CurrentUser user = requireUser();
        YbChronicApplySourceEnum source = YbChronicApplySourceEnum.fromCode(sourceType);
        if (source == null) {
            throw new BusinessException("申请来源不合法");
        }
        BizYbChronicCatalog catalog = requireCatalog(dto.getCatalogId());
        if (!Objects.equals(EnableStatusEnum.ENABLED.getCode(), catalog.getStatus())) {
            throw new BusinessException("病种「" + catalog.getDiseaseName() + "」已停用");
        }
        PatientBriefVO patient = patientFacadeService.findPatient(dto.getPatientId());
        if (patient == null) {
            throw new BusinessException("患者不存在或已删除");
        }
        assertNoOpenApply(patient.getId(), catalog.getDiseaseCode());
        assertNoActiveDuplicate(patient.getId(), catalog.getDiseaseCode(), BizYbChronicReg.LONG_TERM_KEY, null);

        LocalDateTime now = LocalDateTime.now();
        BizYbChronicReg entity = new BizYbChronicReg();
        entity.setRegNo(redisSequenceService.generateChronicRegNo());
        entity.setRegStatus(YbChronicRegStatusEnum.PENDING.getCode());
        entity.setSourceType(source.getCode());
        entity.setPatientId(patient.getId());
        entity.setPatientName(TextUtil.cut(patient.getPatientName(), 50));
        entity.setPatientNo(TextUtil.cut(patient.getPatientNo(), 32));
        entity.setMedicalInsuranceNo(TextUtil.cut(patient.getMedicalInsuranceNo(), 32));
        entity.setCatalogId(catalog.getId());
        entity.setDiseaseCode(catalog.getDiseaseCode());
        entity.setDiseaseName(catalog.getDiseaseName());
        entity.setDiseaseType(catalog.getDiseaseType());
        entity.setCertifyDate(dto.getCertifyDate());
        entity.setCertifyBasis(TextUtil.cut(dto.getCertifyBasis(), 500));
        entity.setRemark(TextUtil.cut(dto.getRemark(), 500));
        entity.setApplicantEmpId(user.getEmployeeId());
        entity.setApplicantName(TextUtil.cut(user.getRealName(), 64));
        entity.setSubmitTime(now);
        if (source == YbChronicApplySourceEnum.DOCTOR) {
            entity.setApplyDeptId(user.getDeptId());
            entity.setApplyDeptName(TextUtil.cut(user.getDeptName(), 100));
            entity.setCertifyDeptId(user.getDeptId());
            entity.setCertifyDeptName(TextUtil.cut(user.getDeptName(), 100));
            entity.setCertifyDoctorName(TextUtil.cut(user.getRealName(), 64));
        } else {
            entity.setApplyDeptId(user.getDeptId());
            entity.setApplyDeptName(TextUtil.cut(user.getDeptName(), 100));
            entity.setCertifyDeptName(TextUtil.cut(dto.getCertifyDeptName(), 100));
            entity.setCertifyDoctorName(TextUtil.cut(dto.getCertifyDoctorName(), 64));
        }
        entity.setUpdateBy(user.getRealName());
        bizYbChronicRegMapper.insert(entity);
        notifyApplySubmitted(entity);
        return toRegVO(entity, LocalDate.now());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChronicRegListVO applyApprove(ChronicApplyApproveDTO dto) {
        CurrentUser user = requireUser();
        if (dto.getValidEnd() != null && dto.getValidEnd().isBefore(dto.getValidStart())) {
            throw new BusinessException("待遇终止日不能早于生效日");
        }
        BizYbChronicReg entity = requireReg(dto.getId());
        if (!Objects.equals(YbChronicRegStatusEnum.PENDING.getCode(), entity.getRegStatus())) {
            throw new BusinessException("仅待审核申请可通过");
        }
        LocalDate validEndKey = dto.getValidEnd() == null ? BizYbChronicReg.LONG_TERM_KEY : dto.getValidEnd();
        assertNoActiveDuplicate(entity.getPatientId(), entity.getDiseaseCode(), validEndKey, entity.getId());

        String operator = user.getRealName();
        entity.setRegStatus(YbChronicRegStatusEnum.VALID.getCode());
        entity.setRegisterDeptId(user.getDeptId());
        entity.setRegisterDeptName(TextUtil.cut(user.getDeptName(), 100));
        entity.setRegisterEmpId(user.getEmployeeId());
        entity.setRegisterEmpName(TextUtil.cut(operator, 64));
        entity.setRegisterDate(dto.getRegisterDate());
        entity.setValidStart(dto.getValidStart());
        entity.setValidEnd(dto.getValidEnd());
        entity.setValidEndKey(validEndKey);
        if (TextUtil.hasText(dto.getRemark())) {
            entity.setRemark(TextUtil.cut(dto.getRemark(), 500));
        }
        entity.setUpdateBy(operator);
        int rows = bizYbChronicRegMapper.update(entity, new LambdaUpdateWrapper<BizYbChronicReg>()
                .eq(BizYbChronicReg::getId, entity.getId())
                .eq(BizYbChronicReg::getRegStatus, YbChronicRegStatusEnum.PENDING.getCode()));
        if (rows == 0) {
            throw new BusinessException("申请状态已变更，请刷新后重试");
        }
        closeApplyTodo(entity.getId());
        return toRegVO(entity, LocalDate.now());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void applyReject(ChronicRegTerminalDTO dto) {
        BizYbChronicReg entity = requireReg(dto.getId());
        if (!Objects.equals(YbChronicRegStatusEnum.PENDING.getCode(), entity.getRegStatus())) {
            throw new BusinessException("仅待审核申请可驳回");
        }
        String operator = requireUser().getRealName();
        entity.setRegStatus(YbChronicRegStatusEnum.REJECTED.getCode());
        entity.setRejectReason(TextUtil.cut(dto.getReason(), 500));
        entity.setRejectBy(operator);
        entity.setRejectTime(LocalDateTime.now());
        entity.setUpdateBy(operator);
        int rows = bizYbChronicRegMapper.update(entity, new LambdaUpdateWrapper<BizYbChronicReg>()
                .eq(BizYbChronicReg::getId, entity.getId())
                .eq(BizYbChronicReg::getRegStatus, YbChronicRegStatusEnum.PENDING.getCode()));
        if (rows == 0) {
            throw new BusinessException("申请状态已变更，请刷新后重试");
        }
        closeApplyTodo(entity.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChronicRegListVO regUpsert(ChronicRegUpsertDTO dto) {
        if (dto.getValidEnd() != null && dto.getValidEnd().isBefore(dto.getValidStart())) {
            throw new BusinessException("待遇终止日不能早于生效日");
        }
        BizYbChronicCatalog catalog = requireCatalog(dto.getCatalogId());
        if (!Objects.equals(EnableStatusEnum.ENABLED.getCode(), catalog.getStatus())) {
            throw new BusinessException("病种「" + catalog.getDiseaseName() + "」已停用，请先启用目录或换病种");
        }
        PatientBriefVO patient = patientFacadeService.findPatient(dto.getPatientId());
        if (patient == null) {
            throw new BusinessException("患者不存在或已删除");
        }
        LocalDate validEndKey = dto.getValidEnd() == null ? BizYbChronicReg.LONG_TERM_KEY : dto.getValidEnd();
        BizYbChronicReg entity;
        boolean creating = dto.getId() == null;
        if (creating) {
            assertNoActiveDuplicate(dto.getPatientId(), catalog.getDiseaseCode(), validEndKey, null);
            entity = new BizYbChronicReg();
            entity.setRegNo(redisSequenceService.generateChronicRegNo());
            entity.setRegStatus(YbChronicRegStatusEnum.VALID.getCode());
        } else {
            entity = requireReg(dto.getId());
            if (!Objects.equals(YbChronicRegStatusEnum.VALID.getCode(), entity.getRegStatus())) {
                throw new BusinessException("仅「有效」的备案可修改；已注销/已驳回是终态，请另起新单");
            }
            assertNoActiveDuplicate(dto.getPatientId(), catalog.getDiseaseCode(), validEndKey, entity.getId());
        }
        entity.setPatientId(patient.getId());
        entity.setPatientName(TextUtil.cut(patient.getPatientName(), 50));
        entity.setPatientNo(TextUtil.cut(patient.getPatientNo(), 32));
        entity.setMedicalInsuranceNo(TextUtil.cut(patient.getMedicalInsuranceNo(), 32));
        entity.setCatalogId(catalog.getId());
        entity.setDiseaseCode(catalog.getDiseaseCode());
        entity.setDiseaseName(catalog.getDiseaseName());
        entity.setDiseaseType(catalog.getDiseaseType());
        entity.setCertifyDeptId(dto.getCertifyDeptId());
        entity.setCertifyDeptName(TextUtil.cut(dto.getCertifyDeptName(), 100));
        entity.setCertifyDoctorName(TextUtil.cut(dto.getCertifyDoctorName(), 64));
        entity.setCertifyDate(dto.getCertifyDate());
        entity.setCertifyBasis(TextUtil.cut(dto.getCertifyBasis(), 500));
        entity.setRegisterDeptId(dto.getRegisterDeptId());
        entity.setRegisterDeptName(TextUtil.cut(dto.getRegisterDeptName(), 100));
        applyRegisterEmployee(entity, dto, creating);
        entity.setRegisterDate(dto.getRegisterDate());
        entity.setValidStart(dto.getValidStart());
        entity.setValidEnd(dto.getValidEnd());
        entity.setValidEndKey(validEndKey);
        entity.setRemark(TextUtil.cut(dto.getRemark(), 500));
        entity.setUpdateBy(UserUtils.getCurrentUser().getRealName());
        if (creating) {
            bizYbChronicRegMapper.insert(entity);
        } else {
            bizYbChronicRegMapper.updateById(entity);
        }
        return toRegVO(entity, LocalDate.now());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void regCancel(ChronicRegTerminalDTO dto) {
        BizYbChronicReg entity = requireReg(dto.getId());
        if (!Objects.equals(YbChronicRegStatusEnum.VALID.getCode(), entity.getRegStatus())) {
            throw new BusinessException("仅有效待遇可终止，已终止/已驳回是终态");
        }
        String operator = requireUser().getRealName();
        entity.setRegStatus(YbChronicRegStatusEnum.CANCELLED.getCode());
        entity.setCancelReason(TextUtil.cut(dto.getReason(), 500));
        entity.setCancelBy(operator);
        entity.setCancelTime(LocalDateTime.now());
        entity.setUpdateBy(operator);
        // 守卫下沉到 WHERE：读-判-写之间并发状态变更会使 Java 侧判断失效
        int rows = bizYbChronicRegMapper.update(entity, new LambdaUpdateWrapper<BizYbChronicReg>()
                .eq(BizYbChronicReg::getId, entity.getId())
                .eq(BizYbChronicReg::getRegStatus, YbChronicRegStatusEnum.VALID.getCode()));
        if (rows == 0) {
            throw new BusinessException("待遇状态已变更，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void regReject(ChronicRegTerminalDTO dto) {
        BizYbChronicReg entity = requireReg(dto.getId());
        if (!Objects.equals(YbChronicRegStatusEnum.VALID.getCode(), entity.getRegStatus())) {
            throw new BusinessException("仅有效备案可驳回，已终止/已驳回是终态");
        }
        String operator = requireUser().getRealName();
        entity.setRegStatus(YbChronicRegStatusEnum.REJECTED.getCode());
        entity.setRejectReason(TextUtil.cut(dto.getReason(), 500));
        entity.setRejectBy(operator);
        entity.setRejectTime(LocalDateTime.now());
        entity.setUpdateBy(operator);
        // 守卫下沉到 WHERE：读-判-写之间并发状态变更会使 Java 侧判断失效
        int rows = bizYbChronicRegMapper.update(entity, new LambdaUpdateWrapper<BizYbChronicReg>()
                .eq(BizYbChronicReg::getId, entity.getId())
                .eq(BizYbChronicReg::getRegStatus, YbChronicRegStatusEnum.VALID.getCode()));
        if (rows == 0) {
            throw new BusinessException("备案状态已变更，请刷新后重试");
        }
    }

    private CurrentUser requireUser() {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null || user.getEmployeeId() == null) {
            throw new BusinessException("登录状态已失效，请重新登录");
        }
        return user;
    }

    private void assertNoOpenApply(Long patientId, String diseaseCode) {
        Long count = bizYbChronicRegMapper.selectCount(new LambdaQueryWrapper<BizYbChronicReg>()
                .eq(BizYbChronicReg::getPatientId, patientId)
                .eq(BizYbChronicReg::getDiseaseCode, diseaseCode)
                .eq(BizYbChronicReg::getRegStatus, YbChronicRegStatusEnum.PENDING.getCode()));
        if (count != null && count > 0) {
            throw new BusinessException("该患者在此病种下已有待审核申请，请勿重复提交");
        }
    }

    private void notifyApplySubmitted(BizYbChronicReg entity) {
        try {
            List<EmployeeBriefVO> receivers = systemFacadeService.listEmployeesByPermission(AUDIT_PERMISSION);
            if (receivers == null || receivers.isEmpty()) {
                return;
            }
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("patientId", String.valueOf(entity.getPatientId()));
            payload.put("patientName", entity.getPatientName());
            payload.put("regNo", entity.getRegNo());
            payload.put("diseaseName", entity.getDiseaseName());
            String content = entity.getPatientName() + " 申请「" + entity.getDiseaseName() + "」待遇认定";
            for (EmployeeBriefVO receiver : receivers) {
                sysMessageService.sendSystemMessage(receiver.getId(), receiver.getEmpName(),
                        "慢特病待遇申请待审核", content,
                        BizTypeEnum.INSURANCE_CHRONIC_APPLY.getType(), entity.getId(),
                        "warning", JSONUtil.toJsonStr(payload), 0);
            }
        } catch (Exception e) {
            log.warn("[慢特病申请] 审核待办发送失败 applyId={}：{}", entity.getId(), e.getMessage());
        }
    }

    private void closeApplyTodo(Long applyId) {
        try {
            sysMessageService.closeTodoByBiz(BizTypeEnum.INSURANCE_CHRONIC_APPLY.getType(), applyId, 1);
        } catch (Exception e) {
            log.warn("[慢特病申请] 审核待办闭环失败 applyId={}：{}", applyId, e.getMessage());
        }
    }

    /**
     * 经办人归属：新建不传姓名就落当前登录人（谁点保存就是谁办的）；
     * 传了姓名视为外部经办机构人员，registerEmpId 置空，且必须写备注说明。
     */
    private void applyRegisterEmployee(BizYbChronicReg entity, ChronicRegUpsertDTO dto, boolean creating) {
        String inputName = dto.getRegisterEmpName() == null ? null : dto.getRegisterEmpName().trim();
        if (inputName == null || inputName.isEmpty()) {
            entity.setRegisterEmpName(TextUtil.cut(UserUtils.getCurrentUser().getRealName(), 64));
            entity.setRegisterEmpId(UserUtils.getCurrentUser().getEmployeeId());
            return;
        }
        if (creating && !Objects.equals(inputName, UserUtils.getCurrentUser().getRealName()) && !TextUtil.hasText(dto.getRemark())) {
            throw new BusinessException("经办人不是当前登录人（外部机构代办）时，必须在备注写明原因，例如「XX市医保中心窗口张XX代办」");
        }
        entity.setRegisterEmpName(TextUtil.cut(inputName, 64));
        entity.setRegisterEmpId(Objects.equals(inputName, UserUtils.getCurrentUser().getRealName())
                ? UserUtils.getCurrentUser().getEmployeeId() : null);
    }

    /**
     * 同患者同病种同时只许一条有效备案（数据库 uk_chronic_active 兜底，这里预检成人话）。
     * 已过期（validEnd 早于今天）的行不再占位，允许续备。
     */
    private void assertNoActiveDuplicate(Long patientId, String diseaseCode, LocalDate validEndKey, Long excludeId) {
        LocalDate today = LocalDate.now();
        List<BizYbChronicReg> actives = bizYbChronicRegMapper.selectList(new LambdaQueryWrapper<BizYbChronicReg>()
                .eq(BizYbChronicReg::getPatientId, patientId)
                .eq(BizYbChronicReg::getDiseaseCode, diseaseCode)
                .eq(BizYbChronicReg::getRegStatus, YbChronicRegStatusEnum.VALID.getCode())
                .ne(excludeId != null, BizYbChronicReg::getId, excludeId)
                .and(w -> w.isNull(BizYbChronicReg::getValidEnd).or().ge(BizYbChronicReg::getValidEnd, today)));
        if (!actives.isEmpty()) {
            BizYbChronicReg hit = actives.get(0);
            throw new BusinessException("该患者在此病种下已有有效备案（单号 " + hit.getRegNo()
                    + "，待遇至 " + (hit.getValidEnd() == null ? "长期" : hit.getValidEnd())
                    + "），不能重复备案；如需变更请先注销原单");
        }
        // 唯一键含 valid_end_key，同一终止日的两条有效单会直接撞库，先给出可读提示
        BizYbChronicReg sameKey = bizYbChronicRegMapper.selectOne(new LambdaQueryWrapper<BizYbChronicReg>()
                .eq(BizYbChronicReg::getPatientId, patientId)
                .eq(BizYbChronicReg::getDiseaseCode, diseaseCode)
                .eq(BizYbChronicReg::getRegStatus, YbChronicRegStatusEnum.VALID.getCode())
                .eq(BizYbChronicReg::getValidEndKey, validEndKey)
                .ne(excludeId != null, BizYbChronicReg::getId, excludeId)
                .last("LIMIT 1"));
        if (sameKey != null) {
            throw new BusinessException("同一患者同一病种在相同待遇期限下已存在备案（单号 " + sameKey.getRegNo() + "）");
        }
    }

    private BizYbChronicCatalog requireCatalog(Long id) {
        BizYbChronicCatalog entity = id == null ? null : bizYbChronicCatalogMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException("慢特病病种目录不存在或已删除");
        }
        return entity;
    }

    private BizYbChronicReg requireReg(Long id) {
        BizYbChronicReg entity = id == null ? null : bizYbChronicRegMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException("慢特病备案不存在或已删除");
        }
        return entity;
    }

    private LambdaQueryWrapper<BizYbChronicCatalog> catalogWrapper(ChronicCatalogPageQueryDTO queryDTO) {
        return new LambdaQueryWrapper<BizYbChronicCatalog>()
                .eq(queryDTO.getDiseaseType() != null, BizYbChronicCatalog::getDiseaseType, queryDTO.getDiseaseType())
                .eq(queryDTO.getStatus() != null, BizYbChronicCatalog::getStatus, queryDTO.getStatus())
                .and(TextUtil.hasText(queryDTO.getKeyword()), w -> w
                        .like(BizYbChronicCatalog::getDiseaseCode, queryDTO.getKeyword())
                        .or().like(BizYbChronicCatalog::getDiseaseName, queryDTO.getKeyword())
                        .or().like(BizYbChronicCatalog::getIcdCode, queryDTO.getKeyword()))
                .orderByAsc(BizYbChronicCatalog::getDiseaseType)
                .orderByAsc(BizYbChronicCatalog::getDiseaseCode);
    }

    private ChronicCatalogVO toCatalogVO(BizYbChronicCatalog entity) {
        ChronicCatalogVO vo = new ChronicCatalogVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private ChronicRegListVO toRegVO(BizYbChronicReg entity, LocalDate today) {
        ChronicRegListVO vo = new ChronicRegListVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setSourceText(YbChronicApplySourceEnum.getLabel(entity.getSourceType()));
        // 医保卡号是纯展示字段，出参一律遮码；编辑回显走 getById 之外的明文入口不存在，故这里直接遮
        vo.setMedicalInsuranceNoMasked(SensitiveMaskUtil.maskCardNo(entity.getMedicalInsuranceNo()));
        boolean expired = Objects.equals(YbChronicRegStatusEnum.VALID.getCode(), entity.getRegStatus())
                && entity.getValidEnd() != null && entity.getValidEnd().isBefore(today);
        vo.setDisplayStatus(expired ? YbChronicDisplayStatusEnum.EXPIRED.getCode() : entity.getRegStatus());
        vo.setLongTerm(entity.getValidEnd() == null);
        vo.setRemainDays(entity.getValidEnd() == null ? null
                : (int) ChronoUnit.DAYS.between(today, entity.getValidEnd()));
        return vo;
    }
}
