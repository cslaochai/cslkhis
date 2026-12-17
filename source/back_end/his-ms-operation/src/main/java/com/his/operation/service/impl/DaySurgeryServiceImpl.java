package com.his.operation.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.constant.BizCodeConst;
import com.his.common.enums.CheckResultEnum;
import com.his.common.enums.DaySurgeryLeaveTypeEnum;
import com.his.common.enums.TechAuthCategoryEnum;
import com.his.common.enums.TechOverrideSourceEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.DateFormats;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.operation.dto.*;
import com.his.operation.entity.BizDaySurgeryApply;
import com.his.operation.entity.BizDaySurgeryFollow;
import com.his.operation.entity.BizDaySurgeryItem;
import com.his.common.enums.DaySurgeryStatusEnum;
import com.his.operation.mapper.BizDaySurgeryApplyMapper;
import com.his.operation.mapper.BizDaySurgeryFollowMapper;
import com.his.operation.mapper.BizDaySurgeryItemMapper;
import com.his.operation.service.DaySurgeryService;
import com.his.operation.support.OperationGenderRule;
import com.his.operation.vo.*;
import com.his.spi.service.PatientFacadeService;
import com.his.spi.vo.PatientMasterVO;
import com.his.spi.dto.TechAuthGateDTO;
import com.his.common.entity.CurrentUser;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.EmployeeTechAuthFacadeService;
import com.his.spi.service.RedisSequenceService;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 日间手术服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DaySurgeryServiceImpl extends ServiceImpl<BizDaySurgeryApplyMapper, BizDaySurgeryApply> implements DaySurgeryService {

    private final BizDaySurgeryItemMapper bizDaySurgeryItemMapper;

    private final BizDaySurgeryApplyMapper bizDaySurgeryApplyMapper;

    private final BizDaySurgeryFollowMapper bizDaySurgeryFollowMapper;

    private final PatientFacadeService patientFacadeService;

    private final RedisSequenceService redisSequenceService;

    private final EmployeeTechAuthFacadeService employeeTechAuthService;

    private final DeptScopeService deptScopeService;

    private final OperationGenderRule operationGenderRule;

    private static LocalDate parseDate(String v) {
        String s = TextUtil.trimToNull(v);
        if (s == null) {
            return null;
        }
        try {
            return LocalDate.parse(s.trim());
        } catch (Exception e) {
            throw new BusinessException("日期格式不正确，应为 yyyy-MM-dd");
        }
    }

    private static LocalDateTime parseDateTime(String v) {
        String s = TextUtil.trimToNull(v);
        if (s == null) {
            return null;
        }
        try {
            return LocalDateTime.parse(s.replace(' ', 'T'));
        } catch (Exception e) {
            throw new BusinessException("时间格式不正确，应为 yyyy-MM-dd HH:mm:ss");
        }
    }

    @Override
    public PageResult<DaySurgeryItemVO> itemListPage(DaySurgeryItemPageQueryDTO dto) {
        Page<DaySurgeryItemVO> page = new Page<>(dto.getPageNum(), dto.getPageSize());
        List<DaySurgeryItemVO> records = bizDaySurgeryItemMapper.selectItemPage(page, TextUtil.trimToNull(dto.getKeyword()),
                deptScopeService.scopedDeptIds(dto.getDeptId()), dto.getEnabledOnly());
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public List<DaySurgeryItemVO> itemSelectList(Long deptId) {
        return bizDaySurgeryItemMapper.selectEnabledList(deptScopeService.scopedDeptIds(deptId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DaySurgeryItemVO itemUpsert(DaySurgeryItemUpsertDTO dto) {
        String code = TextUtil.trimToNull(dto.getItemCode());
        BizDaySurgeryItem entity;
        boolean isNew = dto.getId() == null;
        if (isNew) {
            if (dto.getDeptId() != null) {
                deptScopeService.assertDeptAccessible(dto.getDeptId());
            }
            entity = new BizDaySurgeryItem();
            entity.setItemCode(code);
            entity.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        } else {
            entity = requireItem(dto.getId());
            if (TextUtil.hasText(code) && !Objects.equals(code, entity.getItemCode())) {
                if (bizDaySurgeryItemMapper.countByCode(code, entity.getId()) > 0) {
                    throw new BusinessException("术式编码已存在：" + code);
                }
                entity.setItemCode(code);
            }
            if (dto.getStatus() != null) {
                entity.setStatus(dto.getStatus());
            }
        }
        entity.setItemName(dto.getItemName().trim());
        entity.setDeptId(dto.getDeptId());
        entity.setDeptName(dto.getDeptId() == null ? null : bizDaySurgeryItemMapper.selectDeptName(dto.getDeptId()));
        // maxStayHours 不填按 48：0 会让每一床都判超期，绝不能静默落到 0
        Integer hours = dto.getMaxStayHours() == null || dto.getMaxStayHours() <= 0 ? 48 : dto.getMaxStayHours();
        entity.setMaxStayHours(hours);
        entity.setAnesthesiaType(dto.getAnesthesiaType());
        entity.setStandardFee(dto.getStandardFee());
        entity.setOperationLevel(dto.getOperationLevel());
        entity.setRemark(TextUtil.cut(dto.getRemark(), 512));
        if (isNew) {
            if (bizDaySurgeryItemMapper.countByCode(code, 0L) > 0) {
                throw new BusinessException("术式编码已存在：" + code);
            }
            bizDaySurgeryItemMapper.insert(entity);
        } else {
            bizDaySurgeryItemMapper.updateById(entity);
        }
        return requireItemVo(entity.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DaySurgeryItemVO itemUpdateStatus(Long id, Integer status) {
        BizDaySurgeryItem entity = requireItem(id);
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException("状态取值不合法");
        }
        entity.setStatus(status);
        bizDaySurgeryItemMapper.updateById(entity);
        return requireItemVo(entity.getId());
    }

    @Override
    public PageResult<DaySurgeryApplyVO> listPage(DaySurgeryPageQueryDTO dto) {
        Page<DaySurgeryApplyVO> page = new Page<>(dto.getPageNum(), dto.getPageSize());
        List<DaySurgeryApplyVO> records = bizDaySurgeryApplyMapper.selectApplyPage(page, TextUtil.trimToNull(dto.getKeyword()),
                dto.getStatus(), dto.getItemId(), deptScopeService.scopedDeptIds(dto.getDeptId()), dto.getOpenOnly(), dto.getOverdueOnly(),
                TextUtil.trimToNull(dto.getDateFrom()), TextUtil.trimToNull(dto.getDateTo()));
        records.forEach(this::decorate);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public DaySurgeryApplyVO getDetailById(Long id) {
        DaySurgeryApplyVO vo = requireApplyVo(id);
        vo.setFollows(bizDaySurgeryFollowMapper.selectByApplyId(id));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DaySurgeryApplyVO applyUpsert(DaySurgeryApplyUpsertDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizDaySurgeryItem item = requireItem(dto.getItemId());
        if (!Objects.equals(item.getStatus(), 1)) {
            throw new BusinessException("术式「" + item.getItemName() + "」已停用，不可新预约日间手术");
        }
        PatientMasterVO patient = requirePatient(dto.getPatientId());
        // 性别—术式矛盾兜底：与手术申请同一套规则，男性专属术式不挂女性患者，反之亦然
        String dayGenderConflict = operationGenderRule.conflictWord(patient.getGender(), item.getItemName());
        if (dayGenderConflict != null) {
            throw new BusinessException(operationGenderRule.conflictMessage(
                    patient.getGender(), item.getItemName(), dayGenderConflict));
        }
        BizDaySurgeryApply entity;
        boolean isNew = dto.getId() == null;
        if (isNew) {
            entity = new BizDaySurgeryApply();
            entity.setApplyNo(nextApplyNo());
            entity.setStatus(DaySurgeryStatusEnum.WAIT_EVAL.getCode());
            entity.setFollowCount(0);
        } else {
            entity = requireApply(dto.getId());
            if (!Objects.equals(entity.getStatus(), DaySurgeryStatusEnum.WAIT_EVAL.getCode())) {
                throw new BusinessException("仅「待评估」的登记单允许修改（当前：" + statusName(entity.getStatus()) + "）");
            }
        }
        entity.setItemId(item.getId());
        entity.setItemCode(item.getItemCode());
        entity.setItemName(item.getItemName());
        entity.setMaxStayHours(item.getMaxStayHours() == null ? 48 : item.getMaxStayHours());
        entity.setPatientId(patient.getId());
        entity.setPatientNo(patient.getPatientNo());
        entity.setPatientName(patient.getPatientName());
        entity.setDeptId(dto.getDeptId());
        entity.setDeptName(dto.getDeptId() == null ? null : bizDaySurgeryApplyMapper.selectDeptName(dto.getDeptId()));
        entity.setDoctorId(dto.getDoctorId());
        entity.setDoctorName(operatorUser.getRealName());
        entity.setPlanSurgeryDate(parseDate(dto.getPlanSurgeryDate()));
        entity.setRemark(TextUtil.cut(dto.getRemark(), 512));
        // G21 手术分级授权：日间手术全是择期，术者没有该类别授权或级别不够 → 直接拒单，不留越权通道
        gateTechAuth(item, entity);
        if (isNew) {
            bizDaySurgeryApplyMapper.insert(entity);
        } else {
            // 守卫下沉到 WHERE：并发下登记单已被评估推进时更新命中 0 行，兜底抛错（与上方「仅待评估可修改」校验同义）
            int rows = bizDaySurgeryApplyMapper.update(entity, new LambdaUpdateWrapper<BizDaySurgeryApply>()
                    .eq(BizDaySurgeryApply::getId, entity.getId())
                    .eq(BizDaySurgeryApply::getStatus, DaySurgeryStatusEnum.WAIT_EVAL.getCode()));
            if (rows == 0) {
                throw new BusinessException("登记单已不在「待评估」状态，不允许再修改，请刷新后重试");
            }
        }
        return requireApplyVo(entity.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DaySurgeryApplyVO evaluate(DaySurgeryEvalDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizDaySurgeryApply entity = requireApply(dto.getId());
        if (!Objects.equals(entity.getStatus(), DaySurgeryStatusEnum.WAIT_EVAL.getCode())) {
            throw new BusinessException("仅「待评估」的登记单可做术前评估（当前：" + statusName(entity.getStatus()) + "）");
        }
        Integer result = dto.getEvalResult();
        if (!Objects.equals(result, CheckResultEnum.PASS.getCode()) && !Objects.equals(result, CheckResultEnum.FAIL.getCode())) {
            throw new BusinessException("评估结论取值不合法");
        }
        entity.setEvalResult(result);
        entity.setEvalBy(operatorUser.getRealName());
        entity.setEvalTime(TimeUtil.nowSeconds());
        entity.setEvalRemark(TextUtil.cut(dto.getEvalRemark(), 500));
        // 不通过仍留在「待评估」可重评；通过才推进到「评估通过」（安排手术的前置条件）
        entity.setStatus(Objects.equals(result, CheckResultEnum.PASS.getCode())
                ? DaySurgeryStatusEnum.EVAL_PASSED.getCode() : DaySurgeryStatusEnum.WAIT_EVAL.getCode());
        // 守卫下沉到 WHERE：并发下登记单已被他人评估时更新命中 0 行，兜底抛错（与上方「仅待评估可评估」校验同义）
        int rows = bizDaySurgeryApplyMapper.update(entity, new LambdaUpdateWrapper<BizDaySurgeryApply>()
                .eq(BizDaySurgeryApply::getId, entity.getId())
                .eq(BizDaySurgeryApply::getStatus, DaySurgeryStatusEnum.WAIT_EVAL.getCode()));
        if (rows == 0) {
            throw new BusinessException("仅「待评估」的登记单可做术前评估，状态已被并发变更，请刷新后重试");
        }
        return requireApplyVo(entity.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DaySurgeryApplyVO arrange(DaySurgeryArrangeDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizDaySurgeryApply entity = requireApply(dto.getId());
        if (!Objects.equals(entity.getStatus(), DaySurgeryStatusEnum.EVAL_PASSED.getCode())) {
            if (Objects.equals(entity.getStatus(), DaySurgeryStatusEnum.WAIT_EVAL.getCode())) {
                throw new BusinessException("术前评估未通过或尚未评估，不得安排日间手术");
            }
            throw new BusinessException("仅「评估通过」的登记单可安排（当前：" + statusName(entity.getStatus()) + "）");
        }
        entity.setStatus(DaySurgeryStatusEnum.ARRANGED.getCode());
        entity.setSurgeryTime(parseDateTime(dto.getSurgeryTime()));
        entity.setOperatingRoom(TextUtil.cut(dto.getOperatingRoom(), 64));
        entity.setSeqNo(dto.getSeqNo());
        entity.setAnesthesiaType(dto.getAnesthesiaType());
        entity.setSurgeon(TextUtil.cut(dto.getSurgeon(), 64));
        entity.setArrangeBy(operatorUser.getRealName());
        entity.setArrangeTime(TimeUtil.nowSeconds());
        // 守卫下沉到 WHERE：并发下登记单状态被变更时更新命中 0 行，兜底抛错（与上方「仅评估通过可安排」校验同义）
        int rows = bizDaySurgeryApplyMapper.update(entity, new LambdaUpdateWrapper<BizDaySurgeryApply>()
                .eq(BizDaySurgeryApply::getId, entity.getId())
                .eq(BizDaySurgeryApply::getStatus, DaySurgeryStatusEnum.EVAL_PASSED.getCode()));
        if (rows == 0) {
            throw new BusinessException("仅「评估通过」的登记单可安排，状态已被并发变更，请刷新后重试");
        }
        return requireApplyVo(entity.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DaySurgeryApplyVO finishSurgery(DaySurgeryFinishDTO dto) {
        BizDaySurgeryApply entity = requireApply(dto.getId());
        if (!Objects.equals(entity.getStatus(), DaySurgeryStatusEnum.ARRANGED.getCode())) {
            throw new BusinessException("仅「已安排」的登记单可登记完成（当前：" + statusName(entity.getStatus()) + "）");
        }
        entity.setStatus(DaySurgeryStatusEnum.OBSERVING.getCode());
        entity.setSurgeryEndTime(dto.getSurgeryEndTime() == null ? TimeUtil.nowSeconds() : parseDateTime(dto.getSurgeryEndTime()));
        // 守卫下沉到 WHERE：并发下登记单已被登记完成时更新命中 0 行，兜底抛错（与上方「仅已安排可登记完成」校验同义）
        int rows = bizDaySurgeryApplyMapper.update(entity, new LambdaUpdateWrapper<BizDaySurgeryApply>()
                .eq(BizDaySurgeryApply::getId, entity.getId())
                .eq(BizDaySurgeryApply::getStatus, DaySurgeryStatusEnum.ARRANGED.getCode()));
        if (rows == 0) {
            throw new BusinessException("仅「已安排」的登记单可登记完成，状态已被并发变更，请刷新后重试");
        }
        return requireApplyVo(entity.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DaySurgeryApplyVO discharge(DaySurgeryDischargeDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizDaySurgeryApply entity = requireApply(dto.getId());
        if (!Objects.equals(entity.getStatus(), DaySurgeryStatusEnum.OBSERVING.getCode())) {
            throw new BusinessException("仅「术后观察」的登记单可登记离院（当前：" + statusName(entity.getStatus()) + "）");
        }
        Integer leaveType = dto.getLeaveType();
        if (!Objects.equals(leaveType, DaySurgeryLeaveTypeEnum.NORMAL.getCode())
                && !Objects.equals(leaveType, DaySurgeryLeaveTypeEnum.READMIT.getCode())) {
            throw new BusinessException("离院方式取值不合法");
        }
        entity.setStatus(DaySurgeryStatusEnum.DISCHARGED.getCode());
        entity.setLeaveType(leaveType);
        entity.setDischargeTime(dto.getDischargeTime() == null ? TimeUtil.nowSeconds() : parseDateTime(dto.getDischargeTime()));
        entity.setDischargeBy(operatorUser.getRealName());
        entity.setDischargeRemark(TextUtil.cut(dto.getDischargeRemark(), 500));
        // 守卫下沉到 WHERE：并发下登记单已被离院/转院推进时更新命中 0 行，兜底抛错（与上方「仅术后观察可离院」校验同义）
        int rows = bizDaySurgeryApplyMapper.update(entity, new LambdaUpdateWrapper<BizDaySurgeryApply>()
                .eq(BizDaySurgeryApply::getId, entity.getId())
                .eq(BizDaySurgeryApply::getStatus, DaySurgeryStatusEnum.OBSERVING.getCode()));
        if (rows == 0) {
            throw new BusinessException("仅「术后观察」的登记单可登记离院，状态已被并发变更，请刷新后重试");
        }
        return requireApplyVo(entity.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DaySurgeryApplyVO transferToIpd(DaySurgeryTransferDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizDaySurgeryApply entity = requireApply(dto.getId());
        if (!Objects.equals(entity.getStatus(), DaySurgeryStatusEnum.OBSERVING.getCode())) {
            throw new BusinessException("仅「术后观察」的登记单可转住院（当前：" + statusName(entity.getStatus()) + "）");
        }
        if (bizDaySurgeryApplyMapper.countAdmission(dto.getTransferAdmissionId()) == 0) {
            throw new BusinessException("转住院的住院记录不存在或已删除");
        }
        entity.setStatus(DaySurgeryStatusEnum.TRANSFERRED.getCode());
        entity.setLeaveType(DaySurgeryLeaveTypeEnum.TRANSFER.getCode());
        entity.setTransferAdmissionId(dto.getTransferAdmissionId());
        entity.setTransferRemark(TextUtil.cut(dto.getTransferRemark(), 500));
        entity.setDischargeTime(TimeUtil.nowSeconds());
        entity.setDischargeBy(operatorUser.getRealName());
        // 守卫下沉到 WHERE：并发下登记单已进入终态时更新命中 0 行，兜底抛错（与上方「终态不可取消」校验同义）
        int rows = bizDaySurgeryApplyMapper.update(entity, new LambdaUpdateWrapper<BizDaySurgeryApply>()
                .eq(BizDaySurgeryApply::getId, entity.getId())
                .notIn(BizDaySurgeryApply::getStatus,
                        DaySurgeryStatusEnum.DISCHARGED.getCode(),
                        DaySurgeryStatusEnum.CANCELED.getCode(),
                        DaySurgeryStatusEnum.TRANSFERRED.getCode()));
        if (rows == 0) {
            throw new BusinessException("已出院/已取消/已转住院的登记单不可再取消，状态已被并发变更，请刷新后重试");
        }
        return requireApplyVo(entity.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DaySurgeryApplyVO cancel(DaySurgeryActionDTO surgeryActionDTO) {
        BizDaySurgeryApply entity = requireApply(surgeryActionDTO.getId());
        if (isTerminal(entity.getStatus())) {
            throw new BusinessException("已出院/已取消/已转住院的登记单不可再取消");
        }
        String reason = TextUtil.trimToNull(surgeryActionDTO.getContent());
        entity.setStatus(DaySurgeryStatusEnum.CANCELED.getCode());
        entity.setCancelReason(TextUtil.cut(reason, 500));
        bizDaySurgeryApplyMapper.updateById(entity);
        return requireApplyVo(entity.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DaySurgeryApplyVO follow(DaySurgeryFollowDTO surgeryFollowDTO) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizDaySurgeryApply entity = requireApply(surgeryFollowDTO.getId());
        Integer st = entity.getStatus();
        if (!Objects.equals(st, DaySurgeryStatusEnum.DISCHARGED.getCode())
                && !Objects.equals(st, DaySurgeryStatusEnum.TRANSFERRED.getCode())) {
            throw new BusinessException("仅「已出院 / 已转住院」的登记单可登记随访（当前：" + statusName(st) + "）");
        }
        BizDaySurgeryFollow follow = new BizDaySurgeryFollow();
        follow.setApplyId(entity.getId());
        follow.setFollowType(surgeryFollowDTO.getFollowType());
        follow.setResult(surgeryFollowDTO.getResult());
        follow.setContent(TextUtil.cut(surgeryFollowDTO.getContent(), 500));
        follow.setOperatorId(operatorUser.getEmployeeId());
        follow.setOperator(operatorUser.getRealName());
        follow.setFollowTime(TimeUtil.nowSeconds());
        follow.setDelFlag(0);
        bizDaySurgeryFollowMapper.insert(follow);
        entity.setFollowCount(bizDaySurgeryFollowMapper.countByApplyId(entity.getId()));
        bizDaySurgeryApplyMapper.updateById(entity);
        return requireApplyVo(entity.getId());
    }

    @Override
    public boolean deleteById(Long id) {
        BizDaySurgeryApply entity = requireApply(id);
        if (!Objects.equals(entity.getStatus(), DaySurgeryStatusEnum.WAIT_EVAL.getCode())) {
            throw new BusinessException("仅「待评估」的登记单可删除");
        }
        if (bizDaySurgeryFollowMapper.countByApplyId(id) > 0) {
            throw new BusinessException("已有随访记录，不允许删除");
        }
        return bizDaySurgeryApplyMapper.deleteById(id) > 0;
    }

    @Override
    public DaySurgeryStatVO stat() {
        List<Long> deptIds = deptScopeService.scopedDeptIds(null);
        DaySurgeryStatVO vo = new DaySurgeryStatVO();
        long w = 0, e = 0, a = 0, o = 0, d = 0, c = 0, t = 0;
        for (DaySurgeryStatusCountVO row : bizDaySurgeryApplyMapper.countByStatus(deptIds)) {
            long cnt = row.getCnt() == null ? 0L : row.getCnt();
            switch (row.getStatus() == null ? 0 : row.getStatus()) {
                case 1 -> w = cnt;
                case 2 -> e = cnt;
                case 3 -> a = cnt;
                case 4 -> o = cnt;
                case 5 -> d = cnt;
                case 6 -> c = cnt;
                case 7 -> t = cnt;
                default -> {
                }
            }
        }
        vo.setWaitEvalCount(w);
        vo.setEvalPassedCount(e);
        vo.setArrangedCount(a);
        vo.setObservingCount(o);
        vo.setDischargedCount(d);
        vo.setCanceledCount(c);
        vo.setTransferredCount(t);
        vo.setTotal(w + e + a + o + d + c + t);
        vo.setOverdueCount(bizDaySurgeryApplyMapper.countOverdue(deptIds));
        vo.setFollowOverdueCount(bizDaySurgeryApplyMapper.countFollowOverdue(deptIds));
        vo.setReadmitCount(bizDaySurgeryApplyMapper.countReadmit(deptIds));
        BigDecimal rate = bizDaySurgeryApplyMapper.onTimeLeaveRate(deptIds);
        vo.setOnTimeLeaveRate(rate == null ? BigDecimal.ZERO : rate);

        List<DaySurgeryItemCountVO> top = new ArrayList<>();
        for (DaySurgeryItemTopRowVO row : bizDaySurgeryApplyMapper.countByItemTop(deptIds)) {
            DaySurgeryItemCountVO item = new DaySurgeryItemCountVO();
            item.setItemId(row.getItemId());
            item.setName(row.getItemName());
            item.setCount(row.getCnt());
            top.add(item);
        }
        vo.setByItemTop(top);
        return vo;
    }

    /**
     * 超期 / 随访时限 / 按钮可用性一律服务端派生，不落库
     */
    private void decorate(DaySurgeryApplyVO vo) {
        Integer st = vo.getStatus();
        boolean waitEval = Objects.equals(st, DaySurgeryStatusEnum.WAIT_EVAL.getCode());
        boolean evalPassed = Objects.equals(st, DaySurgeryStatusEnum.EVAL_PASSED.getCode());
        boolean arranged = Objects.equals(st, DaySurgeryStatusEnum.ARRANGED.getCode());
        boolean observing = Objects.equals(st, DaySurgeryStatusEnum.OBSERVING.getCode());
        boolean left = Objects.equals(st, DaySurgeryStatusEnum.DISCHARGED.getCode())
                || Objects.equals(st, DaySurgeryStatusEnum.TRANSFERRED.getCode());
        boolean terminal = left || Objects.equals(st, DaySurgeryStatusEnum.CANCELED.getCode());

        boolean overdue = observing && vo.getSurgeryEndTime() != null
                && ChronoUnit.HOURS.between(vo.getSurgeryEndTime(), LocalDateTime.now())
                > (vo.getMaxStayHours() == null ? 48 : vo.getMaxStayHours());
        vo.setOverdue(overdue);

        if (left && vo.getDischargeTime() != null) {
            LocalDateTime due = vo.getDischargeTime().plusHours(BizDaySurgeryApply.FOLLOW_DUE_HOURS);
            vo.setFollowDue(due);
            int fc = vo.getFollowCount() == null ? 0 : vo.getFollowCount();
            vo.setFollowOverdue(fc == 0 && LocalDateTime.now().isAfter(due));
        } else {
            vo.setFollowOverdue(false);
        }

        vo.setCanEdit(waitEval);
        vo.setCanEvaluate(waitEval);
        vo.setCanArrange(evalPassed);
        vo.setCanFinish(arranged);
        vo.setCanDischarge(observing);
        vo.setCanTransfer(observing);
        vo.setCanFollow(left);
        vo.setCanCancel(!terminal);
        vo.setCanDelete(waitEval);
    }

    /**
     * G21 手术分级授权闸门：术者须在计划手术当天持有「手术」类授权，且级别覆盖目录上登记的分级。
     * <p>要求级别取自术式目录（{@code operation_level}）而不是写死 1 级 —— 日间手术里
     * 白内障、腹腔镜胆囊是三级术式，用二、一级授权的人不该能预约它们。
     * 无急诊通道：日间手术本身就是把「择期」写进名字里的门诊化手术。
     */
    private void gateTechAuth(BizDaySurgeryItem item, BizDaySurgeryApply entity) {
        if (entity.getDoctorId() == null) {
            throw new BusinessException("请先指定手术医师——日间手术须按术者的技术授权准入");
        }
        TechAuthGateDTO gate = new TechAuthGateDTO();
        gate.setEmployeeId(entity.getDoctorId());
        gate.setAuthCategory(TechAuthCategoryEnum.SURGERY.getCode());
        gate.setRequiredLevel(item.getOperationLevel());
        gate.setItemCode(item.getItemCode());
        gate.setOperateDate(entity.getPlanSurgeryDate());
        gate.setSourceType(TechOverrideSourceEnum.DAY_SURGERY.getCode());
        gate.setSourceId(entity.getId());
        gate.setSourceNo(entity.getApplyNo());
        try {
            employeeTechAuthService.gate(gate);
        } catch (BusinessException e) {
            throw new BusinessException("术式「" + item.getItemName() + "」" + e.getMessage());
        }
    }

    private BizDaySurgeryItem requireItem(Long id) {
        BizDaySurgeryItem item = bizDaySurgeryItemMapper.selectById(id);
        if (item == null || !Objects.equals(item.getDelFlag(), 0)) {
            throw new BusinessException("日间手术准入术式不存在或已删除");
        }
        if (item.getDeptId() != null) {
            deptScopeService.assertDeptAccessible(item.getDeptId());
        }
        return item;
    }

    private DaySurgeryItemVO requireItemVo(Long id) {
        DaySurgeryItemVO vo = bizDaySurgeryItemMapper.selectItemById(id);
        if (vo == null) {
            throw new BusinessException("日间手术准入术式不存在或已删除");
        }
        if (vo.getDeptId() != null) {
            deptScopeService.assertDeptAccessible(vo.getDeptId());
        }
        return vo;
    }

    private DaySurgeryApplyVO requireApplyVo(Long id) {
        DaySurgeryApplyVO vo = bizDaySurgeryApplyMapper.selectApplyById(id);
        if (vo == null) {
            throw new BusinessException("日间手术登记单不存在或已删除");
        }
        if (vo.getDeptId() != null) {
            deptScopeService.assertDeptAccessible(vo.getDeptId());
        }
        decorate(vo);
        return vo;
    }

    private BizDaySurgeryApply requireApply(Long id) {
        BizDaySurgeryApply entity = bizDaySurgeryApplyMapper.selectById(id);
        if (entity == null || !Objects.equals(entity.getDelFlag(), 0)) {
            throw new BusinessException("日间手术登记单不存在或已删除");
        }
        if (entity.getDeptId() != null) {
            deptScopeService.assertDeptAccessible(entity.getDeptId());
        }
        return entity;
    }

    private PatientMasterVO requirePatient(Long patientId) {
        PatientMasterVO patient = patientFacadeService.getPatient(patientId);
        if (patient == null || !Objects.equals(patient.getDelFlag(), 0)) {
            throw new BusinessException("患者不存在或已删除");
        }
        return patient;
    }

    private boolean isTerminal(Integer status) {
        return DaySurgeryStatusEnum.isTerminal(status);
    }

    private String statusName(Integer status) {
        return DaySurgeryStatusEnum.getLabelOrUnknown(status);
    }

    /**
     * 当日登记号：Redis 递增与库内当日最大号取大者，避免 Redis 键过期/重建后从 0001 重发撞唯一键。
     * 单进程部署，synchronized 足够保证同 JVM 并发不重号。
     */
    private synchronized String nextApplyNo() {
        String prefix = BizCodeConst.DAY_SURGERY_NO_PREFIX + LocalDate.now().format(DateFormats.COMPACT_DATE);
        long dbNext = 1L;
        String max = bizDaySurgeryApplyMapper.selectMaxApplyNo(prefix);
        if (max != null && max.length() > prefix.length()) {
            try {
                dbNext = Long.parseLong(max.substring(prefix.length())) + 1;
            } catch (NumberFormatException ignore) {
                dbNext = 1L;
            }
        }
        long redisNext = redisSequenceService.next("DAY_SURGERY");
        return prefix + String.format("%04d", Math.max(dbNext, redisNext));
    }
}
