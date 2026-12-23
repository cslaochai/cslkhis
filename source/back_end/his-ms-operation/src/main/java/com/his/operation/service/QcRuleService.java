package com.his.operation.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.operation.dto.QcRulePageQueryDTO;
import com.his.operation.dto.QcRuleStatusUpsertDTO;
import com.his.operation.dto.QcRuleTermPageQueryDTO;
import com.his.operation.dto.QcRuleTermUpsertDTO;
import com.his.operation.dto.QcRuleUpsertDTO;
import com.his.operation.vo.QcRuleDetailVO;
import com.his.operation.vo.QcRuleListVO;
import com.his.operation.vo.QcRuleTermVO;

/**
 * 临床规则维护（{@code biz_qc_rule} 规则主档 + {@code biz_qc_rule_term} 词表）。
 *
 * <p>规则由医务科维护：性别限定、适应证限定、年龄限定这类"这台手术该不该开在这个病人身上"
 * 的规则属医疗技术准入管理范围；病案质控员只读巡检。写入权限收在 {@code ipd:qcRule:edit}。
 */
public interface QcRuleService {

    /**
     * 规则分页（编码/名称/匹配词关键词 + 分类 + 状态）。
     */
    IPage<QcRuleListVO> listPage(QcRulePageQueryDTO query);

    /**
     * 规则详情（主档 + 全部词表，含停用词）。
     */
    QcRuleDetailVO getDetailById(Long id);

    /**
     * 规则新增/修改，返回主键。
     */
    Long upsert(QcRuleUpsertDTO dto);

    /**
     * 规则启停。
     */
    void updateStatus(QcRuleStatusUpsertDTO dto);

    /**
     * 某规则下的词表分页。
     */
    IPage<QcRuleTermVO> termListPage(QcRuleTermPageQueryDTO query);

    /**
     * 词表新增/修改，返回主键。
     */
    Long termUpsert(QcRuleTermUpsertDTO dto);

    /**
     * 词表删除（逻辑删；词表无唯一键，不留物理行）。
     */
    void termDeleteById(Long id);
}