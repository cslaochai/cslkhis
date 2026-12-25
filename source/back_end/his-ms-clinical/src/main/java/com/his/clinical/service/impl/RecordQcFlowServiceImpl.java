package com.his.clinical.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.exception.BusinessException;
import com.his.spi.service.RedisSequenceService;
import com.his.common.util.TimeUtil;
import com.his.clinical.dto.*;
import com.his.clinical.entity.BizMedicalRecord;
import com.his.clinical.entity.BizQualityControl;
import com.his.clinical.entity.BizQualityControlIssue;
import com.his.clinical.entity.BizRecordQcFlow;
import com.his.clinical.entity.BizRecordQcFlowAction;
import com.his.common.enums.QcDimensionEnum;
import com.his.common.enums.QcIssueSourceEnum;
import com.his.common.enums.QcRecordSourceEnum;
import com.his.common.enums.QcSeverityEnum;
import com.his.common.enums.AuditStatusEnum;
import com.his.common.enums.BizTypeEnum;
import com.his.common.enums.RecordQcActionEnum;
import com.his.common.enums.RecordQcFlowStatusEnum;
import com.his.common.enums.RecordQcGradeEnum;
import com.his.common.enums.RecordQcLevelEnum;
import com.his.common.enums.RecordStatusEnum;
import com.his.common.enums.ObjectSignStatusEnum;
import com.his.common.enums.RuleCheckStatusEnum;
import com.his.clinical.entity.BizMedicalRecordLog;
import com.his.clinical.mapper.BizMedicalRecordLogMapper;
import com.his.clinical.mapper.BizMedicalRecordMapper;
import com.his.clinical.mapper.BizQualityControlIssueMapper;
import com.his.clinical.mapper.BizQualityControlMapper;
import com.his.clinical.mapper.BizRecordQcFlowActionMapper;
import com.his.clinical.mapper.BizRecordQcFlowMapper;
import com.his.clinical.service.RecordQcFlowService;
import com.his.clinical.vo.MessagePayloadVO;
import com.his.clinical.vo.QcIssueVO;
import com.his.clinical.vo.RecordQcFlowActionVO;
import com.his.clinical.vo.RecordQcFlowVO;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.InpatientFacadeService;
import com.his.spi.service.SysMessageService;
import com.his.spi.vo.InpatientRecordBriefVO;
import com.his.common.utils.UserUtils;
import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 病历三级质控流转服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecordQcFlowServiceImpl extends ServiceImpl<BizRecordQcFlowMapper, BizRecordQcFlow> implements RecordQcFlowService {
    private final BizRecordQcFlowMapper bizRecordQcFlowMapper;

    private final BizRecordQcFlowActionMapper bizRecordQcFlowActionMapper;

    private final BizMedicalRecordMapper bizMedicalRecordMapper;

    private final BizMedicalRecordLogMapper bizMedicalRecordLogMapper;

    private final BizQualityControlMapper bizQualityControlMapper;

    private final BizQualityControlIssueMapper bizQualityControlIssueMapper;

    private final RedisSequenceService redisSequenceService;

    private final DeptScopeService deptScopeService;

    private final InpatientFacadeService inpatientFacadeService;

    private final SysMessageService sysMessageService;

    /**
     * 发起流转所需的病历最小上下文（门诊病历与住院文书两张表归一到这里，避免 createFlow 里分叉）
     */
    private record RecordHolder(Long id, String recordSource, Long patientId, String patientName,
                                Long deptId, String deptName) {
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RecordQcFlowVO start(RecordQcFlowStartDTO dto) {
        // 终末质控的对象是「病案」：住院文书在 biz_inpatient_record，门诊病历在 biz_medical_record，
        // 两张表两套 id。改造前一律按门诊病历查，拿住院文书 id 进来必然「病历不存在」——
        // 三级质控流转实际上对住院病案根本发不起来。
        String recordSource = StringUtils.defaultIfBlank(dto.getRecordSource(),
                QcRecordSourceEnum.OUTPATIENT.getCode());
        RecordHolder holder;
        if (QcRecordSourceEnum.INPATIENT.getCode().equals(recordSource)) {
            InpatientRecordBriefVO brief = inpatientFacadeService.getInpatientRecord(dto.getRecordId());
            if (brief == null) {
                throw new BusinessException("住院文书不存在或已删除");
            }
            holder = new RecordHolder(brief.getId(), recordSource, brief.getPatientId(), brief.getPatientName(),
                    brief.getDeptId(), brief.getDeptName());
        } else {
            BizMedicalRecord record = bizMedicalRecordMapper.selectById(dto.getRecordId());
            if (record == null || (record.getDelFlag() != null && record.getDelFlag() == 1)) {
                throw new BusinessException("病历不存在或已删除");
            }
            if (record.getRecordStatus() != null && record.getRecordStatus() == 4) {
                throw new BusinessException("病历已作废，不能发起质控流转");
            }
            holder = new RecordHolder(record.getId(), recordSource, record.getPatientId(), record.getPatientName(),
                    record.getDeptId(), record.getDeptName());
        }
        if (bizRecordQcFlowMapper.countActiveByRecordId(dto.getRecordId()) > 0) {
            throw new BusinessException("该病历已有在途质控流转（未终审通过），不能重复发起");
        }
        // 发起也是写操作：受限岗位只能给本科室病历发起质控流转
        deptScopeService.assertDeptAccessible(holder.deptId());

        // 二级质控（机器规则单）→ 三级质控（人审流转）的接点：发起时把机器结果快照进流转单，
        // 人审拿机器分当基线往下评，不再从零手填（此前 7515 张质控单与 1 张流转单完全对不上）
        BizRecordQcFlow flow = createFlow(holder, dto.getRemark());

        String startOpinion = flow.getBaseQcId() == null
                ? "发起三级质控流转（该病历无机器质控单，按人工全量审核）"
                : "发起三级质控流转（快照机器质控 " + flow.getBaseScore() + " 分 / "
                  + flow.getBaseErrorCount() + " 条缺陷）";
        insertAction(flow.getId(), RecordQcLevelEnum.DEPT.getCode(), RecordQcActionEnum.START.getCode(), startOpinion,
                null, null);
        return decorate(bizRecordQcFlowMapper.selectFlowById(flow.getId()));
    }

    @Override
    public int autoStartFromFailedQc(int limit) {
        // 候选 = 有「不通过 + 未处理」机器质控单、且还没有任何流转单的住院病案。
        // 终末质控只对病案做，门诊病历不进三级流转。机器已判出问题就该进人审队列，
        // 否则二级质控单只能永远挂在待处理（改造前 7515 张里 7497 张如此）。
        //
        // ⚠ 排除已有流转的病历必须写在 SQL 里，不能先 LIMIT 再在内存里过滤：
        //   那样每轮都只扫到最新那批质控单，老候选永远轮不到（第一版就是这毛病，卡在 996 张不动）。
        List<Long> recordIds = bizQualityControlMapper.selectAutoFlowRecordIds(Math.max(1, limit));
        int started = 0;
        for (Long recordId : recordIds) {
            // 兜并发：同一份病案只走一次终末质控流转，已有单据（不论在途还是已终审）就不再建
            if (bizRecordQcFlowMapper.countByRecordId(recordId) > 0) {
                continue;
            }
            // 定时任务不做整批事务：单份失败只跳过，不拖垮这一轮
            try {
                InpatientRecordBriefVO brief = inpatientFacadeService.getInpatientRecord(recordId);
                if (brief == null) {
                    continue;
                }
                RecordHolder holder = new RecordHolder(brief.getId(), QcRecordSourceEnum.INPATIENT.getCode(),
                        brief.getPatientId(), brief.getPatientName(), brief.getDeptId(), brief.getDeptName());
                BizRecordQcFlow flow = createFlow(holder, "机器质控不通过，自动发起");
                insertAction(flow.getId(), RecordQcLevelEnum.DEPT.getCode(), RecordQcActionEnum.START.getCode(),
                        "机器质控不通过，自动送科级质控（机器 " + flow.getBaseScore() + " 分 / "
                        + flow.getBaseErrorCount() + " 条缺陷）", null, null);
                started++;
            } catch (Exception e) {
                log.warn("[三级质控] 病历 {} 自动发起失败：{}", recordId, e.getMessage());
            }
        }
        if (started > 0) {
            log.info("[三级质控] 机器质控不通过自动发起 {} 条（本轮候选 {} 份病案）", started, recordIds.size());
        }
        return started;
    }

    /**
     * 建流转单并快照最近一张机器质控单（start 与自动发起共用同一条写入口）
     */
    private BizRecordQcFlow createFlow(RecordHolder record, String remark) {
        BizQualityControl baseQc = latestQc(record.id(), record.recordSource());

        BizRecordQcFlow flow = new BizRecordQcFlow();
        flow.setFlowNo(nextFlowNo());
        flow.setRecordId(record.id());
        flow.setRecordSource(record.recordSource());
        flow.setPatientId(record.patientId());
        flow.setPatientName(record.patientName());
        flow.setDeptId(record.deptId());
        flow.setDeptName(record.deptName());
        flow.setFlowStatus(RecordQcFlowStatusEnum.DEPT_PENDING.getCode());
        flow.setCurrentLevel(RecordQcLevelEnum.DEPT.getCode());
        flow.setCreateBy(UserUtils.getCurrentUser().getRealName());
        flow.setRemark(remark);
        if (baseQc != null) {
            flow.setBaseQcId(baseQc.getId());
            flow.setBaseScore(baseQc.getScore());
            flow.setBaseErrorCount(baseQc.getErrorCount());
            flow.setBaseSeverityMax(baseQc.getSeverityMax());
            flow.setBaseSummary(qcSummary(baseQc.getId()));
        }
        bizRecordQcFlowMapper.insert(flow);
        return flow;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(RecordQcFlowOpinionDTO dto) {
        BizRecordQcFlow flow = lockAndCheck(dto.getFlowId());
        requireReviewStage(flow);

        int nextStatus;
        int nextLevel;
        if (flow.getCurrentLevel() == RecordQcLevelEnum.DEPT.getCode()) {
            nextStatus = RecordQcFlowStatusEnum.ARCHIVE_PENDING.getCode();
            nextLevel = RecordQcLevelEnum.ARCHIVE.getCode();
        } else if (flow.getCurrentLevel() == RecordQcLevelEnum.ARCHIVE.getCode()) {
            nextStatus = RecordQcFlowStatusEnum.MEDAFFAIRS_PENDING.getCode();
            nextLevel = RecordQcLevelEnum.MEDAFFAIRS.getCode();
        } else {
            throw new BusinessException("医务处级请走终审（定级），不能普通通过");
        }
        flow.setFlowStatus(nextStatus);
        flow.setCurrentLevel(nextLevel);
        flow.setUpdateBy(UserUtils.getCurrentUser().getRealName());
        bizRecordQcFlowMapper.updateById(flow);

        insertAction(flow.getId(), levelOfStatus(flow.getFlowStatus()), RecordQcActionEnum.APPROVE.getCode(),
                dto.getOpinion(), null, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void returnForRework(RecordQcFlowReturnDTO dto) {
        BizRecordQcFlow flow = lockAndCheck(dto.getFlowId());
        requireReviewStage(flow);

        flow.setFlowStatus(RecordQcFlowStatusEnum.REWORKING.getCode());
        // current_level 保持为退回发生级 = 整改后需回到的级
        flow.setReturnLevel(flow.getCurrentLevel());
        flow.setReturnReason(dto.getDefectDetail());
        flow.setReturnRequirement(dto.getRequirement());
        flow.setReturnDeadline(dto.getReturnDeadline());
        flow.setUpdateBy(UserUtils.getCurrentUser().getRealName());
        bizRecordQcFlowMapper.updateById(flow);

        insertAction(flow.getId(), flow.getReturnLevel(), RecordQcActionEnum.RETURN.getCode(),
                dto.getOpinion(), dto.getDefectDetail(), dto.getRequirement());

        // 退回必须落到病历本身：只改流转单会出现「质控台账写着整改中、医生端病历仍是已提交只读」，
        // 医生没有任何可改的地方（实测 2026-12-24 就是这样：退回单在，病历锁死，医生零入口）。
        markRecordReworking(flow, dto);
    }

    /**
     * 退回落病历：门诊病历经「已提交」转「待整改」，并给书写医生投一条必须办结的整改待办。
     * 已归档病历不回退档位——归档后改写一律走病历更正申请（医务批准后回写），
     * 否则归档病历能被质控单直接拉回可编辑，等于架空《电子病历应用管理规范》第十七条。
     */
    private void markRecordReworking(BizRecordQcFlow flow, RecordQcFlowReturnDTO dto) {
        if (!QcRecordSourceEnum.OUTPATIENT.getCode().equals(flow.getRecordSource())) {
            // 住院文书在 biz_inpatient_record，整改档位由住院侧状态机表达，这里不改它
            return;
        }
        BizMedicalRecord record = bizMedicalRecordMapper.selectById(flow.getRecordId());
        if (record == null) {
            return;
        }
        if (Objects.equals(record.getRecordStatus(), RecordStatusEnum.ARCHIVED.getCode())) {
            log.info("[三级质控] 病历 {} 已归档，退回只记流转单，不改档位", record.getRecordNo());
            return;
        }
        record.setRecordStatus(RecordStatusEnum.REWORK.getCode());
        record.setReviewStatus(AuditStatusEnum.REJECTED.getCode());
        // 内容要改了，原电子签名不能再代表新内容：置「签名已失效」，医生改完提交时重新签。
        // 顺带解开「签名即锁定」——否则退回了也改不动，医生还得先去签名验签里作废签名。
        boolean signInvalidated = Objects.equals(ObjectSignStatusEnum.SIGNED.getCode(), record.getSignStatus());
        if (signInvalidated) {
            record.setSignStatus(ObjectSignStatusEnum.INVALIDATED.getCode());
        }
        bizMedicalRecordMapper.updateById(record);

        insertRecordLog(record, signInvalidated
                ? "质控退回整改（原电子签名作废，整改后重新签名）"
                : "质控退回整改");

        notifyDoctorRework(record, flow, dto);
    }

    private void insertRecordLog(BizMedicalRecord record, String operation) {
        try {
            BizMedicalRecordLog logRow = new BizMedicalRecordLog();
            logRow.setRecordId(record.getId());
            logRow.setRecordNo(record.getRecordNo());
            logRow.setUserId(UserUtils.getCurrentUser() == null ? null : UserUtils.getCurrentUser().getEmployeeId());
            logRow.setUserName(UserUtils.getCurrentUser() == null ? null : UserUtils.getCurrentUser().getRealName());
            logRow.setOperation(operation);
            logRow.setFieldName("病历状态");
            logRow.setOldValue(RecordStatusEnum.getLabel(RecordStatusEnum.SUBMITTED.getCode()));
            logRow.setNewValue(RecordStatusEnum.getLabel(RecordStatusEnum.REWORK.getCode()));
            bizMedicalRecordLogMapper.insert(logRow);
        } catch (Exception ex) {
            log.warn("[三级质控] 整改留痕写入失败 recordId={}", record.getId(), ex);
        }
    }

    /**
     * 整改待办：投给病历书写医生本人（不是投给角色池——只有经治医生能改这份病历）。
     * 消息业务 id 挂病历 id，医生在待办里就地改完提交即闭环（closeTodoByBiz 在本类 submitOverdueRecord 收尾处调用）。
     */
    private void notifyDoctorRework(BizMedicalRecord record, BizRecordQcFlow flow, RecordQcFlowReturnDTO dto) {
        if (record.getDoctorId() == null) {
            return;
        }
        try {
            MessagePayloadVO payload = new MessagePayloadVO();
            payload.setPatientName(record.getPatientName());
            payload.setRecordNo(record.getRecordNo());
            payload.setRecordId(record.getId());
            payload.setPatientId(record.getPatientId());
            payload.setOpinion(flow.getReturnReason());
            payload.setRequirement(dto.getRequirement());
            payload.setDeadline(dto.getReturnDeadline() == null ? null : dto.getReturnDeadline().toString());
            String title = "病历质控退回整改：" + record.getPatientName();
            String content = "缺陷：" + nullToDash(dto.getDefectDetail())
                    + "；整改要求：" + nullToDash(dto.getRequirement())
                    + (dto.getReturnDeadline() == null ? "" : "；截止 " + dto.getReturnDeadline())
                    + "。请在待办内改完提交。";
            sysMessageService.sendSystemMessage(record.getDoctorId(), record.getDoctorName(), title, content,
                    BizTypeEnum.EMR_REWORK.getType(), record.getId(), "urgent",
                    JSONUtil.toJsonStr(payload), 0);
        } catch (Exception ex) {
            // 消息投递失败不回滚退回动作：病历已经转待整改，医生在「我的就诊」里也看得到
            log.warn("[三级质控] 整改待办投递失败 recordId={}", record.getId(), ex);
        }
    }

    private String nullToDash(String value) {
        return StringUtils.isBlank(value) ? "未填写" : value;
    }

    private boolean isRecordReworking(Long recordId) {
        BizMedicalRecord record = bizMedicalRecordMapper.selectById(recordId);
        return record != null && Objects.equals(RecordStatusEnum.REWORK.getCode(), record.getRecordStatus());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resubmit(RecordQcFlowOpinionDTO dto) {
        BizRecordQcFlow flow = lockAndCheck(dto.getFlowId());
        if (flow.getFlowStatus() != RecordQcFlowStatusEnum.REWORKING.getCode()) {
            throw new BusinessException("当前状态（" + RecordQcFlowStatusEnum.getLabelOrUnknown(flow.getFlowStatus())
                    + "）不是整改中，无需整改提交");
        }
        // 门诊病历的「整改完成」以医生重新提交病历为准（EmrServiceImpl#submitOverdueRecord 里连带把流转单送回原级），
        // 质控员在这里单点提交会出现「流转单回科室待审、病历还是待整改」两处事实不一致。
        if (QcRecordSourceEnum.OUTPATIENT.getCode().equals(flow.getRecordSource())
                && isRecordReworking(flow.getRecordId())) {
            throw new BusinessException("该病历仍在待整改，须由书写医生改完提交，提交后流转单自动回到原级重审");
        }

        flow.setFlowStatus(statusOfLevel(flow.getReturnLevel() == null ? RecordQcLevelEnum.DEPT.getCode() : flow.getReturnLevel()));
        flow.setCurrentLevel(flow.getReturnLevel() == null ? RecordQcLevelEnum.DEPT.getCode() : flow.getReturnLevel());
        flow.setUpdateBy(UserUtils.getCurrentUser().getRealName());
        bizRecordQcFlowMapper.updateById(flow);

        insertAction(flow.getId(), RecordQcLevelEnum.DEPT.getCode(), RecordQcActionEnum.RESUBMIT.getCode(), dto.getOpinion(), null, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void finalApprove(RecordQcFlowFinalDTO dto) {
        BizRecordQcFlow flow = lockAndCheck(dto.getFlowId());
        requireReviewStage(flow);
        if (flow.getCurrentLevel() != RecordQcLevelEnum.MEDAFFAIRS.getCode()) {
            throw new BusinessException("当前停留级（" + RecordQcLevelEnum.getLabelOrUnknown(flow.getCurrentLevel())
                    + "）不是医务处，不能终审");
        }

        // 终审评分以机器分为基线：机器已扣的缺陷不能靠人工加分补回来。
        // 未填则直接沿用机器分（不再允许「空着不表态」），填高了报错并给出口（质控单上标已忽略后重跑）
        Integer baseScore = flow.getBaseScore();
        Integer finalScore = dto.getFinalScore();
        if (baseScore != null) {
            if (finalScore == null) {
                finalScore = baseScore;
            } else if (finalScore > baseScore) {
                throw new BusinessException(400, "终审评分（" + finalScore + " 分）不能高于机器质控得分（" + baseScore
                        + " 分）：机器已扣的缺陷不能靠人工加分补回来；确属机器误判，请先在质控单上把该条标记为已忽略后重跑");
            }
        }

        flow.setFlowStatus(RecordQcFlowStatusEnum.FINAL_APPROVED.getCode());
        flow.setGrade(dto.getGrade());
        flow.setFinalScore(finalScore);
        flow.setFinalOpinion(dto.getFinalOpinion());
        flow.setUpdateBy(UserUtils.getCurrentUser().getRealName());
        bizRecordQcFlowMapper.updateById(flow);

        // 评分改动进时间线：谁把机器 88 分调成 80 分得说得清
        String finalOpinion = dto.getFinalOpinion();
        if (baseScore != null) {
            int cut = baseScore - finalScore;
            String line = "机器分 " + baseScore + " → 终审分 " + finalScore
                    + (cut == 0 ? "（未调整）" : "（调减 " + cut + " 分）");
            finalOpinion = StringUtils.isBlank(finalOpinion) ? line : finalOpinion.trim() + "；" + line;
        }

        insertAction(flow.getId(), RecordQcLevelEnum.MEDAFFAIRS.getCode(), RecordQcActionEnum.FINAL.getCode(),
                finalOpinion, null, null);

        // 闭环：终审定级即视为该张机器质控单已处理，否则二级质控单永远挂在「待处理」
        // （改造前 7515 张里 7497 张从未关过）。只翻状态，不动 score/error_count —— 机器的判定是留痕事实。
        if (flow.getBaseQcId() != null) {
            BizQualityControl qc = bizQualityControlMapper.selectById(flow.getBaseQcId());
            if (qc != null && qc.getQcStatus() != null && qc.getQcStatus() != RuleCheckStatusEnum.HANDLED.getCode()) {
                qc.setQcStatus(RuleCheckStatusEnum.HANDLED.getCode());
                bizQualityControlMapper.updateById(qc);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addManualIssue(RecordQcFlowIssueDTO dto) {
        BizRecordQcFlow flow = lockAndCheck(dto.getFlowId());
        // 终态已在 lockAndCheck 拦掉；整改中也能补录（退回前把人查出来的问题一起写清）

        BizQualityControlIssue issue = new BizQualityControlIssue();
        issue.setQcId(flow.getBaseQcId());
        issue.setRecordSource(flow.getRecordSource());
        issue.setRecordId(flow.getRecordId());
        issue.setPatientId(flow.getPatientId());
        issue.setRuleCode(StringUtils.isBlank(dto.getRuleCode()) ? null : dto.getRuleCode().trim());
        issue.setRuleName(dto.getRuleName().trim());
        issue.setDimension(dto.getDimension());
        issue.setSeverity(dto.getSeverity());
        issue.setDeduct(dto.getDeduct() != null ? dto.getDeduct() : deductOf(dto.getSeverity()));
        issue.setFieldName(dto.getFieldName());
        // 写库文本先按列宽截断：原文粘贴超长会 Data too long 把「补一条缺陷」干成 500
        issue.setErrorDetail(cut(dto.getErrorDetail(), 500));
        issue.setSuggestion(cut(dto.getSuggestion(), 500));
        issue.setEvidence(cut(dto.getEvidence(), 200));
        issue.setSource(QcIssueSourceEnum.MANUAL.getCode());
        issue.setFlowId(flow.getId());
        issue.setFlowLevel(flow.getCurrentLevel());
        bizQualityControlIssueMapper.insert(issue);

        insertAction(flow.getId(), flow.getCurrentLevel(), RecordQcActionEnum.ADD_ISSUE.getCode(),
                dto.getRuleName() + "：" + dto.getErrorDetail(), dto.getErrorDetail(), dto.getSuggestion());
    }

    @Override
    public PageResult<RecordQcFlowVO> page(RecordQcFlowPageQueryDTO q) {
        Page<RecordQcFlowVO> page = bizRecordQcFlowMapper.selectFlowPage(
                new Page<>(q.getPageNum(), q.getPageSize()),
                q.getFlowNo(), q.getFlowStatus(), q.getCurrentLevel(), q.getRecordSource(),
                deptScopeService.scopedDeptIds(null), q.getKeyword());
        page.getRecords().forEach(this::decorate);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), page.getRecords());
    }

    @Override
    public RecordQcFlowVO getDetailById(Long id) {
        RecordQcFlowVO vo = bizRecordQcFlowMapper.selectFlowById(id);
        if (vo == null) {
            throw new BusinessException("流转单不存在或已删除");
        }
        deptScopeService.assertDeptAccessible(vo.getDeptId());
        decorate(vo);
        vo.setIssues(loadIssues(vo.getId(), vo.getBaseQcId()));
        return vo;
    }

    @Override
    public List<RecordQcFlowActionVO> listActions(Long flowId) {
        BizRecordQcFlow flow = bizRecordQcFlowMapper.selectById(flowId);
        if (flow != null) {
            deptScopeService.assertDeptAccessible(flow.getDeptId());
        }
        List<BizRecordQcFlowAction> list = bizRecordQcFlowActionMapper.selectList(
                new LambdaQueryWrapper<BizRecordQcFlowAction>()
                        .eq(BizRecordQcFlowAction::getFlowId, flowId)
                        .eq(BizRecordQcFlowAction::getDelFlag, 0)
                        .orderByAsc(BizRecordQcFlowAction::getActionTime)
                        .orderByAsc(BizRecordQcFlowAction::getId));
        return list.stream().map(this::toActionVO).toList();
    }

    // 私有

    private String nextFlowNo() {
        return redisSequenceService.generateRecordQcFlowNo();
    }

    /**
     * 取该病历最近一张机器质控单（结诊自动/定时补扫/人工触发都算，按质控时间倒序取最新）
     */
    private BizQualityControl latestQc(Long recordId, String recordSource) {
        return bizQualityControlMapper.selectOne(
                new LambdaQueryWrapper<BizQualityControl>()
                        .eq(BizQualityControl::getRecordId, recordId)
                        .eq(BizQualityControl::getRecordSource, recordSource)
                        .eq(BizQualityControl::getDelFlag, 0)
                        .orderByDesc(BizQualityControl::getQcTime)
                        .orderByDesc(BizQualityControl::getId)
                        .last("LIMIT 1"));
    }

    /**
     * 机器缺陷摘要：按规则名归并计数，取前三条（详情页抬头一眼看到主要毛病）
     */
    private String qcSummary(Long qcId) {
        List<BizQualityControlIssue> issues = bizQualityControlIssueMapper.selectList(
                new LambdaQueryWrapper<BizQualityControlIssue>()
                        .eq(BizQualityControlIssue::getQcId, qcId)
                        .orderByDesc(BizQualityControlIssue::getDeduct)
                        .orderByAsc(BizQualityControlIssue::getRuleCode));
        if (issues.isEmpty()) {
            return null;
        }
        Map<String, Integer> byName = new LinkedHashMap<>();
        for (BizQualityControlIssue i : issues) {
            byName.merge(StringUtils.defaultIfBlank(i.getRuleName(), "未命名规则"), 1, Integer::sum);
        }
        String text = byName.entrySet().stream().limit(3)
                .map(e -> e.getValue() > 1 ? e.getKey() + " x" + e.getValue() : e.getKey())
                .collect(Collectors.joining("；"));
        return cut(text, 500);
    }

    /**
     * 该流转单的缺陷清单：机器命中的（随 base_qc_id）+ 各级人工补录的（随 flow_id），混排一个列表
     */
    private List<QcIssueVO> loadIssues(Long flowId, Long baseQcId) {
        LambdaQueryWrapper<BizQualityControlIssue> w = new LambdaQueryWrapper<>();
        if (baseQcId != null) {
            w.and(x -> x.eq(BizQualityControlIssue::getQcId, baseQcId).or().eq(BizQualityControlIssue::getFlowId, flowId));
        } else {
            w.eq(BizQualityControlIssue::getFlowId, flowId);
        }
        w.orderByAsc(BizQualityControlIssue::getSource)
                .orderByDesc(BizQualityControlIssue::getDeduct)
                .orderByAsc(BizQualityControlIssue::getId);
        return bizQualityControlIssueMapper.selectList(w).stream().map(this::toIssueVO).toList();
    }

    private QcIssueVO toIssueVO(BizQualityControlIssue i) {
        QcIssueVO vo = new QcIssueVO();
        vo.setId(i.getId());
        vo.setQcId(i.getQcId());
        vo.setQcNo(i.getQcNo());
        vo.setRecordSource(i.getRecordSource());
        vo.setRecordId(i.getRecordId());
        vo.setPatientId(i.getPatientId());
        vo.setRuleCode(i.getRuleCode());
        vo.setRuleName(i.getRuleName());
        vo.setDimension(i.getDimension());
        vo.setDimensionText(QcDimensionEnum.getLabel(i.getDimension()));
        vo.setSeverity(i.getSeverity());
        vo.setSeverityText(QcSeverityEnum.getLabel(i.getSeverity()));
        vo.setDeduct(i.getDeduct());
        vo.setFieldName(i.getFieldName());
        vo.setErrorDetail(i.getErrorDetail());
        vo.setSuggestion(i.getSuggestion());
        vo.setEvidence(i.getEvidence());
        vo.setSource(i.getSource());
        vo.setSourceText(QcIssueSourceEnum.getLabel(i.getSource()));
        vo.setFlowLevel(i.getFlowLevel());
        return vo;
    }

    /**
     * 人工补录未填扣分时按严重度取值（与引擎同一口径，不在调用侧另立一套）
     */
    private int deductOf(Integer severity) {
        QcSeverityEnum item = QcSeverityEnum.fromCode(severity);
        return item == null ? 0 : item.getDeduct();
    }

    /**
     * 按列宽截断（写库文本统一走这里，禁止 DTO 上加 @Size 把超长粘贴变成 400）
     */
    private String cut(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() <= max ? text : text.substring(0, max);
    }

    private void insertAction(Long flowId, int level, int action,
                              String opinion, String defectDetail, String requirement) {
        BizRecordQcFlowAction a = new BizRecordQcFlowAction();
        a.setFlowId(flowId);
        a.setLevel(level);
        a.setAction(action);
        a.setOpinion(opinion);
        a.setDefectDetail(defectDetail);
        a.setRequirement(requirement);
        a.setOperatorId(UserUtils.getCurrentUser().getEmployeeId());
        a.setOperatorName(UserUtils.getCurrentUser().getRealName());
        a.setActionTime(TimeUtil.nowSeconds());
        bizRecordQcFlowActionMapper.insert(a);
    }

    /**
     * 取流转单（行锁）并校验存在
     */
    private BizRecordQcFlow lockAndCheck(Long flowId) {
        BizRecordQcFlow flow = bizRecordQcFlowMapper.selectByIdForUpdate(flowId);
        if (flow == null) {
            throw new BusinessException("流转单不存在或已删除");
        }
        // 流转写操作与查询同口径收口：别的科室流转单拿 id 也推不动
        deptScopeService.assertDeptAccessible(flow.getDeptId());
        if (flow.getFlowStatus() == RecordQcFlowStatusEnum.FINAL_APPROVED.getCode()) {
            throw new BusinessException("流转已终审通过（终态），不能再操作");
        }
        return flow;
    }

    /**
     * 校验处于三个待审级之一
     */
    private void requireReviewStage(BizRecordQcFlow flow) {
        int s = flow.getFlowStatus();
        if (s != RecordQcFlowStatusEnum.DEPT_PENDING.getCode() && s != RecordQcFlowStatusEnum.ARCHIVE_PENDING.getCode() && s != RecordQcFlowStatusEnum.MEDAFFAIRS_PENDING.getCode()) {
            throw new BusinessException("当前状态（" + RecordQcFlowStatusEnum.getLabelOrUnknown(s) + "）不允许该操作");
        }
    }

    private int statusOfLevel(int level) {
        if (level == RecordQcLevelEnum.DEPT.getCode()) {
            return RecordQcFlowStatusEnum.DEPT_PENDING.getCode();
        }
        if (level == RecordQcLevelEnum.ARCHIVE.getCode()) {
            return RecordQcFlowStatusEnum.ARCHIVE_PENDING.getCode();
        }
        if (level == RecordQcLevelEnum.MEDAFFAIRS.getCode()) {
            return RecordQcFlowStatusEnum.MEDAFFAIRS_PENDING.getCode();
        }
        throw new BusinessException("未知级别 " + level);
    }

    private int levelOfStatus(int status) {
        if (status == RecordQcFlowStatusEnum.DEPT_PENDING.getCode()) {
            return RecordQcLevelEnum.DEPT.getCode();
        }
        if (status == RecordQcFlowStatusEnum.ARCHIVE_PENDING.getCode()) {
            return RecordQcLevelEnum.ARCHIVE.getCode();
        }
        if (status == RecordQcFlowStatusEnum.MEDAFFAIRS_PENDING.getCode()) {
            return RecordQcLevelEnum.MEDAFFAIRS.getCode();
        }
        throw new BusinessException("未知状态 " + status);
    }

    private RecordQcFlowActionVO toActionVO(BizRecordQcFlowAction a) {
        RecordQcFlowActionVO vo = new RecordQcFlowActionVO();
        vo.setId(a.getId());
        vo.setFlowId(a.getFlowId());
        vo.setLevel(a.getLevel());
        vo.setAction(a.getAction());
        vo.setOpinion(a.getOpinion());
        vo.setDefectDetail(a.getDefectDetail());
        vo.setRequirement(a.getRequirement());
        vo.setOperatorId(a.getOperatorId());
        vo.setOperatorName(a.getOperatorName());
        vo.setActionTime(a.getActionTime());
        vo.setLevelText(RecordQcLevelEnum.getLabel(a.getLevel()));
        vo.setActionText(RecordQcActionEnum.getLabel(a.getAction()));
        return vo;
    }

    private RecordQcFlowVO decorate(RecordQcFlowVO vo) {
        if (vo == null) {
            return null;
        }
        vo.setFlowStatusText(RecordQcFlowStatusEnum.getLabel(vo.getFlowStatus()));
        vo.setCurrentLevelText(RecordQcLevelEnum.getLabel(vo.getCurrentLevel()));
        vo.setReturnLevelText(RecordQcLevelEnum.getLabel(vo.getReturnLevel()));
        vo.setGradeText(RecordQcGradeEnum.getLabel(vo.getGrade()));
        vo.setRecordSourceText(QcRecordSourceEnum.getLabel(vo.getRecordSource()));
        return vo;
    }
}
