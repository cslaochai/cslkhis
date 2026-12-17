package com.his.charge.service;


import com.his.charge.dto.YbAutoMatchDTO;
import com.his.charge.dto.YbMapDTO;
import com.his.charge.dto.YbMappingPageQueryDTO;
import com.his.charge.vo.YbAutoMatchResultVO;
import com.his.charge.vo.YbMappingListVO;
import com.his.charge.vo.YbMappingMatchVO;
import com.his.charge.vo.YbMappingStatsVO;
import com.his.common.base.PageResult;
import com.his.common.enums.PaymentItemTypeEnum;
import com.his.common.enums.YbMappingItemTypeEnum;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 医保目录对照服务（院内项目 ↔ 国家医保编码，一对一）。
 */
public interface YbMappingService {

    /**
     * 对照工作台分页（itemType 必填；未对照行 mapping 字段为 null）
     */
    PageResult<YbMappingListVO> listPage(YbMappingPageQueryDTO queryDTO);

    /**
     * 各类型对照率
     */
    List<YbMappingStatsVO> stats();

    /**
     * 人工对照（已存在旧对照 = 换对照覆盖；对照快照在服务端取真实值）
     */
    YbMappingListVO map(YbMapDTO dto);

    /**
     * 解对照（物理删，uk_item_code 不含 del_flag）。
     *
     * <p>1~5 类按字典主键解（itemId）；6-账单项目无字典主键，按院内编码解（itemCode）。
     */
    void unmap(Integer itemType, Long itemId, String itemCode);

    /**
     * 自动对照（名称精确匹配且唯一命中才落；itemType 空=全部类型）
     */
    YbAutoMatchResultVO autoMatch(YbAutoMatchDTO dto);

    /**
     * 结算报关反查：按院内项目编码批量取对照（key 用 {@link #matchKey} 拼）。
     *
     * <p>未对照的院内项目不会出现在返回里，调用侧按自费兜底——绝不拿院内编码顶替国家医保编码。
     */
    Map<String, YbMappingMatchVO> matchByItemCodes(Collection<String> itemCodes);

    /**
     * 对照反查的复合键：同一院内编码可能同时存在于药品与耗材字典，必须带类型消歧。
     */
    static String matchKey(Integer itemType, String itemCode) {
        return itemType + ":" + itemCode;
    }

    /**
     * 账单行费用类型 → 对照表 item_type。
     *
     * <p>实时结算（2303/2206 预结算）与 4101 结算清单两条出口共用同一套映射，
     * 不各自实现——两处口径一旦不同，同一笔费用在结算报文和清单报文里会挂上不同的码。
     */
    static Integer mappingItemTypeOf(Integer paymentItemType) {
        PaymentItemTypeEnum type = PaymentItemTypeEnum.fromCode(paymentItemType);
        if (type == null) {
            return null;
        }
        return switch (type) {
            case WESTERN_MEDICINE, CHINESE_PATENT_MEDICINE, CHINESE_HERBAL_MEDICINE ->
                    YbMappingItemTypeEnum.DRUG.getCode();
            case LABORATORY_TEST -> YbMappingItemTypeEnum.LABORATORY.getCode();
            case CONSUMABLE -> YbMappingItemTypeEnum.CONSUMABLE.getCode();
            // 检查项目在对照侧单列一类（字典 sys_inspection_item），不能落到诊疗
            case EXAMINATION -> YbMappingItemTypeEnum.EXAMINATION.getCode();
            case REGISTRATION_FEE, TREATMENT, SURGERY -> YbMappingItemTypeEnum.TREATMENT.getCode();
        };
    }
}
