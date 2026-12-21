package com.his.charge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.charge.entity.BizArrearsDisposal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * 欠费处置申请 Mapper。
 */
@Mapper
public interface BizArrearsDisposalMapper extends BaseMapper<BizArrearsDisposal> {

    /**
     * 审批结果回写（仅 1-待审批 可推进到 2-待核销 / 4-已驳回）。
     * <p>条件更新：重复回调、并发回调不会把已核销的单子改回待核销。
     *
     * @param applyStatus 2-待核销（审批通过）/ 4-已驳回
     */
    @Update("UPDATE biz_arrears_disposal SET apply_status = #{applyStatus}, audit_by = #{auditorName}, " +
            "       audit_time = NOW(), audit_opinion = #{auditOpinion}, " +
            "       update_by = #{auditorName}, update_time = NOW() " +
            " WHERE id = #{id} AND apply_status = 1 AND del_flag = 0")
    int markAuditResult(@Param("id") Long id,
                        @Param("applyStatus") Integer applyStatus,
                        @Param("auditorName") String auditorName,
                        @Param("auditOpinion") String auditOpinion);

    /**
     * 核销落账（仅 2-待核销 可推进到 3-已核销）：这一行的金额从此从欠费口径扣减。
     */
    @Update("UPDATE biz_arrears_disposal SET apply_status = 3, write_off_by = #{operatorName}, " +
            "       write_off_time = NOW(), update_by = #{operatorName}, update_time = NOW() " +
            " WHERE id = #{id} AND apply_status = 2 AND del_flag = 0")
    int markWriteOff(@Param("id") Long id, @Param("operatorName") String operatorName);

    /**
     * 作废（1-待审批 / 2-待核销 → 5-已作废）。
     */
    @Update("UPDATE biz_arrears_disposal SET apply_status = 5, cancel_by = #{operatorName}, " +
            "       cancel_time = NOW(), cancel_reason = #{reason}, " +
            "       update_by = #{operatorName}, update_time = NOW() " +
            " WHERE id = #{id} AND apply_status IN (1, 2) AND del_flag = 0")
    int markDiscard(@Param("id") Long id, @Param("operatorName") String operatorName, @Param("reason") String reason);

    /**
     * 某次住院已核销金额合计（欠费口径扣减项）：
     * 只认 3-已核销，待审批/待核销/驳回/作废一律不算，避免「申请了就当还了」。
     */
    @Select("SELECT IFNULL(SUM(apply_amount), 0) FROM biz_arrears_disposal " +
            " WHERE admission_id = #{admissionId} AND apply_status = 3 AND del_flag = 0")
    BigDecimal sumWriteOffByAdmission(@Param("admissionId") Long admissionId);

    /**
     * 科室名（快照用）：科室是 platform 的表，本模块只读名称、不读写科室本身；
     * 取不到返回 null，绝不编一个科室名。
     */
    @Select("SELECT dept_name FROM sys_department WHERE id = #{deptId} AND del_flag = 0 LIMIT 1")
    String selectDeptName(@Param("deptId") Long deptId);
}
