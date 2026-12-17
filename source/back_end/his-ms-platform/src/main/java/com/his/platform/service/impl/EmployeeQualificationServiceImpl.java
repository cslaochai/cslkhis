package com.his.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.constant.DictTypeConst;
import com.his.common.enums.BizTypeEnum;
import com.his.common.enums.EnableStatusEnum;
import com.his.common.exception.BusinessException;
import com.his.platform.dto.EmployeeQualificationBatchUpsertDTO;
import com.his.platform.dto.EmployeeQualificationRenewalDTO;
import com.his.platform.dto.EmployeeQualificationUpsertDTO;
import com.his.platform.entity.SysEmployee;
import com.his.platform.entity.SysEmployeeQualification;
import com.his.platform.entity.SysEmployeeQualificationNotify;
import com.his.platform.entity.SysEmployeeQualificationRenewal;
import com.his.platform.mapper.SysEmployeeMapper;
import com.his.platform.mapper.SysEmployeePostMapper;
import com.his.platform.mapper.SysEmployeeQualificationMapper;
import com.his.platform.mapper.SysEmployeeQualificationNotifyMapper;
import com.his.platform.mapper.SysEmployeeQualificationRenewalMapper;
import com.his.platform.service.DictCacheService;
import com.his.platform.service.EmployeeQualificationService;
import com.his.platform.service.SysMessageService;
import com.his.platform.vo.EmployeeQualificationRenewalVO;
import com.his.platform.vo.EmployeeQualificationVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 员工资格证书服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmployeeQualificationServiceImpl extends ServiceImpl<SysEmployeeQualificationMapper, SysEmployeeQualification> implements EmployeeQualificationService {

    /**
     * 临期预警窗口（天），与前端 90 天黄标一致。
     */
    private static final int EXPIRY_WARN_DAYS = 90;
    private static final String SCOPE_MEDICAL = "MEDICAL";
    private static final String SCOPE_NURSING = "NURSING";
    private static final List<String> MEDICAL_ROLE_CODES = List.of("10036", "10045");
    private static final List<String> NURSING_ROLE_CODES = List.of("10039", "10044");
    private static final int DIGEST_MAX_ITEMS = 12;

    private final SysEmployeeQualificationMapper sysEmployeeQualificationMapper;
    private final SysEmployeeMapper sysEmployeeMapper;
    private final SysEmployeePostMapper sysEmployeePostMapper;
    private final SysEmployeeQualificationRenewalMapper sysEmployeeQualificationRenewalMapper;
    private final SysEmployeeQualificationNotifyMapper sysEmployeeQualificationNotifyMapper;
    private final SysMessageService sysMessageService;
    private final DictCacheService dictCacheService;

    @Override
    public List<EmployeeQualificationVO> listByEmployee(Long employeeId) {
        if (employeeId == null) {
            return List.of();
        }
        LambdaQueryWrapper<SysEmployeeQualification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysEmployeeQualification::getEmployeeId, employeeId)
                .orderByAsc(SysEmployeeQualification::getCertType)
                .orderByAsc(SysEmployeeQualification::getIssueDate);
        return sysEmployeeQualificationMapper.selectList(wrapper).stream().map(this::toVO).toList();
    }

    @Override
    public void upsert(EmployeeQualificationUpsertDTO upsertDTO) {
        SysEmployee emp = sysEmployeeMapper.selectById(upsertDTO.getEmployeeId());
        if (emp == null) {
            throw new BusinessException("员工不存在");
        }

        SysEmployeeQualification entity = new SysEmployeeQualification();
        entity.setEmployeeId(upsertDTO.getEmployeeId());
        entity.setCertType(upsertDTO.getCertType());
        entity.setCertNo(upsertDTO.getCertNo().trim());
        entity.setIssueOrg(upsertDTO.getIssueOrg());
        entity.setIssueDate(upsertDTO.getIssueDate());
        entity.setValidUntil(upsertDTO.getValidUntil());
        entity.setRemark(upsertDTO.getRemark());

        // 撞唯一键先给业务提示（uk_emp_cert_type_no），不让 DuplicateKeyException 兜成 500
        LambdaQueryWrapper<SysEmployeeQualification> dup = new LambdaQueryWrapper<>();
        dup.eq(SysEmployeeQualification::getEmployeeId, entity.getEmployeeId())
                .eq(SysEmployeeQualification::getCertType, entity.getCertType())
                .eq(SysEmployeeQualification::getCertNo, entity.getCertNo())
                .ne(upsertDTO.getId() != null, SysEmployeeQualification::getId, upsertDTO.getId());
        if (sysEmployeeQualificationMapper.exists(dup)) {
            throw new BusinessException("该员工已登记同类型、同号的证书，请勿重复添加");
        }

        if (upsertDTO.getId() == null) {
            sysEmployeeQualificationMapper.insert(entity);
        } else {
            SysEmployeeQualification old = sysEmployeeQualificationMapper.selectById(upsertDTO.getId());
            if (old == null) {
                throw new BusinessException("证书记录不存在");
            }
            // 证书不允许改挂到另一个人名下：id 来自前端，员工归属只认库里原值
            entity.setEmployeeId(old.getEmployeeId());
            entity.setId(upsertDTO.getId());
            sysEmployeeQualificationMapper.updateById(entity);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchUpsert(EmployeeQualificationBatchUpsertDTO batchDTO) {
        List<EmployeeQualificationUpsertDTO> items = batchDTO.getItems();
        for (int i = 0; i < items.size(); i++) {
            EmployeeQualificationUpsertDTO item = items.get(i);
            // 归属只认批头那个人：条目里传了别人的 employeeId 也改不过来
            item.setEmployeeId(batchDTO.getEmployeeId());
            try {
                upsert(item);
            } catch (BusinessException e) {
                throw new BusinessException("第 " + (i + 1) + " 本证书（编号 " + item.getCertNo() + "）：" + e.getMessage());
            }
        }
    }

    @Override
    public void deleteById(Long id) {
        // 本表无 del_flag，deleteById 即物理删
        sysEmployeeQualificationMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void renew(EmployeeQualificationRenewalDTO renewalDTO) {
        SysEmployeeQualification old = sysEmployeeQualificationMapper.selectById(renewalDTO.getQualificationId());
        if (old == null) {
            throw new BusinessException("证书记录不存在");
        }
        String newCertNo = renewalDTO.getCertNo().trim();

        LambdaQueryWrapper<SysEmployeeQualification> dup = new LambdaQueryWrapper<>();
        dup.eq(SysEmployeeQualification::getEmployeeId, old.getEmployeeId())
                .eq(SysEmployeeQualification::getCertType, old.getCertType())
                .eq(SysEmployeeQualification::getCertNo, newCertNo)
                .ne(SysEmployeeQualification::getId, old.getId());
        if (sysEmployeeQualificationMapper.exists(dup)) {
            throw new BusinessException("该员工已登记同类型、同号的新证书，请核对证书编号");
        }

        SysEmployeeQualificationRenewal record = new SysEmployeeQualificationRenewal();
        record.setQualificationId(old.getId());
        record.setEmployeeId(old.getEmployeeId());
        record.setCertType(old.getCertType());
        record.setOldCertNo(old.getCertNo());
        record.setNewCertNo(newCertNo);
        record.setOldIssueDate(old.getIssueDate());
        record.setNewIssueDate(renewalDTO.getIssueDate());
        record.setOldValidUntil(old.getValidUntil());
        record.setNewValidUntil(renewalDTO.getValidUntil());
        record.setIssueOrg(renewalDTO.getIssueOrg());
        record.setRemark(renewalDTO.getRemark());
        sysEmployeeQualificationRenewalMapper.insert(record);

        SysEmployeeQualification update = new SysEmployeeQualification();
        update.setId(old.getId());
        update.setCertNo(newCertNo);
        update.setIssueOrg(renewalDTO.getIssueOrg());
        update.setIssueDate(renewalDTO.getIssueDate());
        update.setValidUntil(renewalDTO.getValidUntil());
        update.setRemark(renewalDTO.getRemark());
        sysEmployeeQualificationMapper.updateById(update);
    }

    @Override
    public List<EmployeeQualificationRenewalVO> listRenewals(Long qualificationId) {
        if (qualificationId == null) {
            return List.of();
        }
        LambdaQueryWrapper<SysEmployeeQualificationRenewal> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysEmployeeQualificationRenewal::getQualificationId, qualificationId)
                .orderByDesc(SysEmployeeQualificationRenewal::getCreateTime);
        return sysEmployeeQualificationRenewalMapper.selectList(wrapper).stream().map(this::toRenewalVO).toList();
    }

    @Override
    public int notifyExpiring() {
        LocalDate today = LocalDate.now();
        LocalDate deadline = today.plusDays(EXPIRY_WARN_DAYS);

        LambdaQueryWrapper<SysEmployeeQualification> wrapper = new LambdaQueryWrapper<>();
        wrapper.isNotNull(SysEmployeeQualification::getValidUntil)
                .le(SysEmployeeQualification::getValidUntil, deadline)
                .orderByAsc(SysEmployeeQualification::getValidUntil);
        List<SysEmployeeQualification> expiring = sysEmployeeQualificationMapper.selectList(wrapper);
        if (expiring.isEmpty()) {
            return 0;
        }

        Map<Long, SysEmployee> employeeMap = sysEmployeeMapper.selectBatchIds(
                        expiring.stream().map(SysEmployeeQualification::getEmployeeId).distinct().toList())
                .stream()
                .filter(e -> Objects.equals(EnableStatusEnum.ENABLED.getCode(), e.getStatus()))
                .collect(Collectors.toMap(SysEmployee::getId, Function.identity(), (a, b) -> a));
        if (employeeMap.isEmpty()) {
            return 0;
        }

        Map<String, List<SysEmployeeQualification>> pendingByScope = new LinkedHashMap<>();
        for (SysEmployeeQualification cert : expiring) {
            SysEmployee employee = employeeMap.get(cert.getEmployeeId());
            if (employee == null) {
                continue;
            }
            int stage = cert.getValidUntil().isBefore(today) ? 2 : 1;
            LambdaQueryWrapper<SysEmployeeQualificationNotify> exists = new LambdaQueryWrapper<>();
            exists.eq(SysEmployeeQualificationNotify::getQualificationId, cert.getId())
                    .eq(SysEmployeeQualificationNotify::getStage, stage)
                    .eq(SysEmployeeQualificationNotify::getValidUntil, cert.getValidUntil());
            if (sysEmployeeQualificationNotifyMapper.exists(exists)) {
                continue;
            }
            String scope = "3".equals(cert.getCertType()) ? SCOPE_NURSING : SCOPE_MEDICAL;
            pendingByScope.computeIfAbsent(scope, k -> new ArrayList<>()).add(cert);
        }

        int notified = 0;
        for (Map.Entry<String, List<SysEmployeeQualification>> entry : pendingByScope.entrySet()) {
            String scope = entry.getKey();
            List<SysEmployeeQualification> certs = entry.getValue();
            List<String> roleCodes = SCOPE_NURSING.equals(scope) ? NURSING_ROLE_CODES : MEDICAL_ROLE_CODES;
            List<Long> receiverIds = sysEmployeePostMapper.selectActiveEmployeeIdsByRoleCodes(roleCodes);
            if (receiverIds == null || receiverIds.isEmpty()) {
                log.warn("[资格证书预警] {} 未找到有效接收人，本次跳过 {} 本证书", scope, certs.size());
                continue;
            }
            List<SysEmployee> receivers = sysEmployeeMapper.selectBatchIds(receiverIds).stream()
                    .filter(e -> Objects.equals(EnableStatusEnum.ENABLED.getCode(), e.getStatus()))
                    .toList();
            if (receivers.isEmpty()) {
                continue;
            }

            long expiredCount = certs.stream().filter(c -> c.getValidUntil().isBefore(today)).count();
            long soonCount = certs.size() - expiredCount;
            String deptName = SCOPE_NURSING.equals(scope) ? "护理部" : "医务科";
            String title = "资格证书到期预警（" + deptName + "）：" + certs.size() + " 本需换证登记";
            String content = buildDigestContent(deptName, certs, employeeMap, today, expiredCount, soonCount);
            String severity = expiredCount > 0 ? "urgent" : "warning";

            boolean anySent = false;
            for (SysEmployee receiver : receivers) {
                boolean ok = sysMessageService.sendSystemMessage(receiver.getId(), receiver.getEmpName(),
                        title, content, BizTypeEnum.EMP_QUALIFICATION.getType(), certs.get(0).getId(),
                        severity, null, 0);
                anySent = anySent || ok;
            }
            if (!anySent) {
                continue;
            }
            for (SysEmployeeQualification cert : certs) {
                SysEmployeeQualificationNotify record = new SysEmployeeQualificationNotify();
                record.setQualificationId(cert.getId());
                record.setEmployeeId(cert.getEmployeeId());
                record.setCertType(cert.getCertType());
                record.setStage(cert.getValidUntil().isBefore(today) ? 2 : 1);
                record.setValidUntil(cert.getValidUntil());
                record.setReceiverScope(scope);
                sysEmployeeQualificationNotifyMapper.insert(record);
                notified++;
            }
            log.info("[资格证书预警] 已向{}发送 {} 本证书预警，接收人 {} 人", deptName, certs.size(), receivers.size());
        }
        return notified;
    }

    private String buildDigestContent(String deptName, List<SysEmployeeQualification> certs,
                                      Map<Long, SysEmployee> employeeMap, LocalDate today,
                                      long expiredCount, long soonCount) {
        StringBuilder sb = new StringBuilder();
        sb.append(deptName).append("共有 ").append(certs.size()).append(" 本资格证书需处理（已过期 ")
                .append(expiredCount).append(" 本，").append(EXPIRY_WARN_DAYS).append(" 天内到期 ")
                .append(soonCount).append(" 本）：\n");
        int limit = Math.min(certs.size(), DIGEST_MAX_ITEMS);
        for (int i = 0; i < limit; i++) {
            SysEmployeeQualification cert = certs.get(i);
            SysEmployee employee = employeeMap.get(cert.getEmployeeId());
            String typeLabel = dictCacheService.getDicDataLabel(DictTypeConst.EMP_CERT_TYPE, cert.getCertType());
            if (typeLabel == null || typeLabel.isEmpty()) {
                typeLabel = "资格证书";
            }
            long days = ChronoUnit.DAYS.between(today, cert.getValidUntil());
            String status = days < 0 ? "已过期 " + (-days) + " 天"
                    : (days == 0 ? "今日到期" : "还有 " + days + " 天到期");
            sb.append(i + 1).append(". ").append(employee == null ? "" : employee.getEmpName())
                    .append(" ").append(typeLabel).append("（编号 ").append(cert.getCertNo())
                    .append("，有效期至 ").append(cert.getValidUntil()).append("，").append(status).append("）\n");
        }
        if (certs.size() > limit) {
            sb.append("……其余 ").append(certs.size() - limit).append(" 本请到「员工管理」证书列表按到期状态查看。\n");
        }
        sb.append("请科室核实并在「员工管理 → 编辑 → 资格证书 → 换证」办理换证登记。");
        return sb.toString();
    }

    private EmployeeQualificationRenewalVO toRenewalVO(SysEmployeeQualificationRenewal entity) {
        EmployeeQualificationRenewalVO vo = new EmployeeQualificationRenewalVO();
        vo.setId(entity.getId());
        vo.setQualificationId(entity.getQualificationId());
        vo.setEmployeeId(entity.getEmployeeId());
        vo.setCertType(entity.getCertType());
        vo.setOldCertNo(entity.getOldCertNo());
        vo.setNewCertNo(entity.getNewCertNo());
        vo.setOldIssueDate(entity.getOldIssueDate());
        vo.setNewIssueDate(entity.getNewIssueDate());
        vo.setOldValidUntil(entity.getOldValidUntil());
        vo.setNewValidUntil(entity.getNewValidUntil());
        vo.setIssueOrg(entity.getIssueOrg());
        vo.setRemark(entity.getRemark());
        vo.setOperatorName(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        return vo;
    }

    private EmployeeQualificationVO toVO(SysEmployeeQualification entity) {
        EmployeeQualificationVO vo = new EmployeeQualificationVO();
        vo.setId(entity.getId());
        vo.setEmployeeId(entity.getEmployeeId());
        vo.setCertType(entity.getCertType());
        vo.setCertNo(entity.getCertNo());
        vo.setIssueOrg(entity.getIssueOrg());
        vo.setIssueDate(entity.getIssueDate());
        vo.setValidUntil(entity.getValidUntil());
        vo.setRemark(entity.getRemark());
        return vo;
    }
}