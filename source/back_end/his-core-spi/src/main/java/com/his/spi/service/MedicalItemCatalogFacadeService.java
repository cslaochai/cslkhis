package com.his.spi.service;

import com.his.spi.vo.ItemCatalogVO;
import com.his.spi.vo.LabItemDetailVO;

import java.util.List;

/**
 * 医技项目目录端口（实现落在 his-ms-medicaltech）：检查项目与检验项目两张字典的读取。
 *
 * <p>只读端口，实现只依赖本模块 mapper（叶子），不牵编排服务。</p>
 */
public interface MedicalItemCatalogFacadeService {

    /**
     * 列出检查 / 检验项目目录。
     *
     * @param itemSource 项目来源（1-检验项目 2-检查项目；为空 = 两张表都返回）
     * @param keyword    关键字（匹配项目编码或名称；为空 = 不过滤）
     * @return 启用状态的项目目录项；两类都为空时返回空列表
     */
    List<ItemCatalogVO> listItems(Integer itemSource, String keyword);

    /**
     * 按检验组合ID批量取单项明细（血常规 15 项、肝功能九项 9 项…）。
     *
     * <p>体检登记预生成结果行与报告按组合展开都用它；没有维护明细的组合返回空，
     * 调用方按「组合即单项」处理。</p>
     *
     * @param laboratoryItemIds 检验组合ID集合（sys_laboratory_item.id）
     * @return 单项明细，按组合ID + 组合内顺序排列
     */
    List<LabItemDetailVO> listLaboratoryDetails(List<Long> laboratoryItemIds);
}
