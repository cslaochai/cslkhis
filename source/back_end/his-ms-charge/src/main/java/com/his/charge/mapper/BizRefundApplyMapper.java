package com.his.charge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.charge.entity.BizRefundApply;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 退费申请Mapper
 */
@Mapper
public interface BizRefundApplyMapper extends BaseMapper<BizRefundApply> {

    /**
     * 审批结果回写（仅 1-待审核 可推进）
     * <p>条件更新：重复回调 / 并发回调不会把已退费的单子改回审核状态。
     *
     * @param applyStatus 2-审核通过 / 3-审核驳回
     */
    @Update("UPDATE biz_refund_apply SET apply_status = #{applyStatus}, auditor_id = #{auditorId}, " +
            "       auditor_name = #{auditorName}, audit_time = NOW(), audit_remark = #{auditRemark}, " +
            "       update_by = #{auditorName}, update_time = NOW() " +
            " WHERE id = #{id} AND apply_status = 1 AND del_flag = 0")
    int markAuditResult(@Param("id") Long id,
                        @Param("applyStatus") Integer applyStatus,
                        @Param("auditorId") Long auditorId,
                        @Param("auditorName") String auditorName,
                        @Param("auditRemark") String auditRemark);
}