package com.his.patient.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.patient.entity.BizPatient;
import com.his.patient.vo.PatientRegistCountVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 患者Mapper
 */
@Mapper
public interface BizPatientMapper extends BaseMapper<BizPatient> {

    /**
     * 就诊结诊 → 回写患者主档「最近就诊」冗余组（last_visit_time + 科室/医生 ID与名）。
     *
     * @return 实际更新的行数（0 = 该次结诊不改变最近就诊）
     */
    @Update("UPDATE biz_patient SET last_visit_time = #{visitTime}, " +
            "last_visit_dept = #{deptId}, last_visit_dept_name = #{deptName}, " +
            "last_visit_doctor = #{doctorId}, last_visit_doctor_name = #{doctorName} " +
            "WHERE id = #{patientId} AND del_flag = 0 " +
            "AND (last_visit_time IS NULL OR #{visitTime} >= last_visit_time)")
    int markLastVisit(@Param("patientId") Long patientId, @Param("visitTime") LocalDateTime visitTime,
                      @Param("deptId") Long deptId, @Param("deptName") String deptName,
                      @Param("doctorId") Long doctorId, @Param("doctorName") String doctorName);

    /**
     * 就诊结诊 → 回写患者主档「首次就诊」冗余组（first_visit_time + 科室/医生 ID与名）。
     *
     * @return 实际更新的行数（0 = 已有更早的首次就诊，不覆盖）
     */
    @Update("UPDATE biz_patient SET first_visit_time = #{visitTime}, " +
            "first_visit_dept_id = #{deptId}, first_visit_dept_name = #{deptName}, " +
            "first_visit_doctor_id = #{doctorId}, first_visit_doctor_name = #{doctorName} " +
            "WHERE id = #{patientId} AND del_flag = 0 " +
            "AND (first_visit_time IS NULL OR #{visitTime} < first_visit_time)")
    int markFirstVisit(@Param("patientId") Long patientId, @Param("visitTime") LocalDateTime visitTime,
                       @Param("deptId") Long deptId, @Param("deptName") String deptName,
                       @Param("doctorId") Long doctorId, @Param("doctorName") String doctorName);

    /**
     * 批量统计患者的挂号（预约）次数。
     *
     * @param ids 患者ID集合
     * @return 每行 = 一份患者的挂号次数；从未挂过号的患者不会出现在结果里
     */
    @Select("<script>" +
            "SELECT patient_id AS patientId, COUNT(*) AS cnt FROM biz_appoint_info " +
            "WHERE del_flag = 0 AND patient_id IN " +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "GROUP BY patient_id" +
            "</script>")
    List<PatientRegistCountVO> countRegistByPatientIds(@Param("ids") Collection<Long> ids);

    /**
     * 患者主索引列表的总数。
     *
     * <p>关键字搜索刻意写成 UNION 各分支各走索引，而不是 {@code WHERE (a LIKE ... OR b LIKE ...)}：
     * 只要 OR 里有一个 {@code %kw%}，优化器就退化成整表扫宽行（biz_patient 单行含 address/allergy_history 等宽列，
     * 29.4 万行实测 4804ms）。
     *
     * <p>姓名与身份证两支必须 FORCE INDEX 到专用覆盖索引（699 号 SQL 的 idx_empi_name / idx_empi_idcard，尾列带
     * del_flag + merge_status）：不钉死索引时优化器按「del_flag 等值」去挑 idx_patient_create 做 ref，再逐行过滤 LIKE，
     * 等于扫 14.5 万行宽行——身份证前缀（如「4301」命中 9.7 万条湖南证号）实测 4935ms，钉到覆盖索引后 155ms。
     * 病历号/电话两支本身走 uk_patient_no / idx_phone 的 range，加 FORCE 反而在带 merge_status 时退化，故不加。
     *
     * @param keyword       关键字（已 trim，可为 null）
     * @param missingIdCard 只查无身份证档案（可为 null）
     * @param includeShadow 是否含影子档案（false = 只看 merge_status=0 的在册主档）
     */
    @Select("""
            <script>
            <choose>
              <when test="keyword != null and keyword != ''">
                SELECT COUNT(*) FROM (
                  SELECT id FROM biz_patient FORCE INDEX(idx_empi_name) WHERE del_flag = 0
                  <if test="includeShadow == null or !includeShadow">AND merge_status = 0</if>
                  <if test="missingIdCard != null and missingIdCard">AND (id_card IS NULL OR id_card = '')</if>
                  AND patient_name LIKE CONCAT('%', #{keyword}, '%')
                  UNION
                  SELECT id FROM biz_patient WHERE del_flag = 0
                  <if test="includeShadow == null or !includeShadow">AND merge_status = 0</if>
                  <if test="missingIdCard != null and missingIdCard">AND (id_card IS NULL OR id_card = '')</if>
                  AND patient_no LIKE CONCAT(#{keyword}, '%')
                  UNION
                  SELECT id FROM biz_patient WHERE del_flag = 0
                  <if test="includeShadow == null or !includeShadow">AND merge_status = 0</if>
                  <if test="missingIdCard != null and missingIdCard">AND (id_card IS NULL OR id_card = '')</if>
                  AND phone LIKE CONCAT(#{keyword}, '%')
                  UNION
                  SELECT id FROM biz_patient FORCE INDEX(idx_empi_idcard) WHERE del_flag = 0
                  <if test="includeShadow == null or !includeShadow">AND merge_status = 0</if>
                  <if test="missingIdCard != null and missingIdCard">AND (id_card IS NULL OR id_card = '')</if>
                  AND id_card LIKE CONCAT(#{keyword}, '%')
                ) x
              </when>
              <otherwise>
                SELECT COUNT(*) FROM biz_patient WHERE del_flag = 0
                <if test="includeShadow == null or !includeShadow">AND merge_status = 0</if>
                <if test="missingIdCard != null and missingIdCard">AND (id_card IS NULL OR id_card = '')</if>
              </otherwise>
            </choose>
            </script>
            """)
    long countIndexPage(@Param("keyword") String keyword,
                        @Param("missingIdCard") Boolean missingIdCard,
                        @Param("includeShadow") Boolean includeShadow);

    /**
     * 患者主索引列表的当前页主键（先取 id 再按 id 取明细，与 {@link #countIndexPage} 同一口径）。
     *
     * <p>不能直接用 {@code WHERE (4 列 OR) ORDER BY id DESC LIMIT n} 翻页：排序键是主键，优化器就按 PRIMARY 逆序扫、
     * 逐行套 OR 过滤，命中率越低扫得越满——「张伟」42 条要逆序扫 29 万行（1817ms），「P0001」0 条直接扫全表（6193ms），
     * 而命中 1.6 万条的「张」反而只要 344ms。
     *
     * <p>这里 UNION 各分支各走自己的索引（姓名/身份证 FORCE 到覆盖索引，见 699 号 SQL），把全部命中 id 物化后统一
     * ORDER BY id DESC，再由分页拦截器切 LIMIT。总数仍由 countIndexPage 算，本方法 {@code setSearchCount(false)}。
     */
    @Select("""
            <script>
            SELECT id FROM (
            <choose>
              <when test="keyword != null and keyword != ''">
                SELECT id FROM biz_patient FORCE INDEX(idx_empi_name) WHERE del_flag = 0
                <if test="includeShadow == null or !includeShadow">AND merge_status = 0</if>
                <if test="missingIdCard != null and missingIdCard">AND (id_card IS NULL OR id_card = '')</if>
                AND patient_name LIKE CONCAT('%', #{keyword}, '%')
                UNION
                SELECT id FROM biz_patient WHERE del_flag = 0
                <if test="includeShadow == null or !includeShadow">AND merge_status = 0</if>
                <if test="missingIdCard != null and missingIdCard">AND (id_card IS NULL OR id_card = '')</if>
                AND patient_no LIKE CONCAT(#{keyword}, '%')
                UNION
                SELECT id FROM biz_patient WHERE del_flag = 0
                <if test="includeShadow == null or !includeShadow">AND merge_status = 0</if>
                <if test="missingIdCard != null and missingIdCard">AND (id_card IS NULL OR id_card = '')</if>
                AND phone LIKE CONCAT(#{keyword}, '%')
                UNION
                SELECT id FROM biz_patient FORCE INDEX(idx_empi_idcard) WHERE del_flag = 0
                <if test="includeShadow == null or !includeShadow">AND merge_status = 0</if>
                <if test="missingIdCard != null and missingIdCard">AND (id_card IS NULL OR id_card = '')</if>
                AND id_card LIKE CONCAT(#{keyword}, '%')
              </when>
              <otherwise>
                SELECT id FROM biz_patient WHERE del_flag = 0
                <if test="includeShadow == null or !includeShadow">AND merge_status = 0</if>
                <if test="missingIdCard != null and missingIdCard">AND (id_card IS NULL OR id_card = '')</if>
              </otherwise>
            </choose>
            ) u ORDER BY id DESC
            </script>
            """)
    IPage<Long> selectIndexIdPage(IPage<Long> page,
                                  @Param("keyword") String keyword,
                                  @Param("missingIdCard") Boolean missingIdCard,
                                  @Param("includeShadow") Boolean includeShadow);
}
