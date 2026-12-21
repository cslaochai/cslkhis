package com.his.spi.service;

import com.his.spi.vo.DeptSuggestVO;
import com.his.spi.vo.TriageSymptomBriefVO;

import java.util.List;

/**
 * 就诊科室指引端口：按主诉给建议科室。
 *
 * <p>实现宿主是导诊规则表 biz_triage_rule 所在的 app 模块（患者端与院内窗口共用同一份词表，
 * 两处口径必须一致：同一个人问同一个主诉，小程序和窗口给的科室不能不一样）。
 *
 * <p>纯规则匹配（关键词包含 + 权重/急症排序），不依赖任何模型服务。
 */
public interface TriageSuggestFacadeService {

    /**
     * 按主诉推荐科室。
     *
     * @param description 主诉/症状描述（患者或窗口人员的原话）
     * @return 最多 3 条建议，急症排在最前；未命中返回空列表（不瞎推一个科）
     */
    List<DeptSuggestVO> recommend(String description);

    /**
     * 常见症状快捷标签（不含急症词）。
     */
    List<TriageSymptomBriefVO> hotSymptoms();
}
