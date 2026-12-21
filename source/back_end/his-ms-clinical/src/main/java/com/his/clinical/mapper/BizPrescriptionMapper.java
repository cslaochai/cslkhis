package com.his.clinical.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.clinical.entity.BizPrescription;
import com.his.clinical.vo.ChronicStatDiseaseVO;
import com.his.clinical.vo.ChronicStatVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 处方Mapper
 */
@Mapper
public interface BizPrescriptionMapper extends BaseMapper<BizPrescription> {

    /**
     * 长处方侧统计（近 90 天）：处方总数、长处方数、其中超 4 周条数。
     *
     * <p>分母只算已提交后的有效处方（2-待审方/3-已审方/4-已发药）：草稿不是诊疗行为，作废与退药不该计入合规分母。
     */
    @Select("SELECT "
            + "CAST(COUNT(*) AS SIGNED) AS rxTotal90d, "
            + "CAST(COALESCE(SUM(CASE WHEN is_long_prescription = 1 THEN 1 ELSE 0 END), 0) AS SIGNED) AS longRx90d, "
            + "CAST(COALESCE(SUM(CASE WHEN is_long_prescription = 1 AND long_prescription_days > 28 THEN 1 ELSE 0 END), 0) AS SIGNED) AS longRxOver30d "
            + "FROM biz_prescription "
            + "WHERE del_flag = 0 AND prescription_status IN (2, 3, 4) "
            + "AND create_time >= DATE_SUB(CURDATE(), INTERVAL 90 DAY)")
    ChronicStatVO longRxStat();

    /**
     * 近 180 天长处方的病种分布（Top 5）：回答「长处方的量压在哪几个病种上」。
     */
    @Select("SELECT long_prescription_disease_name AS diseaseName, long_prescription_disease_code AS diseaseCode, "
            + "CAST(COUNT(*) AS SIGNED) AS count "
            + "FROM biz_prescription "
            + "WHERE del_flag = 0 AND is_long_prescription = 1 AND prescription_status IN (2, 3, 4) "
            + "AND long_prescription_disease_name IS NOT NULL AND long_prescription_disease_name <> '' "
            + "AND create_time >= DATE_SUB(CURDATE(), INTERVAL 180 DAY) "
            + "GROUP BY long_prescription_disease_name, long_prescription_disease_code "
            + "ORDER BY count DESC LIMIT 5")
    List<ChronicStatDiseaseVO> topLongRxDiseases();
}
