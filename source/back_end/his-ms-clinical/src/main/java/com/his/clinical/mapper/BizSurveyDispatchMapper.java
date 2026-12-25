package com.his.clinical.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.clinical.entity.BizSurveyDispatch;
import com.his.clinical.vo.SurveyDayDispatchVO;
import com.his.clinical.vo.SurveyDispatchStatRowVO;
import com.his.clinical.vo.SurveyDispatchVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 满意度发放/回收台账 Mapper。
 */
@Mapper
public interface BizSurveyDispatchMapper extends BaseMapper<BizSurveyDispatch> {

    /**
     * 发放/回收分页。
     *
     * <p>{@code overdue} 在 SQL 里现算（状态<3 且已过 expire_time）：
     * 不建定时任务去翻 dispatch_status，否则会出现「日期已过、状态还没刷」的漂移窗口。
     */
    @Select("""
            <script>
            SELECT d.*, CASE WHEN d.dispatch_status &lt; 3 AND d.expire_time IS NOT NULL
                              AND d.expire_time &lt; NOW() THEN 1 ELSE 0 END AS overdue
              FROM biz_survey_dispatch d
             WHERE d.del_flag = 0
               <if test="keyword != null and keyword != ''">
                 AND (d.dispatch_no LIKE CONCAT('%', #{keyword}, '%')
                   OR d.patient_name LIKE CONCAT('%', #{keyword}, '%'))
               </if>
               <if test="patientId != null"> AND d.patient_id = #{patientId}</if>
               <if test="sourceType != null"> AND d.source_type = #{sourceType}</if>
               <if test="dispatchStatus != null"> AND d.dispatch_status = #{dispatchStatus}</if>
               <if test="channel != null"> AND d.channel = #{channel}</if>
               <if test="overdueOnly != null and overdueOnly == true">
                 AND d.dispatch_status &lt; 3 AND d.expire_time IS NOT NULL AND d.expire_time &lt; NOW()
               </if>
               <if test="dateFrom != null and dateFrom != ''"> AND d.create_time &gt;= #{dateFrom}</if>
               <if test="dateTo != null and dateTo != ''"> AND d.create_time &lt;= CONCAT(#{dateTo}, ' 23:59:59')</if>
               <if test="scopeDeptIds != null and scopeDeptIds.size() > 0">
                 AND d.dept_id IN
                 <foreach collection="scopeDeptIds" item="sd" open="(" separator="," close=")">#{sd}</foreach>
               </if>
             ORDER BY d.id DESC
            </script>
            """)
    List<SurveyDispatchVO> selectDispatchPage(IPage<SurveyDispatchVO> page,
                                              @Param("keyword") String keyword,
                                              @Param("patientId") Long patientId,
                                              @Param("sourceType") Integer sourceType,
                                              @Param("dispatchStatus") Integer dispatchStatus,
                                              @Param("channel") Integer channel,
                                              @Param("overdueOnly") Boolean overdueOnly,
                                              @Param("dateFrom") String dateFrom,
                                              @Param("dateTo") String dateTo,
                                              @Param("scopeDeptIds") List<Long> scopeDeptIds);

    @Select("SELECT d.* FROM biz_survey_dispatch d WHERE d.id = #{id} AND d.del_flag = 0")
    BizSurveyDispatch selectDispatchById(@Param("id") Long id);

    /**
     * 同一次来源是否已发放过（幂等：撞 uk_survey_dispatch_source 之前先问一次，返回既有单）
     */
    @Select("SELECT * FROM biz_survey_dispatch WHERE del_flag = 0 "
            + "AND source_type = #{sourceType} AND source_id = #{sourceId} AND template_id = #{templateId} LIMIT 1")
    BizSurveyDispatch selectBySource(@Param("sourceType") Integer sourceType,
                                     @Param("sourceId") Long sourceId,
                                     @Param("templateId") Long templateId);

    /**
     * 看板发放侧的一次聚合：按「渠道 × 状态」分组，同时给出区间内条数与超截止条数。
     *
     * <p>看板原来打三条 SQL（状态分布 / 渠道分布 / 超截止未回收），三条都扫同一张
     * {@code biz_survey_dispatch}。合并成一条分组查询后：
     * 状态合计 = 同状态各行 cntInRange 相加；渠道合计 = 同渠道各行相加；超截止 = 各行 overdue 相加。
     * 注意超截止与日期区间无关（原 countOverdue 就不带日期条件），所以它在 CASE 里单独算，不吃区间过滤。
     */
    @Select("""
            <script>
            SELECT d.channel AS channel,
                   d.dispatch_status AS status,
                   COUNT(CASE WHEN (#{dateFrom} IS NULL OR d.create_time &gt;= #{dateFrom})
                                AND (#{dateTo} IS NULL
                                     OR d.create_time &lt;= CONCAT(#{dateTo}, ' 23:59:59'))
                         THEN 1 END) AS cntInRange,
                   COUNT(CASE WHEN d.dispatch_status &lt; 3 AND d.expire_time IS NOT NULL
                                AND d.expire_time &lt; NOW() THEN 1 END) AS overdue
              FROM biz_survey_dispatch d
             WHERE d.del_flag = 0
               <if test="templateId != null"> AND d.template_id = #{templateId}</if>
               <if test="sourceType != null"> AND d.source_type = #{sourceType}</if>
               <if test="scopeDeptIds != null and scopeDeptIds.size() > 0">
                 AND d.dept_id IN
                 <foreach collection="scopeDeptIds" item="sd" open="(" separator="," close=")">#{sd}</foreach>
               </if>
             GROUP BY d.channel, d.dispatch_status
            </script>
            """)
    List<SurveyDispatchStatRowVO> statDashboard(@Param("templateId") Long templateId,
                                                @Param("sourceType") Integer sourceType,
                                                @Param("dateFrom") String dateFrom,
                                                @Param("dateTo") String dateTo,
                                                @Param("scopeDeptIds") List<Long> scopeDeptIds);

    /**
     * 近 30 日发放趋势：按发放日（create_time）分组的发放数与已回收数。
     *
     * <p>只扫 {@code biz_survey_dispatch} 一张表、只回 3 列，走
     * {@code idx_survey_disp_del_create(del_flag, create_time)} 覆盖索引，不回表。
     * 窗口写死 30 天与看板口径一致，别改成"全时段"——那会把这张表变成增长型全表扫。
     */
    @Select("""
            <script>
            SELECT DATE_FORMAT(d.create_time, '%Y-%m-%d') AS statDate,
                   COUNT(*) AS cnt,
                   COUNT(CASE WHEN d.dispatch_status = 3 THEN 1 END) AS recycled
              FROM biz_survey_dispatch d
             WHERE d.del_flag = 0
               AND d.create_time &gt;= DATE_SUB(CURDATE(), INTERVAL 30 DAY)
               <if test="templateId != null"> AND d.template_id = #{templateId}</if>
               <if test="scopeDeptIds != null and scopeDeptIds.size() > 0">
                 AND d.dept_id IN
                 <foreach collection="scopeDeptIds" item="sd" open="(" separator="," close=")">#{sd}</foreach>
               </if>
             GROUP BY DATE_FORMAT(d.create_time, '%Y-%m-%d')
             ORDER BY statDate ASC
            </script>
            """)
    List<SurveyDayDispatchVO> statByDay(@Param("templateId") Long templateId,
                                        @Param("scopeDeptIds") List<Long> scopeDeptIds);
}
