package com.his.outpatient.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.outpatient.entity.Emergency;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface EmergencyMapper extends BaseMapper<Emergency> {

    /**
     * 滞留住候诊收口：候诊中且入急诊早于 cutoff 的单子统一置「离院」。
     *
     * <p>{@code finish_time} 写「入急诊 + staleHours」而不是 NOW()：补跑历史时用 NOW()
     * 会把停留算成好几天，与日终队列 {@code end_time} 写当天 23:59:59 是同一口径。
     *
     * <p>{@code remark} 只追加一次，重复跑不叠加（判据用同一段 marker 文本）。
     *
     * <p>只认 {@code emergency_status = 1} 候诊：诊治中/留观跨日是正常的临床过程，
     * 有自己的时限预警，不能被这条扫掉。
     *
     * @param cutoff     收口线（现在 - 阈值小时），早于它的单子算滞留
     * @param staleHours 阈值小时数，只用来算 finish_time
     * @param marker     留痕文案
     * @param operator   操作人
     * @return 实际收口条数
     */
    @Update("""
            UPDATE biz_emergency
               SET emergency_status = 5,
                   finish_time = DATE_ADD(admission_time, INTERVAL #{staleHours} HOUR),
                   remark = CASE WHEN remark LIKE '%急诊滞留收口%' THEN remark
                                 ELSE CONCAT(COALESCE(remark, ''), #{marker}) END,
                   update_by = #{operator},
                   update_time = NOW()
             WHERE del_flag = 0
               AND emergency_status = 1
               AND admission_time IS NOT NULL
               AND admission_time < #{cutoff}
            """)
    int closeStaleWaiting(@Param("cutoff") LocalDateTime cutoff,
                          @Param("staleHours") int staleHours,
                          @Param("marker") String marker,
                          @Param("operator") String operator);
}