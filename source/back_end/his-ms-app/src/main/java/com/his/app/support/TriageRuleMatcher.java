package com.his.app.support;

import com.his.app.entity.BizTriageRule;
import com.his.common.util.NumUtil;
import com.his.common.util.TextUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 导诊规则匹配器：患者端（小程序智能导诊）与院内（挂号弹框就诊科室指引）共用同一份口径。
 *
 * <p>两处必须一致——同一个人用同一个主诉问，小程序和挂号窗口给出的科室不能不一样；
 * 所以匹配与排序只在这里实现一次，两边的 service 都调它，禁止各写一份。
 */
public final class TriageRuleMatcher {

    private TriageRuleMatcher() {
    }

    /**
     * 关键词命中：keywords 顿号分隔，任一命中即算中；未配关键词时退化为症状名包含。
     */
    public static boolean matches(BizTriageRule rule, String text) {
        if (rule == null || !TextUtil.hasText(text)) {
            return false;
        }
        if (!TextUtil.hasText(rule.getKeywords())) {
            return TextUtil.hasText(rule.getSymptomName()) && text.contains(rule.getSymptomName().trim());
        }
        for (String kw : rule.getKeywords().split("、")) {
            if (TextUtil.hasText(kw) && text.contains(kw.trim())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 排序口径：急症优先 → 权重降序 → 排序号升序
     */
    public static int compare(BizTriageRule a, BizTriageRule b) {
        int c = Integer.compare(NumUtil.orZero(b.getUrgentFlag()), NumUtil.orZero(a.getUrgentFlag()));
        if (c != 0) {
            return c;
        }
        c = Integer.compare(NumUtil.orZero(b.getWeight()), NumUtil.orZero(a.getWeight()));
        if (c != 0) {
            return c;
        }
        return Integer.compare(NumUtil.orZero(a.getSortOrder()), NumUtil.orZero(b.getSortOrder()));
    }

    /**
     * 命中结果收口：同一科室被多条规则命中时只留排序最靠前的那条（它带最贴合的推荐理由），
     * 再按口径排序取前 max 条。
     */
    public static List<BizTriageRule> pickTop(List<BizTriageRule> hits, int max) {
        if (hits == null || hits.isEmpty()) {
            return List.of();
        }
        Map<Long, BizTriageRule> best = new LinkedHashMap<>();
        for (BizTriageRule r : hits) {
            BizTriageRule old = best.get(r.getDeptId());
            if (old == null || compare(r, old) < 0) {
                best.put(r.getDeptId(), r);
            }
        }
        List<BizTriageRule> sorted = new ArrayList<>(best.values());
        sorted.sort(TriageRuleMatcher::compare);
        return sorted.size() > max ? sorted.subList(0, max) : sorted;
    }
}
