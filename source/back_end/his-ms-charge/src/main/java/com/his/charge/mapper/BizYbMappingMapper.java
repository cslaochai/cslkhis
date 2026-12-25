package com.his.charge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.charge.dto.YbMappingPageQueryDTO;
import com.his.charge.entity.BizYbMapping;
import com.his.charge.vo.YbMappingListVO;
import com.his.charge.vo.YbMappingMatchVO;
import com.his.charge.vo.YbMappingStatsVO;
import com.his.charge.vo.YbUnmappedItemVO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

/**
 * 医保目录对照 Mapper。
 */
@Mapper
public interface BizYbMappingMapper extends BaseMapper<BizYbMapping> {

    /**
     * 解对照物理删（uk_item 不含 del_flag，软删会占键 → 铁律见 BizYbMapping 注释）
     */
    @Delete("DELETE FROM biz_yb_mapping WHERE item_type = #{itemType} AND item_id = #{itemId}")
    int purgeByItem(@Param("itemType") Integer itemType, @Param("itemId") Long itemId);

    /**
     * 按院内编码解对照物理删（6-账单项目无字典主键，只能按编码删）
     */
    @Delete("DELETE FROM biz_yb_mapping WHERE item_type = #{itemType} AND item_code = #{itemCode}")
    int purgeByItemCode(@Param("itemType") Integer itemType, @Param("itemCode") String itemCode);

    // 对照工作台分页（四类型各一条；LEFT JOIN 才能同时出「未对照」行）

    @Select("""
            SELECT m.id AS mapping_id, 1 AS item_type, d.id AS item_id,
                   d.drug_code AS item_code, d.drug_name AS item_name,
                   d.specification AS spec, d.retail_price AS price, d.status AS item_status,
                   m.yb_code, m.yb_name, m.match_type, m.mapped_by, m.mapped_time,
                   c.insurance_level, c.pay_ratio
            FROM sys_drug d
            LEFT JOIN biz_yb_mapping m ON m.item_type = 1 AND m.item_id = d.id
            LEFT JOIN biz_yb_catalog c ON c.id = m.catalog_id
            WHERE d.del_flag = 0
              AND (#{q.keyword} IS NULL OR d.drug_name LIKE CONCAT('%', #{q.keyword}, '%')
                   OR d.drug_code LIKE CONCAT('%', #{q.keyword}, '%')
                   OR m.yb_code LIKE CONCAT('%', #{q.keyword}, '%')
                   OR m.yb_name LIKE CONCAT('%', #{q.keyword}, '%'))
              AND (#{q.mapStatus} IS NULL
                   OR (#{q.mapStatus} = 1 AND m.id IS NOT NULL)
                   OR (#{q.mapStatus} = 0 AND m.id IS NULL))
              AND (#{q.itemStatus} IS NULL OR d.status = #{q.itemStatus})
            ORDER BY IF(m.id IS NULL, 0, 1), d.drug_code
            """)
    IPage<YbMappingListVO> selectDrugPage(IPage<YbMappingListVO> page, @Param("q") YbMappingPageQueryDTO q);

    @Select("""
            SELECT m.id AS mapping_id, 2 AS item_type, t.id AS item_id,
                   t.item_code AS item_code, t.item_name AS item_name,
                   NULL AS spec, t.price AS price, t.status AS item_status,
                   m.yb_code, m.yb_name, m.match_type, m.mapped_by, m.mapped_time,
                   c.insurance_level, c.pay_ratio
            FROM sys_treatment_item t
            LEFT JOIN biz_yb_mapping m ON m.item_type = 2 AND m.item_id = t.id
            LEFT JOIN biz_yb_catalog c ON c.id = m.catalog_id
            WHERE t.del_flag = 0
              AND (#{q.keyword} IS NULL OR t.item_name LIKE CONCAT('%', #{q.keyword}, '%')
                   OR t.item_code LIKE CONCAT('%', #{q.keyword}, '%')
                   OR m.yb_code LIKE CONCAT('%', #{q.keyword}, '%')
                   OR m.yb_name LIKE CONCAT('%', #{q.keyword}, '%'))
              AND (#{q.mapStatus} IS NULL
                   OR (#{q.mapStatus} = 1 AND m.id IS NOT NULL)
                   OR (#{q.mapStatus} = 0 AND m.id IS NULL))
              AND (#{q.itemStatus} IS NULL OR t.status = #{q.itemStatus})
            ORDER BY IF(m.id IS NULL, 0, 1), t.item_code
            """)
    IPage<YbMappingListVO> selectTreatmentPage(IPage<YbMappingListVO> page, @Param("q") YbMappingPageQueryDTO q);

    @Select("""
            SELECT m.id AS mapping_id, 3 AS item_type, l.id AS item_id,
                   l.item_code AS item_code, l.item_name AS item_name,
                   l.specimen_type AS spec, l.price AS price, l.status AS item_status,
                   m.yb_code, m.yb_name, m.match_type, m.mapped_by, m.mapped_time,
                   c.insurance_level, c.pay_ratio
            FROM sys_laboratory_item l
            LEFT JOIN biz_yb_mapping m ON m.item_type = 3 AND m.item_id = l.id
            LEFT JOIN biz_yb_catalog c ON c.id = m.catalog_id
            WHERE l.del_flag = 0
              AND (#{q.keyword} IS NULL OR l.item_name LIKE CONCAT('%', #{q.keyword}, '%')
                   OR l.item_code LIKE CONCAT('%', #{q.keyword}, '%')
                   OR m.yb_code LIKE CONCAT('%', #{q.keyword}, '%')
                   OR m.yb_name LIKE CONCAT('%', #{q.keyword}, '%'))
              AND (#{q.mapStatus} IS NULL
                   OR (#{q.mapStatus} = 1 AND m.id IS NOT NULL)
                   OR (#{q.mapStatus} = 0 AND m.id IS NULL))
              AND (#{q.itemStatus} IS NULL OR l.status = #{q.itemStatus})
            ORDER BY IF(m.id IS NULL, 0, 1), l.item_code
            """)
    IPage<YbMappingListVO> selectLaboratoryPage(IPage<YbMappingListVO> page, @Param("q") YbMappingPageQueryDTO q);

    @Select("""
            SELECT m.id AS mapping_id, 4 AS item_type, s.id AS item_id,
                   s.consumable_code AS item_code, s.consumable_name AS item_name,
                   s.specification AS spec, s.retail_price AS price, s.status AS item_status,
                   m.yb_code, m.yb_name, m.match_type, m.mapped_by, m.mapped_time,
                   c.insurance_level, c.pay_ratio
            FROM sys_consumable s
            LEFT JOIN biz_yb_mapping m ON m.item_type = 4 AND m.item_id = s.id
            LEFT JOIN biz_yb_catalog c ON c.id = m.catalog_id
            WHERE s.del_flag = 0
              AND (#{q.keyword} IS NULL OR s.consumable_name LIKE CONCAT('%', #{q.keyword}, '%')
                   OR s.consumable_code LIKE CONCAT('%', #{q.keyword}, '%')
                   OR m.yb_code LIKE CONCAT('%', #{q.keyword}, '%')
                   OR m.yb_name LIKE CONCAT('%', #{q.keyword}, '%'))
              AND (#{q.mapStatus} IS NULL
                   OR (#{q.mapStatus} = 1 AND m.id IS NOT NULL)
                   OR (#{q.mapStatus} = 0 AND m.id IS NULL))
              AND (#{q.itemStatus} IS NULL OR s.status = #{q.itemStatus})
            ORDER BY IF(m.id IS NULL, 0, 1), s.consumable_code
            """)
    IPage<YbMappingListVO> selectConsumablePage(IPage<YbMappingListVO> page, @Param("q") YbMappingPageQueryDTO q);

    /**
     * 检查项目分页（sys_inspection_item：CT／MR／DR／超声／内镜／心电）。
     *
     * <p>与诊疗项目分表存放，主键有交集，所以对照侧 item_type 单列 5，不能并进 2。
     */
    @Select("""
            SELECT m.id AS mapping_id, 5 AS item_type, i.id AS item_id,
                   i.item_code AS item_code, i.item_name AS item_name,
                   i.body_part AS spec, i.price AS price, i.status AS item_status,
                   m.yb_code, m.yb_name, m.match_type, m.mapped_by, m.mapped_time,
                   c.insurance_level, c.pay_ratio
            FROM sys_inspection_item i
            LEFT JOIN biz_yb_mapping m ON m.item_type = 5 AND m.item_id = i.id
            LEFT JOIN biz_yb_catalog c ON c.id = m.catalog_id
            WHERE i.del_flag = 0
              AND (#{q.keyword} IS NULL OR i.item_name LIKE CONCAT('%', #{q.keyword}, '%')
                   OR i.item_code LIKE CONCAT('%', #{q.keyword}, '%')
                   OR m.yb_code LIKE CONCAT('%', #{q.keyword}, '%')
                   OR m.yb_name LIKE CONCAT('%', #{q.keyword}, '%'))
              AND (#{q.mapStatus} IS NULL
                   OR (#{q.mapStatus} = 1 AND m.id IS NOT NULL)
                   OR (#{q.mapStatus} = 0 AND m.id IS NULL))
              AND (#{q.itemStatus} IS NULL OR i.status = #{q.itemStatus})
            ORDER BY IF(m.id IS NULL, 0, 1), i.item_code
            """)
    IPage<YbMappingListVO> selectExaminationPage(IPage<YbMappingListVO> page, @Param("q") YbMappingPageQueryDTO q);

    /**
     * 账单项目分页（item_type = 6，字典外编码）。
     *
     * <p>数据源是 {@code biz_settlement_bill_item} 里「真实记过账、但五张院内字典都查不到」的编码
     * （急诊诊查费 JZCF、住院床位费 BED-STD-3、早期英文码 LAB-CBC 等，历史上绕过字典直接记账）。
     * 没有字典主键，item_id 恒 0，对照只能按 item_code 挂。
     *
     * <p>派生表按 item_code 聚合（同一编码多行只出一条），命中行数多的排前面 —— 未归口编码
     * 先处理高频的，报盘收益最大。
     */
    @Select("""
            SELECT m.id AS mapping_id, 6 AS item_type, 0 AS item_id,
                   g.item_code AS item_code, g.item_name AS item_name,
                   NULL AS spec, g.price AS price, 1 AS item_status,
                   m.yb_code, m.yb_name, m.match_type, m.mapped_by, m.mapped_time,
                   c.insurance_level, c.pay_ratio
            FROM (
                SELECT bi.item_code AS item_code,
                       MAX(bi.item_name) AS item_name,
                       MAX(bi.price) AS price,
                       COUNT(*) AS row_cnt
                FROM biz_settlement_bill_item bi
                WHERE bi.del_flag = 0
                  AND bi.item_code IS NOT NULL AND bi.item_code <> ''
                  AND NOT EXISTS (SELECT 1 FROM sys_drug d WHERE d.del_flag = 0
                        AND CONVERT(d.drug_code USING utf8mb4) COLLATE utf8mb4_general_ci
                          = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
                  AND NOT EXISTS (SELECT 1 FROM sys_treatment_item t WHERE t.del_flag = 0
                        AND CONVERT(t.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
                          = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
                  AND NOT EXISTS (SELECT 1 FROM sys_laboratory_item l WHERE l.del_flag = 0
                        AND CONVERT(l.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
                          = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
                  AND NOT EXISTS (SELECT 1 FROM sys_consumable s WHERE s.del_flag = 0
                        AND CONVERT(s.consumable_code USING utf8mb4) COLLATE utf8mb4_general_ci
                          = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
                  AND NOT EXISTS (SELECT 1 FROM sys_inspection_item i WHERE i.del_flag = 0
                        AND CONVERT(i.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
                          = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
                  /* 已在其它类型挂过对照的编码（ZCF/GHF/诊查费加收等虚拟费用行走 type=2 按编码挂）
                     不进待归口清单，否则同一编码会出现两行对照 */
                  AND NOT EXISTS (SELECT 1 FROM biz_yb_mapping mx WHERE mx.del_flag = 0 AND mx.item_type <> 6
                        AND CONVERT(mx.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
                          = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
                GROUP BY bi.item_code
            ) g
            LEFT JOIN biz_yb_mapping m ON m.item_type = 6 AND m.del_flag = 0
                   AND CONVERT(m.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
                     = CONVERT(g.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
            LEFT JOIN biz_yb_catalog c ON c.id = m.catalog_id
            WHERE (#{q.keyword} IS NULL OR g.item_name LIKE CONCAT('%', #{q.keyword}, '%')
                   OR g.item_code LIKE CONCAT('%', #{q.keyword}, '%')
                   OR m.yb_code LIKE CONCAT('%', #{q.keyword}, '%')
                   OR m.yb_name LIKE CONCAT('%', #{q.keyword}, '%'))
              AND (#{q.mapStatus} IS NULL
                   OR (#{q.mapStatus} = 1 AND m.id IS NOT NULL)
                   OR (#{q.mapStatus} = 0 AND m.id IS NULL))
            ORDER BY g.row_cnt DESC, IF(m.id IS NULL, 0, 1)
            """)
    IPage<YbMappingListVO> selectLedgerPage(IPage<YbMappingListVO> page, @Param("q") YbMappingPageQueryDTO q);

    // 结算报关反查（账单行 → 国家医保编码）

    /**
     * 按院内项目编码批量取对照结果，供 2204/2301/2206/2207 报文组装。
     *
     * <p>账单行只留院内编码快照（biz_settlement_bill_item 无院内项目主键），所以按 item_code 反查；
     * 同一编码可能同时存在于药品与耗材字典，调用侧用 (item_type, item_code) 复合键消歧。
     * 一次 IN 捞全账单行，禁止逐行 selectOne。走 idx_yb_mapping_item_code。
     */
    @Select("""
            <script>
            SELECT m.item_type, m.item_code, m.yb_code, m.yb_name,
                   c.insurance_level, c.pay_ratio
            FROM biz_yb_mapping m
            LEFT JOIN biz_yb_catalog c ON c.id = m.catalog_id
            WHERE m.del_flag = 0
              AND m.item_code IN
            <foreach collection="itemCodes" item="code" open="(" separator="," close=")">#{code}</foreach>
            </script>
            """)
    List<YbMappingMatchVO> selectMatchByItemCodes(@Param("itemCodes") Collection<String> itemCodes);

    // 统计 / 自动对照

    /**
     * 各类型对照率（total 口径 = del_flag=0 全部，含停用项目 —— 对照率衡量
     * 「目录覆盖面」，停用项目仍会出现在历史结算里，所以不计入排除）。
     *
     * <p>mapped 必须 JOIN 院内字典：对照表除字典项目外还挂「虚拟费用行」（ZCF/GHF/诊查费加收，
     * item_id = 0 无字典条目），直接 count 会让已对照数超过总数（124 项算出 130 已对照）。
     */
    @Select("""
            SELECT 1 AS item_type, COUNT(*) AS total,
                   (SELECT COUNT(*) FROM biz_yb_mapping m
                      JOIN sys_drug d2 ON d2.id = m.item_id AND d2.del_flag = 0
                     WHERE m.item_type = 1 AND m.del_flag = 0) AS mapped
            FROM sys_drug d WHERE d.del_flag = 0
            UNION ALL
            SELECT 2, COUNT(*),
                   (SELECT COUNT(*) FROM biz_yb_mapping m
                      JOIN sys_treatment_item t2 ON t2.id = m.item_id AND t2.del_flag = 0
                     WHERE m.item_type = 2 AND m.del_flag = 0)
            FROM sys_treatment_item t WHERE t.del_flag = 0
            UNION ALL
            SELECT 3, COUNT(*),
                   (SELECT COUNT(*) FROM biz_yb_mapping m
                      JOIN sys_laboratory_item l2 ON l2.id = m.item_id AND l2.del_flag = 0
                     WHERE m.item_type = 3 AND m.del_flag = 0)
            FROM sys_laboratory_item l WHERE l.del_flag = 0
            UNION ALL
            SELECT 4, COUNT(*),
                   (SELECT COUNT(*) FROM biz_yb_mapping m
                      JOIN sys_consumable s2 ON s2.id = m.item_id AND s2.del_flag = 0
                     WHERE m.item_type = 4 AND m.del_flag = 0)
            FROM sys_consumable s WHERE s.del_flag = 0
            UNION ALL
            SELECT 5, COUNT(*),
                   (SELECT COUNT(*) FROM biz_yb_mapping m
                      JOIN sys_inspection_item i2 ON i2.id = m.item_id AND i2.del_flag = 0
                     WHERE m.item_type = 5 AND m.del_flag = 0)
            FROM sys_inspection_item i WHERE i.del_flag = 0
            UNION ALL
            /* 6-账单项目：total/mapped 都从「字典外编码」派生表算，mapped 天然 ≤ total */
            SELECT 6, COUNT(*), SUM(CASE WHEN m.id IS NOT NULL THEN 1 ELSE 0 END)
            FROM (
                /* 先 DISTINCT 到「账单里出现过的编码」（7.3 万行 → 677 个），再逐个判字典。
                   顺序反过来就是 7.3 万行 × 6 个 NOT EXISTS 全表比对，实测 2.7 秒；
                   换序后 0.5 秒，结果逐字相同（total=263 / mapped=83）。 */
                SELECT bi.item_code AS item_code
                FROM (SELECT DISTINCT item_code FROM biz_settlement_bill_item
                       WHERE del_flag = 0 AND item_code IS NOT NULL AND item_code <> '') bi
                WHERE NOT EXISTS (SELECT 1 FROM sys_drug d WHERE d.del_flag = 0
                      AND CONVERT(d.drug_code USING utf8mb4) COLLATE utf8mb4_general_ci
                        = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
                  AND NOT EXISTS (SELECT 1 FROM sys_treatment_item t WHERE t.del_flag = 0
                        AND CONVERT(t.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
                          = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
                  AND NOT EXISTS (SELECT 1 FROM sys_laboratory_item l WHERE l.del_flag = 0
                        AND CONVERT(l.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
                          = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
                  AND NOT EXISTS (SELECT 1 FROM sys_consumable s WHERE s.del_flag = 0
                        AND CONVERT(s.consumable_code USING utf8mb4) COLLATE utf8mb4_general_ci
                          = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
                  AND NOT EXISTS (SELECT 1 FROM sys_inspection_item i WHERE i.del_flag = 0
                        AND CONVERT(i.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
                          = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
                  /* 已在其它类型挂过对照的编码不进待归口清单（同 selectLedgerPage） */
                  AND NOT EXISTS (SELECT 1 FROM biz_yb_mapping mx WHERE mx.del_flag = 0 AND mx.item_type <> 6
                        AND CONVERT(mx.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
                          = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
            ) g
            LEFT JOIN biz_yb_mapping m ON m.item_type = 6 AND m.del_flag = 0
                   AND CONVERT(m.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
                     = CONVERT(g.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
            """)
    List<YbMappingStatsVO> selectStats();

    /**
     * 未对照院内项目清单（自动对照遍历用；subType=药品 drug_type，其余类型恒 0）
     */
    @Select("""
            SELECT d.id AS item_id, d.drug_code AS item_code, d.drug_name AS item_name,
                   d.drug_type AS sub_type
            FROM sys_drug d
            LEFT JOIN biz_yb_mapping m ON m.item_type = 1 AND m.item_id = d.id
            WHERE d.del_flag = 0 AND m.id IS NULL
            """)
    List<YbUnmappedItemVO> selectUnmappedDrugs();

    @Select("""
            SELECT t.id AS item_id, t.item_code AS item_code, t.item_name AS item_name,
                   0 AS sub_type
            FROM sys_treatment_item t
            LEFT JOIN biz_yb_mapping m ON m.item_type = 2 AND m.item_id = t.id
            WHERE t.del_flag = 0 AND m.id IS NULL
            """)
    List<YbUnmappedItemVO> selectUnmappedTreatments();

    @Select("""
            SELECT l.id AS item_id, l.item_code AS item_code, l.item_name AS item_name,
                   0 AS sub_type
            FROM sys_laboratory_item l
            LEFT JOIN biz_yb_mapping m ON m.item_type = 3 AND m.item_id = l.id
            WHERE l.del_flag = 0 AND m.id IS NULL
            """)
    List<YbUnmappedItemVO> selectUnmappedLaboratories();

    @Select("""
            SELECT s.id AS item_id, s.consumable_code AS item_code, s.consumable_name AS item_name,
                   0 AS sub_type
            FROM sys_consumable s
            LEFT JOIN biz_yb_mapping m ON m.item_type = 4 AND m.item_id = s.id
            WHERE s.del_flag = 0 AND m.id IS NULL
            """)
    List<YbUnmappedItemVO> selectUnmappedConsumables();

    @Select("""
            SELECT i.id AS item_id, i.item_code AS item_code, i.item_name AS item_name,
                   0 AS sub_type
            FROM sys_inspection_item i
            LEFT JOIN biz_yb_mapping m ON m.item_type = 5 AND m.item_id = i.id
            WHERE i.del_flag = 0 AND m.id IS NULL
            """)
    List<YbUnmappedItemVO> selectUnmappedExaminations();

    /**
     * 未对照的字典外编码（item_type = 6，自动对照遍历用；无字典主键，item_id 恒 0）
     */
    @Select("""
            SELECT 0 AS item_id, g.item_code AS item_code, g.item_name AS item_name, 0 AS sub_type
            FROM (
                SELECT bi.item_code AS item_code, MAX(bi.item_name) AS item_name
                FROM biz_settlement_bill_item bi
                WHERE bi.del_flag = 0
                  AND bi.item_code IS NOT NULL AND bi.item_code <> ''
                  AND NOT EXISTS (SELECT 1 FROM sys_drug d WHERE d.del_flag = 0
                        AND CONVERT(d.drug_code USING utf8mb4) COLLATE utf8mb4_general_ci
                          = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
                  AND NOT EXISTS (SELECT 1 FROM sys_treatment_item t WHERE t.del_flag = 0
                        AND CONVERT(t.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
                          = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
                  AND NOT EXISTS (SELECT 1 FROM sys_laboratory_item l WHERE l.del_flag = 0
                        AND CONVERT(l.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
                          = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
                  AND NOT EXISTS (SELECT 1 FROM sys_consumable s WHERE s.del_flag = 0
                        AND CONVERT(s.consumable_code USING utf8mb4) COLLATE utf8mb4_general_ci
                          = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
                  AND NOT EXISTS (SELECT 1 FROM sys_inspection_item i WHERE i.del_flag = 0
                        AND CONVERT(i.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
                          = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
                  /* 已在其它类型挂过对照的编码不进待归口清单（同 selectLedgerPage） */
                  AND NOT EXISTS (SELECT 1 FROM biz_yb_mapping mx WHERE mx.del_flag = 0 AND mx.item_type <> 6
                        AND CONVERT(mx.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
                          = CONVERT(bi.item_code USING utf8mb4) COLLATE utf8mb4_general_ci)
                GROUP BY bi.item_code
            ) g
            LEFT JOIN biz_yb_mapping m ON m.item_type = 6 AND m.del_flag = 0
                   AND CONVERT(m.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
                     = CONVERT(g.item_code USING utf8mb4) COLLATE utf8mb4_general_ci
            WHERE m.id IS NULL
            """)
    List<YbUnmappedItemVO> selectUnmappedLedger();

    // 院内项目存在性校验（map 前置校验；count 而 select 防大字段）

    @Select("SELECT COUNT(*) FROM sys_drug WHERE del_flag = 0 AND id = #{itemId}")
    long countDrug(@Param("itemId") Long itemId);

    @Select("SELECT COUNT(*) FROM sys_treatment_item WHERE del_flag = 0 AND id = #{itemId}")
    long countTreatment(@Param("itemId") Long itemId);

    @Select("SELECT COUNT(*) FROM sys_laboratory_item WHERE del_flag = 0 AND id = #{itemId}")
    long countLaboratory(@Param("itemId") Long itemId);

    @Select("SELECT COUNT(*) FROM sys_consumable WHERE del_flag = 0 AND id = #{itemId}")
    long countConsumable(@Param("itemId") Long itemId);

    @Select("SELECT COUNT(*) FROM sys_inspection_item WHERE del_flag = 0 AND id = #{itemId}")
    long countExamination(@Param("itemId") Long itemId);

    /**
     * 字典外编码存在性校验（item_type = 6 无字典主键，只能按编码核「账单里真发生过」）
     */
    @Select("""
            SELECT COUNT(*) FROM biz_settlement_bill_item
            WHERE del_flag = 0 AND item_code = #{itemCode}
            """)
    long countLedger(@Param("itemCode") String itemCode);

    // 院内项目快照（对照落库用；换对照时项目可能已有对照，不能复用未对照清单）

    @Select("""
            SELECT d.id AS item_id, d.drug_code AS item_code, d.drug_name AS item_name,
                   d.drug_type AS sub_type
            FROM sys_drug d WHERE d.del_flag = 0 AND d.id = #{itemId}
            """)
    YbUnmappedItemVO selectDrugSnapshot(@Param("itemId") Long itemId);

    @Select("""
            SELECT t.id AS item_id, t.item_code AS item_code, t.item_name AS item_name,
                   0 AS sub_type
            FROM sys_treatment_item t WHERE t.del_flag = 0 AND t.id = #{itemId}
            """)
    YbUnmappedItemVO selectTreatmentSnapshot(@Param("itemId") Long itemId);

    @Select("""
            SELECT l.id AS item_id, l.item_code AS item_code, l.item_name AS item_name,
                   0 AS sub_type
            FROM sys_laboratory_item l WHERE l.del_flag = 0 AND l.id = #{itemId}
            """)
    YbUnmappedItemVO selectLaboratorySnapshot(@Param("itemId") Long itemId);

    @Select("""
            SELECT s.id AS item_id, s.consumable_code AS item_code, s.consumable_name AS item_name,
                   0 AS sub_type
            FROM sys_consumable s WHERE s.del_flag = 0 AND s.id = #{itemId}
            """)
    YbUnmappedItemVO selectConsumableSnapshot(@Param("itemId") Long itemId);

    @Select("""
            SELECT i.id AS item_id, i.item_code AS item_code, i.item_name AS item_name,
                   0 AS sub_type
            FROM sys_inspection_item i WHERE i.del_flag = 0 AND i.id = #{itemId}
            """)
    YbUnmappedItemVO selectExaminationSnapshot(@Param("itemId") Long itemId);

    /**
     * 字典外编码快照（item_type = 6，按编码取，item_id 恒 0）
     */
    @Select("""
            SELECT 0 AS item_id, bi.item_code AS item_code, MAX(bi.item_name) AS item_name, 0 AS sub_type
            FROM biz_settlement_bill_item bi
            WHERE bi.del_flag = 0 AND bi.item_code = #{itemCode}
            GROUP BY bi.item_code
            """)
    YbUnmappedItemVO selectLedgerSnapshot(@Param("itemCode") String itemCode);
}
