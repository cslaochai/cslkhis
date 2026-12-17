package com.his.spi.service;

import com.his.spi.vo.ClinicalRuleVO;

/**
 * 可配置临床规则端口：按规则编码取规则定义与限定词。
 *
 * <p>规则表 {@code biz_qc_rule}/{@code biz_qc_rule_term} 由 operation 模块托管，
 * 其他模块（门诊结诊、医保稽核、收费事前校验）一律经本端口取数，
 * 不直连表、不引用实体，规则启停与等级调整在后台改完即生效。
 */
public interface ClinicalRuleFacadeService {

    /**
     * 取单条规则及其限定词。
     *
     * <p>三种返回要分开看：
     * <ul>
     *   <li>规则从未铺底 —— 返回 {@code null}，调用方决定是否用内置兜底（部署未铺底，不应静默失效）；</li>
     *   <li>规则已停用 —— 返回带 {@code status=0} 的对象，调用方应视为"管理员主动关闭"，不再兜底；</li>
     *   <li>规则启用 —— 返回 {@code status=1}，{@code terms} 为空列表而不是 null。</li>
     * </ul>
     *
     * @param ruleCode 规则编码（唯一）
     * @return 规则定义；未铺底返回 {@code null}
     */
    ClinicalRuleVO getRule(String ruleCode);
}
