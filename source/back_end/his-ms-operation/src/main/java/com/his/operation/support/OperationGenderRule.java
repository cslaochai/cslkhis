package com.his.operation.support;

import com.his.common.constant.DictTypeConst;
import com.his.common.enums.SysGenderEnum;
import com.his.common.util.TextUtil;
import com.his.spi.service.DictCacheService;
import com.his.spi.vo.DictItemVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 性别—手术操作矛盾规则（对齐病历质控 L01「性别与诊断矛盾」的同类逻辑性校验）。
 *
 * <p>真实医院做法：规则判定逻辑留在代码，部位专属词表作为规则数据挂在字典/知识库上，
 * 后台可增删改、随政策更新，不必发版。本规则词表走通用字典 {@link DictCacheService}：
 * 字典已铺底则按字典配置识别，字典为空或回库异常时回退内置默认词表，保证校验不悬空。
 *
 * <p>词表只收<b>器官专属</b>部位词：乳腺、甲状腺、疝气、阑尾、会阴修补这类男女都做的术式
 * 一律不入表，避免子串误伤；性别未知（9）或名称留空时不判，矛盾结论只在码值可信时给出。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OperationGenderRule {

    private final DictCacheService dictCacheService;

    /** 内置兜底：男性专属部位词（字典未铺底/回库失败时使用）。 */
    private static final List<String> DEFAULT_MALE_ONLY = List.of(
            "前列腺", "睾丸", "附睾", "精索", "阴茎", "包皮", "阴囊", "精囊", "隐睾", "尿道下裂");

    /** 内置兜底：女性专属部位词（字典未铺底/回库失败时使用）。 */
    private static final List<String> DEFAULT_FEMALE_ONLY = List.of(
            "子宫", "卵巢", "输卵管", "阴道", "宫颈", "外阴", "阴唇", "阴蒂", "剖宫产", "宫腔镜");

    /**
     * 核对患者性别与拟施手术名称是否矛盾。
     *
     * @param gender 患者性别（1-男 2-女 9-未知，取自患者主档）
     * @param operationName 拟施手术名称
     * @return 命中的专属词；无矛盾、性别未知或名称为空时返回 {@code null}
     */
    public String conflictWord(Integer gender, String operationName) {
        SysGenderEnum g = SysGenderEnum.fromCode(gender);
        if (g == null || g == SysGenderEnum.UNKNOWN || !TextUtil.hasText(operationName)) {
            return null;
        }
        // 男性患者核对女性专属词表，女性患者核对男性专属词表
        List<String> words = g == SysGenderEnum.MALE ? femaleOnlyWords() : maleOnlyWords();
        String name = operationName.trim();
        return words.stream().filter(name::contains).findFirst().orElse(null);
    }

    /**
     * 矛盾描述文案：与 L01 质控口径一致，标明性别、术式与专属部位。
     *
     * @param gender 患者性别
     * @param operationName 拟施手术名称
     * @param word 命中的专属词
     */
    public String conflictMessage(Integer gender, String operationName, String word) {
        SysGenderEnum g = SysGenderEnum.fromCode(gender);
        String genderLabel = g == null ? "未知" : g.getLabel();
        String side = g == SysGenderEnum.MALE ? "女性专属" : "男性专属";
        return "患者性别为" + genderLabel + "，拟施手术「" + operationName + "」属" + side
                + "术式（含「" + word + "」），性别与手术矛盾；请核对患者性别或术式（与质控 L01 同类逻辑性矛盾）";
    }

    /** 男性专属部位词：优先字典配置，空表/异常回退内置。 */
    private List<String> maleOnlyWords() {
        return loadWords(DictTypeConst.OP_GENDER_MALE_ONLY, DEFAULT_MALE_ONLY);
    }

    /** 女性专属部位词：优先字典配置，空表/异常回退内置。 */
    private List<String> femaleOnlyWords() {
        return loadWords(DictTypeConst.OP_GENDER_FEMALE_ONLY, DEFAULT_FEMALE_ONLY);
    }

    private List<String> loadWords(String dictType, List<String> fallback) {
        try {
            List<DictItemVO> items = dictCacheService.getDictDataByType(dictType);
            List<String> words = items.stream()
                    .map(DictItemVO::getDictLabel)
                    .filter(TextUtil::hasText)
                    .toList();
            return words.isEmpty() ? fallback : words;
        } catch (Exception e) {
            log.warn("字典[{}]读取失败，回退内置性别专属词表", dictType, e);
            return fallback;
        }
    }
}
