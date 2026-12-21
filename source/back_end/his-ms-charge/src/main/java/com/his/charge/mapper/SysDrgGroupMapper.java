package com.his.charge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.charge.entity.SysDrgGroup;
import com.his.charge.vo.DrgCoverageVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * DRG 分组表 Mapper
 */
@Mapper
public interface SysDrgGroupMapper extends BaseMapper<SysDrgGroup> {

    /**
     * 权重覆盖度：正常病组总数与已落权重数（QY 歧义组/未入组占位行本来就不带权重，不计入分母）。
     */
    @Select("""
            SELECT COUNT(*) AS totalGroups,
                   COALESCE(SUM(CASE WHEN weight IS NOT NULL THEN 1 ELSE 0 END), 0) AS weightedGroups
              FROM biz_drg_group
             WHERE del_flag = 0 AND status = 1 AND row_kind = 0 AND version = #{version}
            """)
    DrgCoverageVO coverageOf(@Param("version") String version);

    /**
     * 费率调整后联动重算全部病组支付标准（元，保留 2 位）：pay_standard = weight × rate。
     * 只动有权重的行（QY 歧义组/未入组占位的 weight 为 NULL，保持 NULL）。
     */
    @Update("UPDATE biz_drg_group SET pay_standard = ROUND(weight * #{rate}, 2), update_time = NOW(), "
            + "update_by = #{operator}, update_by_id = #{operatorId} "
            + "WHERE del_flag = 0 AND weight IS NOT NULL")
    int refreshPayStandard(@Param("rate") BigDecimal rate, @Param("operator") String operator,
                           @Param("operatorId") Long operatorId);
}
