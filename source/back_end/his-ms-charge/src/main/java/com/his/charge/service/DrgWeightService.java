package com.his.charge.service;

import com.his.charge.dto.DrgRateUpsertDTO;
import com.his.charge.dto.DrgWeightPageQueryDTO;
import com.his.charge.dto.DrgWeightUpsertDTO;
import com.his.charge.vo.DrgCoverageVO;
import com.his.charge.vo.DrgRateVO;
import com.his.charge.vo.DrgWeightVO;
import com.his.common.base.PageResult;

/**
 * DRG 权重与费率维护服务（biz_drg_group.weight / pay_standard + sys_config drg.rate）。
 */
public interface DrgWeightService {

    /**
     * 分页查询指定版本 DRG 组的权重与支付标准快照。
     */
    PageResult<DrgWeightVO> listPage(DrgWeightPageQueryDTO queryDTO);

    /**
     * 当前 DRG 结算费率（系统参数 drg.rate）。
     */
    DrgRateVO getRate();

    /**
     * 权重覆盖度（当前生效版本）：正常病组总数 / 已落权重组数 / 缺权重组数 + 费率是否已配置。
     *
     * <p>页面逐行显示「—」看不出缺口规模，用它回答「3.0 还差多少组等着落权重」。
     *
     * @param version 分组方案版本，空白取当前生效版本
     */
    DrgCoverageVO coverage(String version);

    /**
     * 维护单个 DRG 组权重：回写 weight，并按当前费率联动重算 pay_standard，同时失效分组方案快照。
     */
    void updateWeight(DrgWeightUpsertDTO dto);

    /**
     * 维护 DRG 结算费率：写入 drg.rate，联动重算全部病组 pay_standard，并失效分组方案快照。
     */
    void updateRate(DrgRateUpsertDTO dto);
}