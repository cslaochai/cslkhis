package com.his.inpatient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.his.common.constant.DoctorRoleConst;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.DischargeCertStatusEnum;
import com.his.common.enums.DischargeCertTypeEnum;
import com.his.common.enums.PrintBizTypeEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.inpatient.dto.DischargeCertificateIssueDTO;
import com.his.inpatient.dto.DischargeCertificatePageQueryDTO;
import com.his.inpatient.dto.DischargeCertificatePrintDTO;
import com.his.inpatient.dto.DischargeCertificateVoidDTO;
import com.his.inpatient.entity.BizDischargeCertificate;
import com.his.inpatient.mapper.BizDischargeCertificateMapper;
import com.his.inpatient.service.DischargeCertificateService;
import com.his.inpatient.vo.DischargeCertificateVO;
import com.his.inpatient.vo.DischargeDocSnapshotVO;
import com.his.spi.dto.PrintRecordSaveDTO;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.PrintRecordFacadeService;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.service.SystemFacadeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 出院证明实现。
 * <p>一张证明一行：作废不删行，补开用 reissue_of 指回原证明；出证即留痕。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DischargeCertificateServiceImpl
        extends ServiceImpl<BizDischargeCertificateMapper, BizDischargeCertificate>
        implements DischargeCertificateService {

    private static final String CERT_RENDER_CODE = "discharge_cert_v1";
    private static final String CERT_PAPER_SPEC = "A4";

    private final BizDischargeCertificateMapper certificateMapper;
    private final RedisSequenceService redisSequenceService;
    private final DeptScopeService deptScopeService;
    private final PrintRecordFacadeService printRecordFacadeService;
    private final ObjectMapper objectMapper;
    private final SystemFacadeService systemFacadeService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DischargeCertificateVO issue(DischargeCertificateIssueDTO dto) {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        // 诊断证明/出院证是医疗证明，必须由医师本人开具；护士只负责打印已开证明
        if (!DoctorRoleConst.SIGN_ROLES.contains(user.getCurrentRole())) {
            throw new BusinessException("诊断证明与出院证须由医师开具，护士可打印已开证明");
        }
        DischargeDocSnapshotVO snapshot = requireSnapshot(dto.getAdmissionId());
        assertAccessible(snapshot.getDeptId());

        // 出院证一次住院只开一张有效件；诊断证明可按用途多次开
        if (Objects.equals(DischargeCertTypeEnum.DISCHARGE.getCode(), dto.getCertType())) {
            long exists = this.count(new LambdaQueryWrapper<BizDischargeCertificate>()
                    .eq(BizDischargeCertificate::getAdmissionId, dto.getAdmissionId())
                    .eq(BizDischargeCertificate::getCertType, dto.getCertType())
                    .eq(BizDischargeCertificate::getCertStatus, DischargeCertStatusEnum.VALID.getCode()));
            if (exists > 0) {
                throw new BusinessException("该住院已开具出院证，如需更正请先作废原证明");
            }
        }
        if (dto.getReissueOf() != null && certificateMapper.selectById(dto.getReissueOf()) == null) {
            throw new BusinessException("补开的原证明不存在");
        }
        // 休息证明的休息天数是证明正文的一部分，不能空；其余证明该字段忽略
        if (Objects.equals(DischargeCertTypeEnum.REST.getCode(), dto.getCertType())
                && dto.getRestDays() == null) {
            throw new BusinessException("休息证明必须填写建议休息天数");
        }

        BizDischargeCertificate row = new BizDischargeCertificate();
        row.setCertNo(redisSequenceService.generateDischargeCertNo());
        row.setCertType(dto.getCertType());
        row.setAdmissionId(snapshot.getAdmissionId());
        row.setPatientId(snapshot.getPatientId());
        row.setPatientNo(snapshot.getPatientNo());
        row.setPatientName(snapshot.getPatientName());
        row.setGender(snapshot.getGender());
        row.setAge(snapshot.getAge());
        row.setDeptId(snapshot.getDeptId());
        row.setDeptName(snapshot.getDeptName());
        row.setBedNo(snapshot.getBedNo());
        row.setAdmissionNo(snapshot.getAdmissionNo());
        row.setDiagnosisCode(TextUtil.hasText(dto.getDiagnosisCode())
                ? dto.getDiagnosisCode() : snapshot.getDiagnosisCode());
        row.setDiagnosisName(TextUtil.hasText(dto.getDiagnosisName())
                ? dto.getDiagnosisName() : snapshot.getDiagnosisName());
        row.setContent(dto.getContent());
        row.setRestDays(Objects.equals(DischargeCertTypeEnum.REST.getCode(), dto.getCertType())
                ? dto.getRestDays() : null);
        row.setPurpose(dto.getPurpose());
        // 开证人只能是当前登录医师本人：DTO 里的 doctorId/doctorName 不再作为代签通道
        if (dto.getDoctorId() != null && !Objects.equals(dto.getDoctorId(), user.getEmployeeId())) {
            throw new BusinessException("开证医师须为当前登录医师");
        }
        row.setDoctorId(user.getEmployeeId());
        row.setDoctorName(user.getRealName());
        row.setIssueTime(LocalDateTime.now());
        row.setPrintCount(0);
        row.setCertStatus(DischargeCertStatusEnum.VALID.getCode());
        row.setReissueOf(dto.getReissueOf());
        row.setRemark(dto.getRemark());
        this.save(row);
        return toVo(row);
    }

    @Override
    public DischargeCertificateVO detail(Long id) {
        BizDischargeCertificate row = certificateMapper.selectById(id);
        if (row == null) {
            throw new BusinessException("出院证明不存在");
        }
        assertAccessible(row.getDeptId());
        return toVo(row);
    }

    @Override
    public IPage<DischargeCertificateVO> listPage(DischargeCertificatePageQueryDTO query) {
        IPage<BizDischargeCertificate> page = certificateMapper.selectScopedPage(
                new Page<>(query.getPageNum(), query.getPageSize()), query,
                deptScopeService.scopedDeptIds(null));
        return page.convert(this::toVo);
    }

    @Override
    public List<DischargeCertificateVO> listByAdmission(Long admissionId) {
        assertAccessible(certificateMapper.selectAdmissionDeptId(admissionId));
        return this.list(new LambdaQueryWrapper<BizDischargeCertificate>()
                        .eq(BizDischargeCertificate::getAdmissionId, admissionId)
                        .orderByDesc(BizDischargeCertificate::getIssueTime)
                        .orderByDesc(BizDischargeCertificate::getId))
                .stream().map(this::toVo).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DischargeCertificateVO voidCert(DischargeCertificateVoidDTO dto) {
        BizDischargeCertificate row = certificateMapper.selectById(dto.getId());
        if (row == null) {
            throw new BusinessException("出院证明不存在");
        }
        assertAccessible(row.getDeptId());
        if (Objects.equals(DischargeCertStatusEnum.VOID.getCode(), row.getCertStatus())) {
            throw new BusinessException("该证明已作废，不能重复作废");
        }
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        row.setCertStatus(DischargeCertStatusEnum.VOID.getCode());
        row.setVoidReason(dto.getReason());
        row.setVoidBy(user.getRealName());
        row.setVoidTime(LocalDateTime.now());
        this.updateById(row);
        return toVo(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DischargeCertificateVO print(DischargeCertificatePrintDTO dto) {
        BizDischargeCertificate row = certificateMapper.selectById(dto.getId());
        if (row == null) {
            throw new BusinessException("出院证明不存在");
        }
        assertAccessible(row.getDeptId());
        if (!Objects.equals(DischargeCertStatusEnum.VALID.getCode(), row.getCertStatus())) {
            throw new BusinessException("已作废的证明不能打印");
        }
        DischargeCertificateVO vo = toVo(row);
        PrintRecordSaveDTO saveDTO = new PrintRecordSaveDTO();
        saveDTO.setBizType(bizTypeOf(row.getCertType()));
        saveDTO.setBizId(row.getId());
        saveDTO.setCodeValue(row.getCertNo());
        saveDTO.setPatientId(row.getPatientId());
        saveDTO.setPrintReason(dto.getPrintReason());
        saveDTO.setRenderCode(CERT_RENDER_CODE);
        saveDTO.setPaperSpec(CERT_PAPER_SPEC);
        // 打印当时的字段快照：事后追溯「纸上印的是什么」，不随患者信息变更漂移
        try {
            saveDTO.setSnapshotJson(objectMapper.writeValueAsString(vo));
        } catch (Exception e) {
            log.warn("出院证明打印快照序列化失败 id={}：{}", row.getId(), e.getMessage());
        }
        int printNo = printRecordFacadeService.record(saveDTO);
        row.setPrintCount(printRecordFacadeService.countByBiz(saveDTO.getBizType(), row.getId()));
        row.setLastPrintTime(LocalDateTime.now());
        this.updateById(row);
        vo.setPrintCount(row.getPrintCount());
        vo.setLastPrintTime(row.getLastPrintTime());
        vo.setPrintNo(printNo);
        // 签名笔迹不进快照：快照只留纸面字段，笔迹按当前员工档案现取
        vo.setDoctorSignature(systemFacadeService.getEmployeeSignImage(row.getDoctorId()));
        return vo;
    }

    private Integer bizTypeOf(Integer certType) {
        if (Objects.equals(DischargeCertTypeEnum.REST.getCode(), certType)) {
            return PrintBizTypeEnum.REST_CERT.getCode();
        }
        return Objects.equals(DischargeCertTypeEnum.DIAGNOSIS.getCode(), certType)
                ? PrintBizTypeEnum.DIAGNOSIS_CERT.getCode()
                : PrintBizTypeEnum.DISCHARGE_CERT.getCode();
    }

    private DischargeDocSnapshotVO requireSnapshot(Long admissionId) {
        DischargeDocSnapshotVO snapshot = certificateMapper.selectAdmissionSnapshot(admissionId);
        if (snapshot == null) {
            throw new BusinessException("入院记录不存在");
        }
        return snapshot;
    }

    private void assertAccessible(Long deptId) {
        if (deptId != null) {
            deptScopeService.assertDeptAccessible(deptId);
        }
    }

    private DischargeCertificateVO toVo(BizDischargeCertificate row) {
        DischargeCertificateVO vo = new DischargeCertificateVO();
        vo.setId(row.getId());
        vo.setCertNo(row.getCertNo());
        vo.setCertType(row.getCertType());
        vo.setCertTypeText(DischargeCertTypeEnum.getLabel(row.getCertType()));
        vo.setAdmissionId(row.getAdmissionId());
        vo.setAdmissionNo(row.getAdmissionNo());
        vo.setPatientId(row.getPatientId());
        vo.setPatientNo(row.getPatientNo());
        vo.setPatientName(row.getPatientName());
        vo.setGender(row.getGender());
        vo.setAge(row.getAge());
        vo.setDeptId(row.getDeptId());
        vo.setDeptName(row.getDeptName());
        vo.setBedNo(row.getBedNo());
        vo.setDiagnosisCode(row.getDiagnosisCode());
        vo.setDiagnosisName(row.getDiagnosisName());
        vo.setContent(row.getContent());
        vo.setRestDays(row.getRestDays());
        vo.setPurpose(row.getPurpose());
        vo.setDoctorId(row.getDoctorId());
        vo.setDoctorName(row.getDoctorName());
        vo.setIssueTime(row.getIssueTime());
        vo.setPrintCount(row.getPrintCount());
        vo.setLastPrintTime(row.getLastPrintTime());
        vo.setCertStatus(row.getCertStatus());
        vo.setCertStatusText(DischargeCertStatusEnum.getLabel(row.getCertStatus()));
        vo.setVoidReason(row.getVoidReason());
        vo.setVoidBy(row.getVoidBy());
        vo.setVoidTime(row.getVoidTime());
        vo.setReissueOf(row.getReissueOf());
        vo.setRemark(row.getRemark());
        vo.setCreateTime(row.getCreateTime());
        return vo;
    }
}