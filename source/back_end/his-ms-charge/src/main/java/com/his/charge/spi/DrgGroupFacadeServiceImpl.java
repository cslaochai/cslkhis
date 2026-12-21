package com.his.charge.spi;

import com.his.charge.mapper.DrgSimMapper;
import com.his.charge.support.DrgCodes;
import com.his.charge.support.DrgFacts;
import com.his.charge.support.DrgGrouper;
import com.his.charge.support.DrgResultWriter;
import com.his.charge.support.DrgSchemeCache;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.spi.dto.DrgGroupFactsDTO;
import com.his.spi.service.DrgGroupFacadeService;
import com.his.spi.vo.DrgGroupResultVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * DRG 入组端口实现。
 *
 * <p><b>叶子约束</b>：本类只许依赖本模块 mapper 与无跨模块依赖的 support（{@link DrgGrouper} /
 * {@link DrgResultWriter}），不得注入 charge 的编排 Service —— 否则一次「首页保存后重跑入组」
 * 会把整张 charge 服务图拉进 inpatient 事务，实测会造出 Bean 环。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DrgGroupFacadeServiceImpl implements DrgGroupFacadeService {

    private final DrgGrouper drgGrouper;
    private final DrgSchemeCache drgSchemeCache;
    private final DrgResultWriter drgResultWriter;
    private final DrgSimMapper drgSimMapper;

    @Override
    public List<DrgGroupResultVO> group(List<DrgGroupFactsDTO> factsList) {
        if (factsList == null || factsList.isEmpty()) {
            return List.of();
        }
        // 版本在批首取一次：整批必须同一份方案快照，逐条取会让「同一次统计」跨到两个版本上
        String version = drgSchemeCache.getDefaultVersion();
        List<DrgGroupResultVO> out = new ArrayList<>(factsList.size());
        for (DrgGroupFactsDTO facts : factsList) {
            DrgGrouper.GroupResult result = drgGrouper.group(toFacts(facts), version);
            DrgGroupResultVO vo = new DrgGroupResultVO();
            vo.setDrgCode(result.drgCode());
            vo.setGrouped(result.grouped());
            out.add(vo);
        }
        return out;
    }

    /**
     * 首页保存后重跑入组。独立事务：调用方（住院首页保存）在 try-catch 里调本方法，
     * 若并进外层事务，任何异常都会把外层标记 rollback-only，catch 兜不住 ——
     * 结果是「首页保存成功、提交时整笔回滚」。
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public boolean regroupByAdmission(Long admissionId) {
        if (admissionId == null) {
            return false;
        }
        // 在院草稿不重跑：出院时间未落就是「还没出院」，保存一次跑一次没有意义
        if (drgSimMapper.dischargeTimeOfEncounter(admissionId) == null) {
            return false;
        }
        DrgResultWriter.Outcome outcome = drgResultWriter.writeByEncounter(admissionId, null, operatorName());
        if (!outcome.written()) {
            log.info("[DRG分组] admissionId={} {}，跳过分组", admissionId, outcome.skipReason());
            return false;
        }
        return true;
    }

    /**
     * 当前操作人；无登录态（定时补跑/后台调用）兜 system，审计列不允许留空
     */
    private String operatorName() {
        try {
            String name = UserUtils.getCurrentUser().getRealName();
            return TextUtil.hasText(name) ? name : "system";
        } catch (Exception e) {
            return "system";
        }
    }

    /**
     * 编码串的归一与拆分只在这一处发生：跨域传原文，避免调用方各自抄一份比码口径。
     */
    private DrgFacts toFacts(DrgGroupFactsDTO dto) {
        return new DrgFacts(dto.getMainDiag(),
                DrgCodes.split(dto.getMainOperCodes()),
                DrgCodes.split(dto.getOtherDiagCodes()),
                DrgCodes.split(dto.getOtherOperCodes()),
                dto.getGender(), dto.getAge(), dto.getAgeUnit(), dto.getAdmissionWeightG());
    }
}
