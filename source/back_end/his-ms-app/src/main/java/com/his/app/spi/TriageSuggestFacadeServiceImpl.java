package com.his.app.spi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.app.entity.BizTriageRule;
import com.his.app.mapper.BizTriageRuleMapper;
import com.his.app.support.TriageRuleMatcher;
import com.his.common.util.NumUtil;
import com.his.common.util.TextUtil;
import com.his.spi.service.TriageSuggestFacadeService;
import com.his.spi.vo.DeptSuggestVO;
import com.his.spi.vo.TriageSymptomBriefVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 就诊科室指引端口的实现（导诊规则表的宿主模块）。
 *
 * <p>只注入规则表 mapper：端口实现必须是叶子，不注入本模块的编排 Service，
 * 否则门诊一侧依赖它就被拖进整张 app 服务图（见 AGENTS §5）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TriageSuggestFacadeServiceImpl implements TriageSuggestFacadeService {

    /**
     * 最多推荐几个科室（给太多等于没推荐）
     */
    private static final int MAX_RESULT = 3;

    private final BizTriageRuleMapper bizTriageRuleMapper;

    @Override
    public List<DeptSuggestVO> recommend(String description) {
        if (!TextUtil.hasText(description)) {
            return List.of();
        }
        String text = description.trim();
        List<BizTriageRule> hit = enabledRules().stream()
                .filter(r -> TriageRuleMatcher.matches(r, text))
                .toList();
        if (hit.isEmpty()) {
            // 不瞎推一个科：窗口人员据此知道「系统也没谱」，应让患者去导诊台或自行选科
            log.info("[科室指引] 未命中任何规则，主诉长度={}", text.length());
            return List.of();
        }
        return TriageRuleMatcher.pickTop(hit, MAX_RESULT).stream().map(this::toDeptVO).toList();
    }

    @Override
    public List<TriageSymptomBriefVO> hotSymptoms() {
        Map<String, TriageSymptomBriefVO> map = new LinkedHashMap<>();
        enabledRules().stream()
                // 急症不让窗口人员当普通症状点：它是命中后的红色提示，不是入口
                .filter(r -> !Integer.valueOf(1).equals(r.getUrgentFlag()))
                .sorted(Comparator.comparing(r -> NumUtil.orZero(r.getSortOrder())))
                .forEach(r -> map.putIfAbsent(r.getSymptomCode(), toSymptomVO(r)));
        return new ArrayList<>(map.values());
    }

    private List<BizTriageRule> enabledRules() {
        return bizTriageRuleMapper.selectList(new LambdaQueryWrapper<BizTriageRule>()
                .eq(BizTriageRule::getStatus, 1)
                .orderByAsc(BizTriageRule::getSortOrder)
                .orderByAsc(BizTriageRule::getId));
    }

    private DeptSuggestVO toDeptVO(BizTriageRule r) {
        DeptSuggestVO vo = new DeptSuggestVO();
        vo.setRuleId(r.getId());
        vo.setSymptomName(r.getSymptomName());
        vo.setDeptId(r.getDeptId());
        vo.setDeptName(r.getDeptName());
        vo.setUrgent(NumUtil.orZero(r.getUrgentFlag()));
        vo.setAdvice(r.getAdvice());
        vo.setWeight(NumUtil.orZero(r.getWeight()));
        return vo;
    }

    private TriageSymptomBriefVO toSymptomVO(BizTriageRule r) {
        TriageSymptomBriefVO vo = new TriageSymptomBriefVO();
        vo.setSymptomCode(r.getSymptomCode());
        vo.setSymptomName(r.getSymptomName());
        return vo;
    }
}
