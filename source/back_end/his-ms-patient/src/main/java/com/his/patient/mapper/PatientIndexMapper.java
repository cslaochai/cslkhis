package com.his.patient.mapper;

import com.his.patient.entity.BizPatient;
import com.his.patient.vo.PatientDataCountVO;
import com.his.patient.vo.PatientIndexStatVO;
import com.his.patient.vo.PatientQualityIssueStatVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

/**
 * 患者主索引统计 Mapper（P5.1 EMPI）
 */
@Mapper
public interface PatientIndexMapper {

    /**
     * 批量统计每份档案关联的业务数据量。
     *
     * <p>一次 UNION ALL 往返拿全 10 张表，而不是逐表逐档案查 —— 重复检测页一次要展示
     * 组内所有档案的数据量，N+1 会直接变成请求风暴。
     *
     * @param ids 患者ID集合（调用方需保证非空，空集合会让 IN () 语法出错）
     * @return 每行 = 一份档案在一张表下的条数，没有数据的档案不出现在结果里
     */
    @Select("<script>" +
            "SELECT 'regist' AS dataTable, patient_id AS patientId, COUNT(*) AS cnt FROM biz_appoint_info " +
            " WHERE del_flag = 0 AND patient_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach> GROUP BY patient_id " +
            "UNION ALL SELECT 'visit', patient_id, COUNT(*) FROM biz_visit " +
            " WHERE patient_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach> GROUP BY patient_id " +
            "UNION ALL SELECT 'outpatientRecord', patient_id, COUNT(*) FROM biz_medical_record " +
            " WHERE del_flag = 0 AND patient_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach> GROUP BY patient_id " +
            "UNION ALL SELECT 'prescription', patient_id, COUNT(*) FROM biz_prescription " +
            " WHERE del_flag = 0 AND patient_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach> GROUP BY patient_id " +
            "UNION ALL SELECT 'charge', patient_id, COUNT(*) FROM biz_settlement_bill " +
            " WHERE del_flag = 0 AND patient_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach> GROUP BY patient_id " +
            "UNION ALL SELECT 'admission', patient_id, COUNT(*) FROM biz_admission " +
            " WHERE del_flag = 0 AND patient_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach> GROUP BY patient_id " +
            "UNION ALL SELECT 'inspection', patient_id, COUNT(*) FROM biz_inspection_apply " +
            " WHERE del_flag = 0 AND patient_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach> GROUP BY patient_id " +
            "UNION ALL SELECT 'laboratory', patient_id, COUNT(*) FROM biz_laboratory_apply " +
            " WHERE del_flag = 0 AND patient_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach> GROUP BY patient_id " +
            "UNION ALL SELECT 'treatment', patient_id, COUNT(*) FROM biz_treatment_apply " +
            " WHERE patient_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach> GROUP BY patient_id " +
            "UNION ALL SELECT 'inpatientRecord', patient_id, COUNT(*) FROM biz_inpatient_record " +
            " WHERE del_flag = 0 AND patient_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach> GROUP BY patient_id " +
            "</script>")
    List<PatientDataCountVO> countDataByPatientIds(@Param("ids") Collection<Long> ids);

    /**
     * 拉出"有可能存在重复"的候选档案（重复检测的输入集）。
     *
     * <p>候选键只有三个**有甄别力的组合**：身份证号、手机号、姓名+性别+出生日期。
     * 单姓名相同**默认不算候选**——本院 27.8 万份档案里同名组有 32567 组（造数姓名池小），
     * 逐组展开既无意义又把接口拖到秒级；需要看同名噪声时由 nameOnly 显式打开。
     *
     * <p>三个键各自 **JOIN 一次**再 UNION，而不是写成 `x IN (子查询) OR y IN (子查询)`：
     * 后者要 MySQL 对全表做半连接，实测 27.8 万行 6.7 秒；JOIN 走的是
     * `(merge_status, del_flag, 键)` 复合索引，全量 205 行只要 0.4 秒。索引见增量 SQL 558。
     *
     * <p>空值一律不成组 —— 否则所有没填身份证的患者会被聚成一个巨大的假重复组。
     *
     * @param nameOnly 是否把"仅姓名相同"也纳入候选（默认 false，噪声极大）
     */
    @Select("<script>" +
            "SELECT * FROM (" +
            // ① 身份证号重复
            " SELECT p.* FROM biz_patient p JOIN (SELECT id_card AS k FROM biz_patient " +
            "   WHERE del_flag = 0 AND merge_status = 0 AND id_card IS NOT NULL AND id_card &lt;&gt; '' " +
            "   GROUP BY id_card HAVING COUNT(*) &gt; 1) d ON p.id_card = d.k " +
            " WHERE p.del_flag = 0 AND p.merge_status = 0 " +
            // ② 手机号重复
            " UNION SELECT p.* FROM biz_patient p JOIN (SELECT phone AS k FROM biz_patient " +
            "   WHERE del_flag = 0 AND merge_status = 0 AND phone IS NOT NULL AND phone &lt;&gt; '' " +
            "   GROUP BY phone HAVING COUNT(*) &gt; 1) d ON p.phone = d.k " +
            " WHERE p.del_flag = 0 AND p.merge_status = 0 " +
            // ③ 姓名 + 性别 + 出生日期重复（无身份证时唯一的弱依据）
            " UNION SELECT p.* FROM biz_patient p JOIN (SELECT patient_name, gender, birth_date FROM biz_patient " +
            "   WHERE del_flag = 0 AND merge_status = 0 AND patient_name IS NOT NULL AND patient_name &lt;&gt; '' " +
            "     AND gender IS NOT NULL AND birth_date IS NOT NULL " +
            "   GROUP BY patient_name, gender, birth_date HAVING COUNT(*) &gt; 1) d " +
            "   ON p.patient_name = d.patient_name AND p.gender = d.gender AND p.birth_date = d.birth_date " +
            " WHERE p.del_flag = 0 AND p.merge_status = 0 " +
            // ④ 仅姓名重复（显式要求时才纳入）
            "<if test='nameOnly'>" +
            " UNION SELECT p.* FROM biz_patient p JOIN (SELECT patient_name AS k FROM biz_patient " +
            "   WHERE del_flag = 0 AND merge_status = 0 AND patient_name IS NOT NULL AND patient_name &lt;&gt; '' " +
            "   GROUP BY patient_name HAVING COUNT(*) &gt; 1) d ON p.patient_name = d.k " +
            " WHERE p.del_flag = 0 AND p.merge_status = 0 " +
            "</if>" +
            ") t " +
            "<if test='keyword != null and keyword != \"\"'>" +
            " WHERE (t.patient_name LIKE CONCAT('%', #{keyword}, '%') OR t.patient_no LIKE CONCAT('%', #{keyword}, '%') " +
            "   OR t.phone LIKE CONCAT('%', #{keyword}, '%') OR t.id_card LIKE CONCAT('%', #{keyword}, '%')) " +
            "</if>" +
            " ORDER BY t.patient_name, t.id LIMIT 400" +
            "</script>")
    List<BizPatient> selectSuspectPatients(@Param("keyword") String keyword, @Param("nameOnly") boolean nameOnly);

    /**
     * EMPI 概览指标（唯一性 / 完整性维度）。
     *
     * <p>唯一性口径：**强重复组数 / 患者总数**。强重复 = 身份证号（非空）出现多次的一组
     * —— 手机号重复不计入，因为实测一号码挂 10 人（造数共用），那不叫重复档案。
     *
     * <p>只统计页面真渲染的两项（总量 / 已合并 / 缺证件 / 强重复组）。
     * 曾顺带算"缺电话、缺过敏史"，但前端两张卡片从来不用，而过敏史是 text 列，
     * 为两个不展示的数字把 27.8 万行的正文全读一遍（实测多花 0.23 秒）不值得。
     *
     * <p>三处都要钉 FORCE INDEX(idx_empi_idcard)（699 号 SQL 的 (id_card, del_flag, merge_status) 覆盖索引）：
     * 不钉时优化器走主键扫 29.4 万行宽行做聚合、再对整表 GROUP BY id_card 建临时表，实测 24324ms；
     * 钉到覆盖索引后全索引扫，聚合 405ms、重复组分组 326ms，结果（294226 / 0 / 77 / 1）逐字一致。
     */
    @Select("SELECT " +
            " COUNT(*) AS patientTotal, " +
            " CAST(COALESCE(SUM(merge_status = 1), 0) AS SIGNED) AS mergedCount, " +
            " CAST(COALESCE(SUM(id_card IS NULL OR id_card = ''), 0) AS SIGNED) AS idCardMissing, " +
            " (SELECT COUNT(*) FROM (SELECT id_card FROM biz_patient FORCE INDEX(idx_empi_idcard) " +
            "    WHERE del_flag = 0 AND id_card IS NOT NULL AND id_card <> '' " +
            "    GROUP BY id_card HAVING COUNT(*) > 1) t) AS strongDupGroups " +
            "FROM biz_patient FORCE INDEX(idx_empi_idcard) WHERE del_flag = 0")
    PatientIndexStatVO selectIndexStats();

    /**
     * 「质量问题」四类计数。
     *
     * <p>口径与 {@link #selectSuspectPatients} 完全同源：前三类就是查重的三个键，
     * 第四类是没有证件号（查重时无法用最强依据，等于这张档永远进不了强重复组）。
     * 四类各走一条复合索引（见增量 SQL 558），合计约 0.45 秒。
     */
    @Select("SELECT " +
            " (SELECT COUNT(*) FROM (SELECT id_card FROM biz_patient " +
            "    WHERE del_flag = 0 AND merge_status = 0 AND id_card IS NOT NULL AND id_card <> '' " +
            "    GROUP BY id_card HAVING COUNT(*) > 1) t) AS idCardDupGroups, " +
            " (SELECT COUNT(*) FROM (SELECT 1 FROM biz_patient " +
            "    WHERE del_flag = 0 AND merge_status = 0 AND patient_name IS NOT NULL AND patient_name <> '' " +
            "      AND gender IS NOT NULL AND birth_date IS NOT NULL " +
            "    GROUP BY patient_name, gender, birth_date HAVING COUNT(*) > 1) t) AS nameBirthDupGroups, " +
            " (SELECT COUNT(*) FROM (SELECT phone FROM biz_patient " +
            "    WHERE del_flag = 0 AND merge_status = 0 AND phone IS NOT NULL AND phone <> '' " +
            "    GROUP BY phone HAVING COUNT(*) > 1) t) AS phoneSharedGroups, " +
            " (SELECT COUNT(*) FROM biz_patient " +
            "    WHERE del_flag = 0 AND merge_status = 0 AND (id_card IS NULL OR id_card = '')) AS idCardMissing")
    PatientQualityIssueStatVO selectQualityIssueStats();
}
