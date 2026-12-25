package com.his.clinical.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.his.clinical.entity.BizRecordQcFlow;
import com.his.clinical.vo.RecordQcFlowVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 病历三级质控流转 Mapper
 */
@Mapper
public interface BizRecordQcFlowMapper extends BaseMapper<BizRecordQcFlow> {

    /**
     * 流转单分页
     * <p>
     * ⚠ ORDER BY 必须补唯一二级键 id（同秒创建顺序不稳定 → 翻页重复+丢行，且不报错）
     * <p>
     * deptIds 是 DeptScopeProvider 收口后的科室集合（见 RecordQcFlowServiceImpl#scopedDeptIds）：
     * null = 当前角色不限科室（全院）；非 null = 只能看集合内科室。
     */
    @Select("<script>" +
            "SELECT f.*, " +
            "  (SELECT a.operator_name FROM biz_record_qc_flow_action a WHERE a.flow_id = f.id AND a.del_flag = 0 " +
            "    AND a.action = 5 ORDER BY a.action_time DESC, a.id DESC LIMIT 1) AS finalBy, " +
            "  (SELECT a.action_time FROM biz_record_qc_flow_action a WHERE a.flow_id = f.id AND a.del_flag = 0 " +
            "    AND a.action = 5 ORDER BY a.action_time DESC, a.id DESC LIMIT 1) AS finalTime " +
            "FROM biz_record_qc_flow f " +
            "WHERE f.del_flag = 0 " +
            "<if test='flowNo != null and flowNo != \"\"'> AND f.flow_no LIKE CONCAT('%', #{flowNo}, '%') </if> " +
            "<if test='flowStatus != null'> AND f.flow_status = #{flowStatus} </if> " +
            "<if test='currentLevel != null'> AND f.current_level = #{currentLevel} </if> " +
            "<if test='recordSource != null and recordSource != \"\"'> AND f.record_source = #{recordSource} </if> " +
            "<if test='deptIds != null'> AND f.dept_id IN " +
            "<foreach collection='deptIds' item='d' open='(' separator=',' close=')'>#{d}</foreach> </if> " +
            "<if test='keyword != null and keyword != \"\"'> AND (f.flow_no LIKE CONCAT('%', #{keyword}, '%') " +
            "   OR f.patient_name LIKE CONCAT('%', #{keyword}, '%') OR f.dept_name LIKE CONCAT('%', #{keyword}, '%')) </if> " +
            "ORDER BY f.create_time DESC, f.id DESC" +
            "</script>")
    Page<RecordQcFlowVO> selectFlowPage(Page<RecordQcFlowVO> page,
                                        @Param("flowNo") String flowNo,
                                        @Param("flowStatus") Integer flowStatus,
                                        @Param("currentLevel") Integer currentLevel,
                                        @Param("recordSource") String recordSource,
                                        @Param("deptIds") java.util.List<Long> deptIds,
                                        @Param("keyword") String keyword);

    /**
     * 详情（含状态/级别文案由 service 补）
     */
    @Select("SELECT f.* FROM biz_record_qc_flow f WHERE f.del_flag = 0 AND f.id = #{id}")
    RecordQcFlowVO selectFlowById(@Param("id") Long id);

    /**
     * 同一病历是否已有在途流转（未终审通过即在途）——防重复发起
     */
    @Select("SELECT COUNT(*) FROM biz_record_qc_flow WHERE del_flag = 0 AND record_id = #{recordId} AND flow_status != 4")
    int countActiveByRecordId(@Param("recordId") Long recordId);

    /**
     * 同一病历是否有过任何流转单（含已终审）——自动发起用的口径：
     * 一份病案只走一次终末质控流转，否则同一病案的多张质控单会反复开新单
     */
    @Select("SELECT COUNT(*) FROM biz_record_qc_flow WHERE del_flag = 0 AND record_id = #{recordId}")
    int countByRecordId(@Param("recordId") Long recordId);

    /**
     * 按主键取流转单并加行锁（流转动作的并发闸门）
     */
    @Select("SELECT * FROM biz_record_qc_flow WHERE id = #{id} AND del_flag = 0 FOR UPDATE")
    BizRecordQcFlow selectByIdForUpdate(@Param("id") Long id);

    /**
     * 该病历当前「整改中」的流转单（医生改完提交时据此把流转单送回原级重审）
     */
    @Select("""
            SELECT * FROM biz_record_qc_flow
            WHERE del_flag = 0 AND record_id = #{recordId} AND record_source = 'OUTPATIENT' AND flow_status = 5
            ORDER BY id DESC LIMIT 1
            """)
    BizRecordQcFlow selectReworkingByRecordId(@Param("recordId") Long recordId);
}
