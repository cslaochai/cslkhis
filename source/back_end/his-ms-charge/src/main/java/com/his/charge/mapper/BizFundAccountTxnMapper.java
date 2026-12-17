package com.his.charge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.charge.entity.BizFundAccountTxn;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;

/**
 * 资金账户流水 Mapper。
 */
@Mapper
public interface BizFundAccountTxnMapper extends BaseMapper<BizFundAccountTxn> {

    @Select("""
            SELECT IFNULL(SUM(t.amount), 0)
            FROM biz_fund_account_txn t
            WHERE t.del_flag = 0 AND t.txn_status = 1 AND t.account_id = #{accountId}
            """)
    BigDecimal sumBalance(@Param("accountId") Long accountId);

    @Select("""
            SELECT t.*
            FROM biz_fund_account_txn t
            WHERE t.del_flag = 0 AND t.account_id = #{accountId}
            ORDER BY t.txn_time DESC, t.id DESC
            """)
    List<BizFundAccountTxn> selectByAccount(@Param("accountId") Long accountId);
}
