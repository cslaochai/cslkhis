package com.his.pharmacy.spi;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.common.enums.BizTypeEnum;
import com.his.common.enums.CssdDemandStatusEnum;
import com.his.common.enums.EnableStatusEnum;
import com.his.common.util.DateFormats;
import com.his.common.util.TextUtil;
import com.his.pharmacy.entity.BizCssdDemand;
import com.his.pharmacy.entity.BizCssdPackTemplate;
import com.his.pharmacy.mapper.BizCssdDemandMapper;
import com.his.pharmacy.mapper.BizCssdPackTemplateMapper;
import com.his.spi.dto.CssdDemandGenerateDTO;
import com.his.spi.service.CssdDemandFacadeService;
import com.his.spi.service.OperationCatalogFacadeService;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.service.SysMessageService;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.EmployeeBriefVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 器械包需求端口实现（宿主：消毒供应域）。
 *
 * <p>职责只有一件：把手术域传来的「这台手术、这个术式」翻译成供应室看得懂的备包任务。
 * 包里装什么、怎么灭菌、哪台灭菌器，全部留在这张单后面的周转流程里，端口不碰。
 *
 * <p>端口实现不注入本模块编排 Service（{@code CssdServiceImpl}），只碰满足需求单所需的
 * mapper 与跨模块端口 —— 手术模块调一次不该把整张消毒供应服务图拖进它的 Bean 依赖里。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CssdDemandFacadeServiceImpl implements CssdDemandFacadeService {

    /** 供应室流转岗（与 CssdServiceImpl 同源：能配包/灭菌/发放的人，才该收到备包待办） */
    private static final String CSSD_EDIT_PERMISSION = "asset:cssd:edit";
    private static final String SYSTEM_ADMIN_ROLE_CODE = "10012";
    private static final DateTimeFormatter PLAN_TIME_FMT = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    private final BizCssdDemandMapper bizCssdDemandMapper;
    private final BizCssdPackTemplateMapper bizCssdPackTemplateMapper;
    private final OperationCatalogFacadeService operationCatalogFacadeService;
    private final SysMessageService sysMessageService;
    private final SystemFacadeService systemFacadeService;
    private final RedisSequenceService redisSequenceService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int generateByApply(CssdDemandGenerateDTO dto) {
        if (dto == null || dto.getApplyId() == null) {
            return 0;
        }
        // 幂等：同一台手术已有未取消的需求单就跳过。重排、二次定版都会再调一次，不能越定版越多包。
        long existing = bizCssdDemandMapper.selectCount(new LambdaQueryWrapper<BizCssdDemand>()
                .eq(BizCssdDemand::getApplyId, dto.getApplyId())
                .ne(BizCssdDemand::getStatus, CssdDemandStatusEnum.CANCELLED.getCode())
                .eq(BizCssdDemand::getDelFlag, 0));
        if (existing > 0) {
            return 0;
        }
        String templateCodes = TextUtil.hasText(dto.getPlannedOperationCode())
                ? operationCatalogFacadeService.packTemplateIdsOf(dto.getPlannedOperationCode())
                : null;
        if (!TextUtil.hasText(templateCodes)) {
            // 历史手术单大多只填术式名称、编码为空，按名称兜底再查一次
            templateCodes = operationCatalogFacadeService.packTemplateIdsByName(dto.getPlannedOperationName());
        }
        if (!TextUtil.hasText(templateCodes)) {
            // 术式没挂默认包：不猜一个包塞进去，留一条日志给医务科补配目录
            log.info("[CSSD] 术式未挂默认器械包，跳过需求生成 applyNo={} itemCode={}",
                    dto.getApplyNo(), dto.getPlannedOperationCode());
            return 0;
        }
        List<String> codes = Arrays.stream(templateCodes.split(","))
                .map(String::trim)
                .filter(TextUtil::hasText)
                .distinct()
                .collect(Collectors.toList());
        if (codes.isEmpty()) {
            return 0;
        }
        List<BizCssdPackTemplate> templates = bizCssdPackTemplateMapper.selectList(
                new LambdaQueryWrapper<BizCssdPackTemplate>()
                        .in(BizCssdPackTemplate::getTemplateCode, codes)
                        .eq(BizCssdPackTemplate::getStatus, EnableStatusEnum.ENABLED.getCode())
                        .eq(BizCssdPackTemplate::getDelFlag, 0));
        if (templates.isEmpty()) {
            log.warn("[CSSD] 术式挂的器械包编码在模板里查不到或已停用 applyNo={} codes={}",
                    dto.getApplyNo(), codes);
            return 0;
        }
        // 按目录里写的顺序落单，供应室看到的包顺序与术式配置一致
        Map<String, BizCssdPackTemplate> byCode = new LinkedHashMap<>();
        for (String code : codes) {
            templates.stream()
                    .filter(t -> code.equals(t.getTemplateCode()))
                    .findFirst()
                    .ifPresent(t -> byCode.put(code, t));
        }
        String groupNo = nextDemandGroupNo();
        List<BizCssdDemand> created = new ArrayList<>();
        for (BizCssdPackTemplate template : byCode.values()) {
            BizCssdDemand demand = new BizCssdDemand();
            demand.setDemandGroupNo(groupNo);
            demand.setApplyId(dto.getApplyId());
            demand.setApplyNo(dto.getApplyNo());
            demand.setAdmissionId(dto.getAdmissionId());
            demand.setPatientId(dto.getPatientId());
            demand.setPatientName(dto.getPatientName());
            demand.setDeptId(dto.getApplyDeptId());
            demand.setDeptName(dto.getApplyDeptName());
            demand.setOperationRoom(dto.getOperationRoom());
            demand.setPlannedOperationName(dto.getPlannedOperationName());
            demand.setPlannedStartTime(dto.getPlannedStartTime());
            demand.setTemplateId(template.getId());
            demand.setTemplateCode(template.getTemplateCode());
            demand.setPackName(template.getPackName());
            demand.setQty(1);
            demand.setStatus(CssdDemandStatusEnum.PENDING_PREP.getCode());
            bizCssdDemandMapper.insert(demand);
            created.add(demand);
        }
        sendDemandTodo(groupNo, dto, created);
        log.info("[CSSD] 排台带出器械包需求 applyNo={} groupNo={} packs={}",
                dto.getApplyNo(), groupNo, created.size());
        return created.size();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int cancelByApply(Long applyId, String reason) {
        if (applyId == null) {
            return 0;
        }
        // 只撤「还没到台上」的：已签收的包已经在手术间用了，撤单会让回收单找不着来处
        List<BizCssdDemand> pending = bizCssdDemandMapper.selectList(new LambdaQueryWrapper<BizCssdDemand>()
                .eq(BizCssdDemand::getApplyId, applyId)
                .in(BizCssdDemand::getStatus,
                        CssdDemandStatusEnum.PENDING_PREP.getCode(),
                        CssdDemandStatusEnum.PREPARED.getCode(),
                        CssdDemandStatusEnum.ISSUED.getCode())
                .eq(BizCssdDemand::getDelFlag, 0));
        if (pending.isEmpty()) {
            return 0;
        }
        String cancelReason = TextUtil.hasText(reason) ? reason.trim() : "手术停台";
        if (cancelReason.length() > 200) {
            cancelReason = cancelReason.substring(0, 200);
        }
        for (BizCssdDemand demand : pending) {
            demand.setStatus(CssdDemandStatusEnum.CANCELLED.getCode());
            demand.setCancelReason(cancelReason);
            bizCssdDemandMapper.updateById(demand);
        }
        pending.stream().map(BizCssdDemand::getDemandGroupNo).filter(TextUtil::hasText).distinct()
                .forEach(groupNo -> closeGroupTodo(groupNo));
        log.info("[CSSD] 手术停台撤销器械包需求 applyId={} rows={} reason={}", applyId, pending.size(), cancelReason);
        return pending.size();
    }

    /** 备包待办：投给持 asset:cssd:edit 的供应室岗位，同一台手术多只包只发一条 */
    private void sendDemandTodo(String groupNo, CssdDemandGenerateDTO dto, List<BizCssdDemand> rows) {
        try {
            Long bizId = parseGroupBizId(groupNo);
            if (bizId == null) {
                return;
            }
            List<EmployeeBriefVO> receivers = systemFacadeService.listEmployeesByPermissionExcludingRole(
                    CSSD_EDIT_PERMISSION, SYSTEM_ADMIN_ROLE_CODE);
            if (receivers.isEmpty()) {
                log.warn("[CSSD] 器械包待配包待办未发送：没有具备 {} 权限的供应室岗位 groupNo={}", CSSD_EDIT_PERMISSION, groupNo);
                return;
            }
            String title = "器械包待备：" + TextUtil.trim(dto.getApplyDeptName()) + " " + rows.size() + " 只";
            StringBuilder content = new StringBuilder("手术单 ")
                    .append(dto.getApplyNo())
                    .append("（").append(TextUtil.hasText(dto.getOperationRoom()) ? dto.getOperationRoom() : "未定手术间")
                    .append("）");
            if (dto.getPlannedStartTime() != null) {
                content.append("计划 ").append(dto.getPlannedStartTime().format(PLAN_TIME_FMT)).append(" 开台");
            }
            content.append("，请按术式备包、灭菌后发放至手术间。器械包：")
                    .append(rows.stream().map(BizCssdDemand::getPackName).distinct()
                            .reduce((a, b) -> a + "、" + b).orElse(""))
                    .append("。");
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("applyNo", dto.getApplyNo());
            payload.put("patientName", dto.getPatientName());
            payload.put("itemName", dto.getPlannedOperationName());
            payload.put("operationRoom", dto.getOperationRoom());
            payload.put("demandGroupNo", groupNo);
            String payloadJson = JSONUtil.toJsonStr(payload);
            for (EmployeeBriefVO emp : receivers) {
                if (emp.getId() == null) {
                    continue;
                }
                sysMessageService.sendSystemMessage(emp.getId(),
                        TextUtil.hasText(emp.getEmpName()) ? emp.getEmpName() : "供应室",
                        title, content.toString(), BizTypeEnum.CSSD_DEMAND.getType(), bizId,
                        "warning", payloadJson, 0);
            }
        } catch (Exception ex) {
            // 待办投递失败不回滚需求单：包任务已经落库，供应室列表里看得见
            log.warn("[CSSD] 器械包待配包待办发送失败 groupNo={}", groupNo, ex);
        }
    }

    private void closeGroupTodo(String groupNo) {
        Long bizId = parseGroupBizId(groupNo);
        if (bizId == null) {
            return;
        }
        try {
            sysMessageService.closeTodoByBiz(BizTypeEnum.CSSD_DEMAND.getType(), bizId, 1);
        } catch (Exception ex) {
            log.warn("[CSSD] 器械包待配包待办闭环失败 groupNo={}", groupNo, ex);
        }
    }

    /** 需求批次号：yyyyMMdd + 4 位 Redis 流水，纯数字（待办 bizId 直接用它） */
    private String nextDemandGroupNo() {
        String date = LocalDate.now().format(DateFormats.COMPACT_DATE);
        long seq = redisSequenceService.next("cssd_demand") % 10000L;
        return date + String.format("%04d", seq);
    }

    private Long parseGroupBizId(String groupNo) {
        if (!TextUtil.hasText(groupNo) || !groupNo.chars().allMatch(Character::isDigit)) {
            return null;
        }
        try {
            return Long.parseLong(groupNo.trim());
        } catch (NumberFormatException ex) {
            log.warn("[CSSD] 需求批次号超出 Long 范围，跳过待办联动 groupNo={}", groupNo);
            return null;
        }
    }
}
