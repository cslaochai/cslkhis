package com.his.charge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.charge.constant.ChargeFlowConst;
import com.his.charge.dto.ArrearsDisposalPageQueryDTO;
import com.his.charge.dto.ArrearsDisposalUpsertDTO;
import com.his.charge.entity.BizArrearsDisposal;
import com.his.charge.mapper.BizArrearsDisposalMapper;
import com.his.charge.service.ArrearsDisposalService;
import com.his.charge.service.InpatientAccountService;
import com.his.charge.support.ArrearsBoardCache;
import com.his.charge.vo.ArrearsDisposalVO;
import com.his.common.base.PageResult;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.AdmitStatusEnum;
import com.his.common.enums.ArrearsDisposalStatusEnum;
import com.his.common.enums.ArrearsDisposalTypeEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.NumUtil;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.spi.dto.FlowStartRequestDTO;
import com.his.spi.service.FlowFacadeService;
import com.his.spi.service.GreenChannelFacadeService;
import com.his.spi.service.InpatientFacadeService;
import com.his.spi.service.PatientFacadeService;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.vo.AdmissionVO;
import com.his.spi.vo.PatientBriefVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * 欠费处置服务实现。
 *
 * <p>依赖方向刻意单向：本类读 {@link InpatientAccountService}（取欠费额），
 * 而 {@code InpatientAccountServiceImpl} 只读本模块的 {@code BizArrearsDisposalMapper} 求核销合计，
 * 不注入本类 —— 否则两者成环，应用起不来。
 *
 * <p>核准金额不采信前端：一律按当前欠费口径重算，超过欠费额直接拒，
 * 避免「把 3 万欠费申请核销 30 万」这种账。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ArrearsDisposalServiceImpl extends ServiceImpl<BizArrearsDisposalMapper, BizArrearsDisposal>
        implements ArrearsDisposalService {

    /** cancel_reason 列宽 */
    private static final int W_CANCEL_REASON = 200;
    /** reason 列宽 */
    private static final int W_REASON = 500;
    /** audit_opinion 列宽 */
    private static final int W_AUDIT_OPINION = 500;
    private static final int AMOUNT_SCALE = 2;

    private final InpatientFacadeService inpatientFacadeService;
    private final PatientFacadeService patientFacadeService;
    private final InpatientAccountService inpatientAccountService;
    private final GreenChannelFacadeService greenChannelFacadeService;
    private final RedisSequenceService redisSequenceService;
    private final FlowFacadeService flowFacadeService;
    private final ArrearsBoardCache arrearsBoardCache;

    @Override
    public PageResult<ArrearsDisposalVO> listPage(ArrearsDisposalPageQueryDTO query) {
        String keyword = TextUtil.hasText(query.getKeyword()) ? query.getKeyword().trim() : null;
        LambdaQueryWrapper<BizArrearsDisposal> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(query.getApplyStatus() != null, BizArrearsDisposal::getApplyStatus, query.getApplyStatus())
                .and(keyword != null, w -> w.like(BizArrearsDisposal::getPatientName, keyword)
                        .or().like(BizArrearsDisposal::getPatientNo, keyword)
                        .or().like(BizArrearsDisposal::getAdmissionNo, keyword)
                        .or().like(BizArrearsDisposal::getDisposalNo, keyword))
                .orderByDesc(BizArrearsDisposal::getApplyTime)
                .orderByDesc(BizArrearsDisposal::getId);
        Page<BizArrearsDisposal> page = page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(),
                page.getRecords().stream().map(this::toVO).toList());
    }

    @Override
    public ArrearsDisposalVO getDetailById(Long id) {
        return toVO(requireDisposal(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ArrearsDisposalVO create(ArrearsDisposalUpsertDTO dto) {
        CurrentUser operator = UserUtils.getCurrentUser();
        if (operator == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        AdmissionVO admission = inpatientFacadeService.getAdmission(dto.getAdmissionId());
        if (admission == null) {
            throw new BusinessException("入院记录不存在");
        }
        // 业务规则：处置发生在在院期间（出院欠费走病案核销，不在本页受理）
        if (admission.getAdmitStatus() == null
                || admission.getAdmitStatus() != AdmitStatusEnum.IN_HOSPITAL.getCode()) {
            throw new BusinessException("该患者已出院，出院欠费请在出院结算环节处理");
        }
        // 一入院一条在途申请：两条同时在途会出现「两个科同时申请、财务科两次核销」
        long inflight = count(new LambdaQueryWrapper<BizArrearsDisposal>()
                .eq(BizArrearsDisposal::getAdmissionId, dto.getAdmissionId())
                .in(BizArrearsDisposal::getApplyStatus,
                        ArrearsDisposalStatusEnum.PENDING_AUDIT.getCode(),
                        ArrearsDisposalStatusEnum.PENDING_WRITE_OFF.getCode()));
        if (inflight > 0) {
            throw new BusinessException("该患者已有在途的处置申请（待审批 / 待核销），请勿重复发起");
        }

        // 金额口径以服务端为准：欠费额已扣过既有核销额，申请额不许超过当前欠费
        BigDecimal arrears = NumUtil.scale(
                NumUtil.orZero(inpatientAccountService.arrearsView(dto.getAdmissionId()).arrearsAmount()), AMOUNT_SCALE);
        BigDecimal applyAmount = NumUtil.scale(dto.getApplyAmount(), AMOUNT_SCALE);
        if (arrears.signum() <= 0) {
            throw new BusinessException("该患者当前没有欠费，无需处置");
        }
        if (applyAmount.compareTo(arrears) > 0) {
            throw new BusinessException("申请金额不能超过当前欠费 " + arrears.toPlainString() + " 元");
        }

        PatientBriefVO patient = patientFacadeService.findPatient(admission.getPatientId());
        BizArrearsDisposal entity = new BizArrearsDisposal();
        entity.setDisposalNo(redisSequenceService.generateArrearsDisposalNo());
        entity.setAdmissionId(admission.getAdmissionId());
        entity.setAdmissionNo(admission.getAdmissionNo());
        entity.setPatientId(admission.getPatientId());
        entity.setPatientNo(patient != null ? patient.getPatientNo() : null);
        entity.setPatientName(patient != null ? patient.getPatientName() : null);
        entity.setDeptName(baseMapper.selectDeptName(admission.getDeptId()));
        // 绿色通道快照：审批人一眼能看出这是胸痛/卒中/创伤，据此判断处置合理性
        entity.setGreenChannel(greenChannelFacadeService.greenChannelOf(admission.getAdmissionId()));
        entity.setArrearsAmount(arrears);
        entity.setApplyAmount(applyAmount);
        entity.setDisposalType(dto.getDisposalType());
        entity.setReason(TextUtil.cut(dto.getReason().trim(), W_REASON));
        entity.setApplyStatus(ArrearsDisposalStatusEnum.PENDING_AUDIT.getCode());
        entity.setApplyBy(operator.getRealName());
        entity.setApplyTime(LocalDateTime.now());
        save(entity);
        submitApprovalFlow(entity);
        return toVO(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean writeOff(Long id) {
        CurrentUser operator = UserUtils.getCurrentUser();
        if (operator == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizArrearsDisposal disposal = requireDisposal(id);
        if (!ArrearsDisposalStatusEnum.PENDING_WRITE_OFF.getCode().equals(disposal.getApplyStatus())) {
            throw new BusinessException("只有「待核销」的申请才能核销，当前状态："
                    + ArrearsDisposalStatusEnum.getLabel(disposal.getApplyStatus()));
        }
        int rows = baseMapper.markWriteOff(id, operator.getRealName());
        if (rows == 0) {
            throw new BusinessException("申请状态已变化，请刷新后重试");
        }
        log.info("[欠费处置] 核销落账：申请={} 入院={} 金额={} 方式={} 核销人={}",
                disposal.getDisposalNo(), disposal.getAdmissionId(), disposal.getApplyAmount(),
                ArrearsDisposalTypeEnum.getLabel(disposal.getDisposalType()), operator.getRealName());
        // 核销直接改欠费额：榜单缓存必须立刻失效，否则收费员一分钟内还看到核销前的欠费
        arrearsBoardCache.evict();
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean discard(Long id, String reason) {
        CurrentUser operator = UserUtils.getCurrentUser();
        if (operator == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizArrearsDisposal disposal = requireDisposal(id);
        if (!ArrearsDisposalStatusEnum.isInflight(disposal.getApplyStatus())) {
            throw new BusinessException("只有「待审批 / 待核销」的申请才能作废，当前状态："
                    + ArrearsDisposalStatusEnum.getLabel(disposal.getApplyStatus()));
        }
        // C 类保留：入参是拆开的 String 原因，Bean Validation 不经过这一层
        if (!TextUtil.hasText(reason)) {
            throw new BusinessException("请填写作废原因");
        }
        int rows = baseMapper.markDiscard(id, operator.getRealName(),
                TextUtil.cut(reason.trim(), W_CANCEL_REASON));
        if (rows == 0) {
            throw new BusinessException("申请状态已变化，请刷新后重试");
        }
        // 单据作废了，审批还挂在待办里就是第二条卡点：顺手终止在跑的实例
        flowFacadeService.cancelRunning(ChargeFlowConst.ARREARS_DISPOSAL, String.valueOf(id), "申请人作废欠费处置申请");
        return true;
    }

    /**
     * 提交审批：医务科核临床合理性 → 财务科核金额，两级都在统一待办处理。
     */
    private void submitApprovalFlow(BizArrearsDisposal disposal) {
        CurrentUser user = UserUtils.getCurrentUser();
        FlowStartRequestDTO request = new FlowStartRequestDTO();
        request.setFlowCode(ChargeFlowConst.ARREARS_DISPOSAL);
        request.setBizType(ChargeFlowConst.ARREARS_DISPOSAL);
        request.setBusinessId(String.valueOf(disposal.getId()));
        // 金额与方式进流程变量：将来要按金额分档加院领导时，改 sys_flow_skip 即可，不必改代码
        request.setVariableJson("{\"applyAmount\":" + NumUtil.orZero(disposal.getApplyAmount()).toPlainString()
                + ",\"disposalType\":" + disposal.getDisposalType() + "}");
        request.setStartedByUserId(user.getEmployeeId() != null ? user.getEmployeeId() : user.getUserId());
        request.setStartedByName(user.getRealName());
        flowFacadeService.startForBusiness(request);
    }

    private BizArrearsDisposal requireDisposal(Long id) {
        BizArrearsDisposal disposal = getById(id);
        if (disposal == null) {
            throw new BusinessException("处置申请不存在");
        }
        return disposal;
    }

    private ArrearsDisposalVO toVO(BizArrearsDisposal entity) {
        ArrearsDisposalVO vo = new ArrearsDisposalVO();
        vo.setId(entity.getId());
        vo.setDisposalNo(entity.getDisposalNo());
        vo.setAdmissionId(entity.getAdmissionId());
        vo.setAdmissionNo(entity.getAdmissionNo());
        vo.setPatientId(entity.getPatientId());
        vo.setPatientNo(entity.getPatientNo());
        vo.setPatientName(entity.getPatientName());
        vo.setDeptName(entity.getDeptName());
        vo.setGreenChannel(entity.getGreenChannel());
        vo.setArrearsAmount(entity.getArrearsAmount());
        vo.setApplyAmount(entity.getApplyAmount());
        vo.setDisposalType(entity.getDisposalType());
        vo.setDisposalTypeText(ArrearsDisposalTypeEnum.getLabel(entity.getDisposalType()));
        vo.setReason(entity.getReason());
        vo.setApplyStatus(entity.getApplyStatus());
        vo.setApplyStatusText(ArrearsDisposalStatusEnum.getLabel(entity.getApplyStatus()));
        vo.setApplyBy(entity.getApplyBy());
        vo.setApplyTime(entity.getApplyTime());
        vo.setAuditBy(entity.getAuditBy());
        vo.setAuditTime(entity.getAuditTime());
        vo.setAuditOpinion(entity.getAuditOpinion());
        vo.setWriteOffBy(entity.getWriteOffBy());
        vo.setWriteOffTime(entity.getWriteOffTime());
        vo.setCancelBy(entity.getCancelBy());
        vo.setCancelTime(entity.getCancelTime());
        vo.setCancelReason(entity.getCancelReason());
        return vo;
    }
}
