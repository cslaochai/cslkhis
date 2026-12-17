package com.his.charge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.charge.entity.SysDrgGroup;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * DRG 分组表 Mapper
 */
@Mapper
public interface SysDrgGroupMapper extends BaseMapper<SysDrgGroup> {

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
