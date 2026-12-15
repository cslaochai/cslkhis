package com.his.clinical.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.clinical.entity.BizChronicRecord;
import com.his.clinical.vo.ChronicStatVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface BizChronicRecordMapper extends BaseMapper<BizChronicRecord> {

    /**
     * 档案侧统计：在管/有效/30天内到期/已过期/本月新认定。
     *
     * <p>「有效」与「已过期」都由 valid_to 现算，库里不落状态列——过期是时间推移的结果，不是人改出来的状态。
     * SUM 在 MySQL 里是 DECIMAL，统一 CAST AS SIGNED 让 MyBatis 映射到 Integer。
     */
    @Select("SELECT "
            + "CAST(COALESCE(SUM(CASE WHEN confirm_status = 1 THEN 1 ELSE 0 END), 0) AS SIGNED) AS activeTotal, "
            + "CAST(COALESCE(SUM(CASE WHEN confirm_status = 1 AND (valid_to IS NULL OR valid_to >= CURDATE()) THEN 1 ELSE 0 END), 0) AS SIGNED) AS validCount, "
            + "CAST(COALESCE(SUM(CASE WHEN confirm_status = 1 AND valid_to IS NOT NULL AND valid_to >= CURDATE() "
            + "AND valid_to <= DATE_ADD(CURDATE(), INTERVAL 30 DAY) THEN 1 ELSE 0 END), 0) AS SIGNED) AS expiringCount, "
            + "CAST(COALESCE(SUM(CASE WHEN confirm_status = 1 AND valid_to IS NOT NULL AND valid_to < CURDATE() THEN 1 ELSE 0 END), 0) AS SIGNED) AS expiredCount, "
            + "CAST(COALESCE(SUM(CASE WHEN confirm_status = 1 AND confirm_time >= DATE_FORMAT(CURDATE(), '%Y-%m-01') THEN 1 ELSE 0 END), 0) AS SIGNED) AS monthNewCount "
            + "FROM biz_chronic_record WHERE del_flag = 0")
    ChronicStatVO archiveStat();
}
