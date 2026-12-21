package com.his.clinical.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.clinical.entity.BizEmrSignature;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface BizEmrSignatureMapper extends BaseMapper<BizEmrSignature> {

    /**
     * 取对象最近一次签名（用于签名链的 prev 指针）
     */
    @Select("SELECT * FROM biz_emr_signature WHERE del_flag = 0 "
            + "AND biz_type = #{bizType} AND biz_id = #{bizId} "
            + "ORDER BY chain_no DESC, id DESC LIMIT 1")
    BizEmrSignature selectLastByBiz(@Param("bizType") Integer bizType, @Param("bizId") Long bizId);

    /**
     * 对象当前有效的签名（sign_status=1），可能为空
     */
    @Select("SELECT * FROM biz_emr_signature WHERE del_flag = 0 "
            + "AND biz_type = #{bizType} AND biz_id = #{bizId} AND sign_status = 1 "
            + "ORDER BY chain_no DESC, id DESC LIMIT 1")
    BizEmrSignature selectCurrentByBiz(@Param("bizType") Integer bizType, @Param("bizId") Long bizId);

    /**
     * 对象已有签名条数 → chain_no = count + 1
     */
    @Select("SELECT COUNT(*) FROM biz_emr_signature WHERE del_flag = 0 "
            + "AND biz_type = #{bizType} AND biz_id = #{bizId}")
    int countByBiz(@Param("bizType") Integer bizType, @Param("bizId") Long bizId);

    /**
     * 签名号已用条数（SIG+yyyyMMdd 前缀）
     */
    @Select("SELECT COUNT(*) FROM biz_emr_signature WHERE del_flag = 0 AND sign_no LIKE CONCAT(#{prefix}, '%')")
    long countBySignNoPrefix(@Param("prefix") String prefix);

    /**
     * 号段前缀下已用的最大签名号（不滤 del_flag：唯一索引 uk_sign_no 覆盖全表行，软删的号也不能再发）
     */
    @Select("SELECT MAX(sign_no) FROM biz_emr_signature WHERE sign_no LIKE CONCAT(#{prefix}, '%')")
    String selectMaxSignNoByPrefix(@Param("prefix") String prefix);

    /**
     * 签名看板的按业务类型聚合：一行一个 biz_type，Java 侧相加即总数。
     *
     * <p>原来看板打 4 条 SQL（整体聚合 / DISTINCT biz_type / 当日新增 / 最后签名时间），
     * 其中 `SELECT DISTINCT biz_type` 没有 (del_flag, biz_type) 前导索引，走全表 + filesort（实测 611ms）；
     * 合并成一条分组聚合后由覆盖索引 idx_sig_sum 一次扫完：各组相加 = 总数，
     * SUM(signed_time >= dayStart) = 当日新增，MAX(signed_time) = 最后签名时间。
     * 码值口径：sign_status=1 有效、verify_status 0 未校验 / 2 失败（SignStatusEnum / SignVerifyStatusEnum）。
     */
    @Select("""
            SELECT biz_type AS bizType,
                   COUNT(*) AS total,
                   IFNULL(SUM(CASE WHEN sign_status = 1 THEN 1 ELSE 0 END), 0) AS valid,
                   IFNULL(SUM(CASE WHEN sign_status <> 1 THEN 1 ELSE 0 END), 0) AS invalid,
                   IFNULL(SUM(CASE WHEN sign_status = 1 AND verify_status = 0 THEN 1 ELSE 0 END), 0) AS unchecked,
                   IFNULL(SUM(CASE WHEN sign_status = 1 AND verify_status = 2 THEN 1 ELSE 0 END), 0) AS failed,
                   IFNULL(SUM(CASE WHEN signed_time >= #{dayStart} THEN 1 ELSE 0 END), 0) AS todayCount,
                   MAX(signed_time) AS lastSignedTime
            FROM biz_emr_signature
            WHERE del_flag = 0
            GROUP BY biz_type
            """)
    java.util.List<com.his.clinical.vo.SignatureBizTypeStatVO> selectSummaryByBizType(
            @Param("dayStart") java.time.LocalDateTime dayStart);
}
