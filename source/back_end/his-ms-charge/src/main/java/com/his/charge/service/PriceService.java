package com.his.charge.service;

import com.his.common.base.PageResult;
import com.his.charge.dto.PriceHistoryPageQueryDTO;
import com.his.charge.dto.PricePageQueryDTO;
import com.his.charge.vo.PriceChangeHistoryVO;
import com.his.charge.vo.PriceItemVO;

/**
 * 价格管理服务
 *
 * <p>注意：这里没有「调价」方法。价格只能由调价单审批通过写入价表（见 {@code PriceFloatService}），
 * 页面上的「调价」按钮实际是发起一张直接调价单，避免出现一改就生效、无人审批的口子。
 */
public interface PriceService {

    /**
     * 按项目类型分页查询价格
     */
    PageResult<PriceItemVO> listPage(PricePageQueryDTO queryDTO);

    /**
     * 分页查询调价历史
     */
    PageResult<PriceChangeHistoryVO> historyListPage(PriceHistoryPageQueryDTO queryDTO);

    /**
     * 5 张价表的总条数
     */
    Long countAll();
}
