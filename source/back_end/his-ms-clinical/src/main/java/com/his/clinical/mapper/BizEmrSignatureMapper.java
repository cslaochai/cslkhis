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
     * 今天新增签名数
     */
    @Select("SELECT COUNT(*) FROM biz_emr_signature WHERE del_flag = 0 AND signed_time >= #{from}")
    long countSignedAfter(@Param("from") java.time.LocalDateTime from);

    @Select("SELECT MAX(signed_time) FROM biz_emr_signature WHERE del_flag = 0")
    java.time.LocalDateTime selectLastSignedTime();

    /**
     * 签名看板的一次性聚合（总条数 / 有效 / 作废 / 待验签 / 验签失败 / 业务类型数）。
     *
     * <p>原实现 selectList 把全表签名行捞进 Java 再循环统计（实测 1.1~1.3s），这里改成一次扫表。
     * 码值口径：sign_status=1 有效、verify_status 0 未校验 / 2 失败（SignStatusEnum / SignVerifyStatusEnum）。
     */
    @Select("""
            SELECT COUNT(*) AS total,
                   IFNULL(SUM(CASE WHEN sign_status = 1 THEN 1 ELSE 0 END), 0) AS valid,
                   IFNULL(SUM(CASE WHEN sign_status <> 1 THEN 1 ELSE 0 END), 0) AS invalid,
                   IFNULL(SUM(CASE WHEN sign_status = 1 AND verify_status = 0 THEN 1 ELSE 0 END), 0) AS unchecked,
                   IFNULL(SUM(CASE WHEN sign_status = 1 AND verify_status = 2 THEN 1 ELSE 0 END), 0) AS failed,
                   COUNT(DISTINCT biz_type) AS bizTypeCount
            FROM biz_emr_signature
            WHERE del_flag = 0
            """)
    com.his.clinical.vo.SignatureSummaryCountVO selectSummaryCount();

    /**
     * 看板「已签业务类型」清单（去重后通常 ≤9 条，用于拼业务类型名）。
     */
    @Select("SELECT DISTINCT biz_type FROM biz_emr_signature WHERE del_flag = 0 AND biz_type IS NOT NULL "
            + "ORDER BY biz_type")
    java.util.List<Integer> selectDistinctBizTypes();
}
