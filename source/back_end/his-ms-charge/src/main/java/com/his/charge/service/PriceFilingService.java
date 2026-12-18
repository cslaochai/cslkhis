package com.his.charge.service;

import com.his.charge.dto.PriceFilingPublishDTO;
import com.his.charge.dto.PriceFilingQueryDTO;
import com.his.charge.dto.PriceFilingUpsertDTO;
import com.his.charge.vo.PriceFilingVO;
import com.his.common.base.PageResult;

/**
 * 市场调节价备案与公示服务。
 *
 * <p>适用对象：体检套餐、特需服务、自主定价的诊疗项目。规矩是三步——
 * 登记备案（拿到机关回执）→ 对外公示（≥7 个工作日）→ 期满生效（锁价 12 个月）。
 */
public interface PriceFilingService {

    /**
     * 备案件分页
     */
    PageResult<PriceFilingVO> listPage(PriceFilingQueryDTO queryDTO);

    /**
     * 备案件详情
     */
    PriceFilingVO detail(Long id);

    /**
     * 备案登记：新建备案件并置「已备案」，财务复核置「待复核」，锁价 12 个月
     */
    Long save(PriceFilingUpsertDTO dto);

    /**
     * 提交财务复核：启动复核流程（财务科负责人审批），复核通过才允许公示
     */
    void submitReview(Long id);

    /**
     * 公示：登记公示渠道与公示期，置「公示中」（须财务复核已通过）
     */
    void publish(PriceFilingPublishDTO dto);

    /**
     * 公示期满置「已生效」
     */
    void effect(Long id);

    /**
     * 作废备案件：置「已失效」（价格调整或套餐下线时用）
     */
    void expire(Long id, String remark);
}