package com.his.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.platform.dto.IcdLedgerPageQueryDTO;
import com.his.platform.dto.IcdMappingPendingPageQueryDTO;
import com.his.platform.entity.SysIcdMapping;
import com.his.platform.vo.IcdLedgerVO;
import com.his.platform.vo.IcdMappingPendingVO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * ICD 医保贯标对照 Mapper。
 */
@Mapper
public interface SysIcdMappingMapper extends BaseMapper<SysIcdMapping> {

    /**
     * 按类别取指定码的全部对照行（一对多时多行）。
     *
     * <p>只取已核对的候选：候选行是系统按格式扫出来的建议，未核对前不得参与报盘换码。
     */
    @Select("SELECT * FROM sys_icd_mapping WHERE src_kind = #{srcKind} AND src_code = #{srcCode} "
            + "AND verified = 1 AND del_flag = 0 ORDER BY relation, yb_code")
    List<SysIcdMapping> selectVerified(@Param("srcKind") Integer srcKind, @Param("srcCode") String srcCode);

    /**
     * 取全部已核对对照（启动缓存与批量解析用）。
     */
    @Select("SELECT * FROM sys_icd_mapping WHERE verified = 1 AND del_flag = 0")
    List<SysIcdMapping> selectAllVerified();

    /**
     * 物理删：唯一键 (src_kind, src_code, yb_code) 不含 del_flag，软删留下的行会占住唯一键，
     * 「先删再插同一对码」必 Duplicate entry。
     */
    @Delete("DELETE FROM sys_icd_mapping WHERE id = #{id}")
    int purgeById(@Param("id") Long id);

    /**
     * 待维护清单：病案首页真实在用的诊断/手术码，对照表里没有任何记录的那些，按使用次数倒排。
     *
     * <p>这是编码员的实际工作面 —— 空白对照表看不出该先做哪条，按频次排才知道先做哪个。
     * 只取出现过的码，不预先扫全库码表：全库有几万条，扫出来的绝大多数一辈子用不上。
     */
    @Select("""
            <script>
            SELECT * FROM (
              SELECT 1 AS src_kind, d.icd_code AS src_code, MAX(d.icd_name) AS src_name, COUNT(*) AS used_times
                FROM biz_inpatient_diagnosis d
                LEFT JOIN sys_icd_mapping m
                  ON m.src_kind = 1 AND m.src_code = d.icd_code AND m.del_flag = 0
               WHERE d.del_flag = 0 AND d.icd_code IS NOT NULL AND d.icd_code &lt;&gt; '' AND m.id IS NULL
               GROUP BY d.icd_code
              UNION ALL
              SELECT 2 AS src_kind, o.operation_code AS src_code, MAX(o.operation_name) AS src_name, COUNT(*) AS used_times
                FROM biz_inpatient_operation o
                LEFT JOIN sys_icd_mapping m
                  ON m.src_kind = 2 AND m.src_code = o.operation_code AND m.del_flag = 0
               WHERE o.del_flag = 0 AND o.operation_code IS NOT NULL AND o.operation_code &lt;&gt; '' AND m.id IS NULL
               GROUP BY o.operation_code
            ) t
            <where>
              <if test="q.srcKind != null"> AND t.src_kind = #{q.srcKind} </if>
              <if test="q.keyword != null and q.keyword != ''">
                AND (t.src_code LIKE CONCAT('%', #{q.keyword}, '%') OR t.src_name LIKE CONCAT('%', #{q.keyword}, '%'))
              </if>
            </where>
            ORDER BY t.used_times DESC, t.src_code
            </script>
            """)
    IPage<IcdMappingPendingVO> selectPending(IPage<?> page, @Param("q") IcdMappingPendingPageQueryDTO q);

    /**
     * 诊断码全量台账：以 sys_icd10 为主体左连接对照表，未维护的行 mapping_id 为空。
     *
     * <p>与「待维护」的区别是分母：「待维护」只统计病案首页真实用过的码，本台账是整张码表，
     * 用来看清 6 万条里还有多少条没有医保码。按类别拆成两个语句，避免 UNION 全量后再过滤。
     */
    @Select("""
            <script>
            SELECT c.icd_code AS src_code, c.icd_name AS src_name,
                   m.id AS mapping_id, m.yb_code, m.yb_name, m.relation, m.verified, m.verifier, m.verify_time, m.remark
              FROM sys_icd10 c
              LEFT JOIN sys_icd_mapping m
                ON m.src_kind = 1 AND m.src_code = c.icd_code AND m.del_flag = 0
             WHERE c.del_flag = 0
             <if test="q.onlyUnmapped != null and q.onlyUnmapped"> AND m.id IS NULL </if>
             <if test="q.codePrefix != null and q.codePrefix != ''">
               AND c.icd_code LIKE CONCAT(#{q.codePrefix}, '%')
             </if>
             <if test="q.keyword != null and q.keyword != ''">
               AND c.icd_name LIKE CONCAT('%', #{q.keyword}, '%')
             </if>
             ORDER BY c.icd_code
            </script>
            """)
    IPage<IcdLedgerVO> selectDiagLedger(IPage<?> page, @Param("q") IcdLedgerPageQueryDTO q);

    /**
     * 手术操作码全量台账（口径同诊断，主体是 sys_icd9cm3）。
     */
    @Select("""
            <script>
            SELECT o.op_code AS src_code, o.op_name AS src_name,
                   m.id AS mapping_id, m.yb_code, m.yb_name, m.relation, m.verified, m.verifier, m.verify_time, m.remark
              FROM sys_icd9cm3 o
              LEFT JOIN sys_icd_mapping m
                ON m.src_kind = 2 AND m.src_code = o.op_code AND m.del_flag = 0
             WHERE o.del_flag = 0
             <if test="q.onlyUnmapped != null and q.onlyUnmapped"> AND m.id IS NULL </if>
             <if test="q.codePrefix != null and q.codePrefix != ''">
               AND o.op_code LIKE CONCAT(#{q.codePrefix}, '%')
             </if>
             <if test="q.keyword != null and q.keyword != ''">
               AND o.op_name LIKE CONCAT('%', #{q.keyword}, '%')
             </if>
             ORDER BY o.op_code
            </script>
            """)
    IPage<IcdLedgerVO> selectOperLedger(IPage<?> page, @Param("q") IcdLedgerPageQueryDTO q);

    /**
     * 诊断码表与对照的缺口统计。
     *
     * <p>写成三段独立子查询而不是 LEFT JOIN：6 万 × 4 万行 join 一次要 4 秒，
     * 而 COUNT(DISTINCT src_code) 能直接走 idx_icd_map_lookup。
     */
    @Select("""
            SELECT (SELECT COUNT(*) FROM sys_icd10 WHERE del_flag = 0) AS total,
                   (SELECT COUNT(DISTINCT src_code) FROM sys_icd_mapping
                     WHERE src_kind = 1 AND del_flag = 0 AND verified = 1) AS mapped,
                   (SELECT COUNT(DISTINCT src_code) FROM sys_icd_mapping
                     WHERE src_kind = 1 AND del_flag = 0 AND verified = 0) AS pending
            """)
    com.his.platform.vo.IcdCoverageVO selectDiagCoverage();

    /**
     * 手术操作码表与对照的缺口统计。
     */
    @Select("""
            SELECT (SELECT COUNT(*) FROM sys_icd9cm3 WHERE del_flag = 0) AS total,
                   (SELECT COUNT(DISTINCT src_code) FROM sys_icd_mapping
                     WHERE src_kind = 2 AND del_flag = 0 AND verified = 1) AS mapped,
                   (SELECT COUNT(DISTINCT src_code) FROM sys_icd_mapping
                     WHERE src_kind = 2 AND del_flag = 0 AND verified = 0) AS pending
            """)
    com.his.platform.vo.IcdCoverageVO selectOperCoverage();
}
