package com.his.charge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.charge.entity.BizInsuranceReconcileDiff;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.util.List;

/**
 * 医保对账差异台账。
 */
@Mapper
public interface BizInsuranceReconcileDiffMapper extends BaseMapper<BizInsuranceReconcileDiff> {

    /**
     * 按（账期 + 结算单号 + 差异类型）幂等写入。
     * 重跑对账只刷新金额与说明，已人工处理过的行（handle_status<>0）不动结论，
     * 只回填 batch_no 表示本轮仍复现。
     */
    @Insert("""
            <script>
            INSERT INTO biz_insurance_reconcile_diff
                (id, bill_date, settle_no, trade_no, encounter_type, med_type, diff_type, diff_desc,
                 local_amount, remote_amount,
                 handle_status, batch_no, create_by, create_time, update_by, update_time, del_flag,
                 create_by_id, update_by_id)
            VALUES
            <foreach collection="list" item="d" separator=",">
                (#{d.id}, #{d.billDate}, #{d.settleNo}, #{d.tradeNo}, #{d.encounterType}, #{d.medType},
                 #{d.diffType}, #{d.diffDesc},
                 #{d.localAmount}, #{d.remoteAmount}, #{d.handleStatus}, #{d.batchNo},
                 #{d.createBy}, now(), #{d.updateBy}, now(), 0, #{d.createById}, #{d.updateById})
            </foreach>
            ON DUPLICATE KEY UPDATE
                trade_no      = VALUES(trade_no),
                encounter_type = VALUES(encounter_type),
                med_type      = VALUES(med_type),
                diff_desc     = VALUES(diff_desc),
                local_amount  = VALUES(local_amount),
                remote_amount = VALUES(remote_amount),
                batch_no      = VALUES(batch_no),
                update_by     = VALUES(update_by),
                update_time   = now()
            </script>
            """)
    int upsertBatch(@Param("list") List<BizInsuranceReconcileDiff> list);

    /**
     * 本轮对账未复现、且仍挂"待处理"的差异置为"已消除"（下一轮勾对已平）。
     * 已人工处理过的行保留原结论。
     */
    @Update("""
            UPDATE biz_insurance_reconcile_diff
               SET handle_status = 4,
                   handle_time   = now(),
                   update_time   = now()
             WHERE bill_date = #{billDate}
               AND handle_status = 0
               AND batch_no <> #{batchNo}
               AND del_flag = 0
            """)
    int resolveMissing(@Param("billDate") LocalDate billDate, @Param("batchNo") String batchNo);

    /**
     * 物理删除某账期尚未人工处理的差异（before 用于对账重跑前清场）
     */
    @Delete("""
            DELETE FROM biz_insurance_reconcile_diff
             WHERE bill_date = #{billDate}
               AND handle_status = 0
               AND del_flag = 0
            """)
    int purgePending(@Param("billDate") LocalDate billDate);
}
