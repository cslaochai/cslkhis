package com.his.app.service.impl;


import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.util.NumUtil;
import com.his.spi.dto.AppointQueryDTO;
import com.his.common.util.TextUtil;
import com.his.app.entity.BizTriageRule;
import com.his.app.mapper.BizTriageRuleMapper;
import com.his.app.support.TriageRuleMatcher;
import com.his.app.service.MiniDirectoryService;
import com.his.app.service.MiniTriageService;
import com.his.app.vo.MiniTriageDeptVO;
import com.his.app.vo.TriageSymptomVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 患者端智能导诊实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MiniTriageServiceImpl extends ServiceImpl<BizTriageRuleMapper, BizTriageRule> implements MiniTriageService {

    /**
     * 最多推荐几个科室（给太多等于没推荐）
     */
    private static final int MAX_RESULT = 3;

    private final BizTriageRuleMapper bizTriageRuleMapper;
    private final MiniDirectoryService miniDirectoryService;

    @Override
    public List<MiniTriageDeptVO> recommend(String description) {
        if (!TextUtil.hasText(description)) {
            return List.of();
        }
        String text = description.trim();
        List<BizTriageRule> hit = enabledRules().stream()
                .filter(r -> TriageRuleMatcher.matches(r, text))
                .toList();
        if (hit.isEmpty()) {
            // 不瞎推一个科：返回空，前端引导患者点常见症状标签或自行选科室
            log.info("[智能导诊] 未命中任何规则，主诉长度={}", text.length());
            return List.of();
        }
        // 去重 + 排序口径与院内挂号弹框共用 TriageRuleMatcher（同一个人同一主诉，两边给的科室必须一致）
        return TriageRuleMatcher.pickTop(hit, MAX_RESULT).stream()
                .map(this::toDeptVO)
                .toList();
    }

    @Override
    public List<TriageSymptomVO> hotSymptoms() {
        Map<String, TriageSymptomVO> map = new LinkedHashMap<>();
        enabledRules().stream()
                // 急症不让患者当普通症状点：它是命中后的提示，不是入口
                .filter(r -> !Integer.valueOf(1).equals(r.getUrgentFlag()))
                .sorted(Comparator.comparing(r -> NumUtil.orZero(r.getSortOrder())))
                .forEach(r -> map.putIfAbsent(r.getSymptomCode(), toSymptomVO(r)));
        return new ArrayList<>(map.values());
    }

    // 私有

    private List<BizTriageRule> enabledRules() {
        return bizTriageRuleMapper.selectList(new LambdaQueryWrapper<BizTriageRule>()
                .eq(BizTriageRule::getStatus, 1)
                .orderByAsc(BizTriageRule::getSortOrder)
                .orderByAsc(BizTriageRule::getId));
    }

    /**
     * 关键词命中与排序口径已上提到 {@link TriageRuleMatcher}（院内挂号弹框共用），本类不再各写一份。
     */

    private MiniTriageDeptVO toDeptVO(BizTriageRule r) {
        MiniTriageDeptVO vo = new MiniTriageDeptVO();
        vo.setDeptId(r.getDeptId());
        vo.setDeptName(r.getDeptName());
        vo.setSymptomName(r.getSymptomName());
        vo.setUrgent(NumUtil.orZero(r.getUrgentFlag()));
        vo.setAdvice(r.getAdvice());
        vo.setWeight(NumUtil.orZero(r.getWeight()));
        vo.setBookableCount(countBookable(r.getDeptId()));
        return vo;
    }

    /**
     * 该科室可约号源数（可约 = 开了预约池且池内还有余号，口径与挂号页一致）。
     *
     * <p>查不到时返回 -1（前端不显示）而不是 0：把「没查到」说成「没号」会让患者以为这家医院看不了，
     * 与 {@code BizLabResultVO.abnormalFlagText} 里「未判定不能显示成正常」是同一个道理。
     */
    private int countBookable(Long deptId) {
        try {
            AppointQueryDTO query = new AppointQueryDTO();
            query.setDeptId(deptId);
            return (int) miniDirectoryService.schedules(query).stream()
                    .filter(s -> Integer.valueOf(1).equals(s.getIsAppointment()))
                    .filter(s -> NumUtil.orZero(s.getAppointmentSource()) - NumUtil.orZero(s.getUsedAppointmentSource()) > 0)
                    .count();
        } catch (Exception e) {
            log.warn("[智能导诊] 号源余量查询失败 deptId={} err={}", deptId, e.getMessage());
            return -1;
        }
    }

    private TriageSymptomVO toSymptomVO(BizTriageRule r) {
        TriageSymptomVO vo = new TriageSymptomVO();
        vo.setSymptomCode(r.getSymptomCode());
        vo.setSymptomName(r.getSymptomName());
        return vo;
    }

}
