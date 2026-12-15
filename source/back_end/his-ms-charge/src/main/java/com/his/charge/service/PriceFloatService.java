package com.his.charge.service;

import com.his.charge.dto.PriceFloatApplyDTO;
import com.his.charge.dto.PriceFloatAuditDTO;
import com.his.charge.dto.PriceFloatQueryDTO;
import com.his.charge.dto.PriceFloatRangeDTO;
import com.his.charge.vo.PriceFloatApplyVO;
import com.his.common.base.PageResult;

import java.math.BigDecimal;

/**
 * 调价单服务（价格变更的唯一入口）。
 *
 * <p>链路：省级文件定基准价与浮动区间 → 物价员录入区间 → 提单（直接调价 / 区间浮动）→
 * 按幅度命中审批层级（物价科负责人 / 分管副院长 / 价格管理委员会）→ 通过后回写执行价并写调价历史。
 * 所有环节留痕，供医保飞检调阅。
 *
 * <p>价格只由 {@link #audit} 的通过分支写入价表，任何入口都不允许直接改价。
 */
public interface PriceFloatService {

    /**
     * 单据分页
     */
    PageResult<PriceFloatApplyVO> listPage(PriceFloatQueryDTO queryDTO);

    /**
     * 单据详情
     */
    PriceFloatApplyVO detail(Long id);

    /**
     * 保存草稿（同一项目只允许一张在途单）
     */
    Long save(PriceFloatApplyDTO dto);

    /**
     * 发起直接调价单：价格页行内「调价」走这里，凭政策依据建单，审批通过才生效
     */
    Long saveDirect(String itemType, Long itemId, BigDecimal newPrice, String basisDoc, String reason);

    /**
     * 提交审批：草稿 → 待审批
     */
    void submit(Long id);

    /**
     * 撤回：草稿 / 待审批 → 已撤回
     */
    void withdraw(Long id);

    /**
     * 审批：通过则回写价格，驳回则不动价格
     */
    void audit(PriceFloatAuditDTO dto);

    /**
     * 维护价格属性与浮动区间（省级文件更新时用）
     */
    void saveFloatRange(PriceFloatRangeDTO dto);

    /**
     * 待审批单据数（价格页页签角标、待办提示用）
     */
    long countPending();
}