package com.his.clinical.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.clinical.entity.SysSingleDisease;
import com.his.clinical.vo.SingleDiseaseVO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 单病种目录 Mapper
 */
@Mapper
public interface SysSingleDiseaseMapper extends BaseMapper<SysSingleDisease> {

    /**
     * 物理删除：{@code disease_code} 唯一键不含 del_flag，软删行会占住唯一键
     * （AGENTS.md 铁律：唯一键不含 del_flag 的配置表删除必须物理删）。
     */
    @Delete("DELETE FROM sys_single_disease WHERE id = #{id}")
    int purgeById(Long id);

    /**
     * 病种目录分页（含已纳入例数）。
     *
     * <p>「已纳入」用标量子查询而不是 LEFT JOIN + GROUP BY：一页只有 10 行，
     * 10 次走 idx_sd_case_disease 的索引计数比让全表参与分组便宜；也不用担心
     * 「没有任何病例的病种被 INNER JOIN 吃掉」。
     */
    @Select("""
            <script>
            SELECT d.id, d.disease_code AS diseaseCode, d.disease_name AS diseaseName,
                   d.icd10_prefix AS icd10Prefix, d.remark,
                   (SELECT COUNT(*) FROM biz_single_disease_case c
                     WHERE c.disease_id = d.id AND c.del_flag = 0) AS caseCount
            FROM sys_single_disease d
            WHERE d.del_flag = 0
            <if test="keyword != null and keyword != ''">
              AND (d.disease_code LIKE CONCAT('%', #{keyword}, '%')
                   OR d.disease_name LIKE CONCAT('%', #{keyword}, '%')
                   OR d.icd10_prefix LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            ORDER BY d.disease_code
            </script>
            """)
    IPage<SingleDiseaseVO.Disease> selectDiseasePage(IPage<SingleDiseaseVO.Disease> page,
                                                     @Param("keyword") String keyword);

    /**
     * 病种指标（治愈/死亡/质控通过/平均住院日/平均费用）。
     *
     * <p>口径全部由库内一次分组算完：改造前是「先查目录，再按病种把该病种全部病例
     * 查回内存逐条流式计算」，病种一多就是 N 次全量查询 + 一次 O(病例数) 的 Java 聚合，
     * 且分页无从下手（页大小只对目录生效，指标还是全量算）。
     *
     * <p>比率（治愈率/死亡率）不在这里除：分母为 0 时 SQL 的除法要额外兜底，
     * 交给服务层按 {@code caseCount == 0} 给 0，一处口径。
     */
    @Select("""
            SELECT d.id AS diseaseId, d.disease_code AS diseaseCode, d.disease_name AS diseaseName,
                   COUNT(c.id) AS caseCount,
                   COALESCE(SUM(CASE WHEN c.curative_effect = 1 THEN 1 ELSE 0 END), 0) AS curedCount,
                   COALESCE(SUM(CASE WHEN c.death_flag = 1 OR c.curative_effect = 4 THEN 1 ELSE 0 END), 0) AS deathCount,
                   COALESCE(SUM(CASE WHEN c.qc_status = 1 THEN 1 ELSE 0 END), 0) AS qcPassedCount,
                   COALESCE(ROUND(AVG(c.inpatient_days), 2), 0) AS avgInpatientDays,
                   COALESCE(ROUND(AVG(c.total_amount), 2), 0) AS avgTotalAmount
            FROM sys_single_disease d
            LEFT JOIN biz_single_disease_case c ON c.disease_id = d.id AND c.del_flag = 0
            WHERE d.del_flag = 0
            GROUP BY d.id, d.disease_code, d.disease_name
            ORDER BY d.disease_code
            """)
    List<SingleDiseaseVO.Metric> selectMetrics();

    /**
     * 病种指标分页：与 {@link #selectMetrics()} 同一段 SQL，只是套上分页拦截器
     * （首参 IPage，SQL 里不写 LIMIT）。
     */
    @Select("""
            SELECT d.id AS diseaseId, d.disease_code AS diseaseCode, d.disease_name AS diseaseName,
                   COUNT(c.id) AS caseCount,
                   COALESCE(SUM(CASE WHEN c.curative_effect = 1 THEN 1 ELSE 0 END), 0) AS curedCount,
                   COALESCE(SUM(CASE WHEN c.death_flag = 1 OR c.curative_effect = 4 THEN 1 ELSE 0 END), 0) AS deathCount,
                   COALESCE(SUM(CASE WHEN c.qc_status = 1 THEN 1 ELSE 0 END), 0) AS qcPassedCount,
                   COALESCE(ROUND(AVG(c.inpatient_days), 2), 0) AS avgInpatientDays,
                   COALESCE(ROUND(AVG(c.total_amount), 2), 0) AS avgTotalAmount
            FROM sys_single_disease d
            LEFT JOIN biz_single_disease_case c ON c.disease_id = d.id AND c.del_flag = 0
            WHERE d.del_flag = 0
            GROUP BY d.id, d.disease_code, d.disease_name
            ORDER BY d.disease_code
            """)
    IPage<SingleDiseaseVO.Metric> selectMetricPage(IPage<SingleDiseaseVO.Metric> page);
}