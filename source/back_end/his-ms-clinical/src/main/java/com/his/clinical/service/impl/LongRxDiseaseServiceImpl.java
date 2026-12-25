package com.his.clinical.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.clinical.entity.SysLongRxDisease;
import com.his.clinical.mapper.SysLongRxDiseaseMapper;
import com.his.clinical.service.LongRxDiseaseService;
import com.his.clinical.support.LongRxIcdMatcher;
import com.his.clinical.vo.LongRxDiseaseVO;
import com.his.common.enums.EnableStatusEnum;
import com.his.common.util.TextUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 长期处方适用病种目录实现。
 *
 * <p>目录只有 98 行且读多写少，匹配时整表取一次在内存里判，不做逐行 SQL；
 * 反复调用（开方一次要判档案病种 + 诊断两次）时由调用方复用同一份查询结果。
 */
@Service
@RequiredArgsConstructor
public class LongRxDiseaseServiceImpl extends ServiceImpl<SysLongRxDiseaseMapper, SysLongRxDisease>
        implements LongRxDiseaseService {

    /** 无 ICD 对照的病种，主码用内部码：LRX + 两位序号（如 LRX72） */
    private static final String INNER_CODE_PREFIX = "LRX";

    @Override
    public List<LongRxDiseaseVO> selectList() {
        return toVOList(list(new LambdaQueryWrapper<SysLongRxDisease>()
                .eq(SysLongRxDisease::getEnabled, EnableStatusEnum.ENABLED.getCode())
                .orderByAsc(SysLongRxDisease::getSeqNo)));
    }

    @Override
    public List<LongRxDiseaseVO> catalog() {
        return toVOList(list(new LambdaQueryWrapper<SysLongRxDisease>()
                .orderByAsc(SysLongRxDisease::getSeqNo)));
    }

    @Override
    public SysLongRxDisease matchRecord(String diseaseCode, String diseaseName) {
        String code = TextUtil.trimToEmpty(diseaseCode).toUpperCase(Locale.ROOT);
        String name = TextUtil.trimToEmpty(diseaseName);
        List<SysLongRxDisease> rows = list(new LambdaQueryWrapper<SysLongRxDisease>()
                .orderByAsc(SysLongRxDisease::getSeqNo));
        // 内部码（LRXnn）直接定位：无 ICD 对照的病种只能靠它回指
        if (code.startsWith(INNER_CODE_PREFIX)) {
            Integer seq = parseSeq(code);
            if (seq != null) {
                for (SysLongRxDisease row : rows) {
                    if (seq.equals(row.getSeqNo())) {
                        return row;
                    }
                }
            }
        }
        for (SysLongRxDisease row : rows) {
            if (!code.isEmpty() && LongRxIcdMatcher.hit(row.getIcdCodes(), code)) {
                return row;
            }
        }
        for (SysLongRxDisease row : rows) {
            if (nameMatches(name, row.getDiseaseName())) {
                return row;
            }
        }
        return null;
    }

    @Override
    public SysLongRxDisease matchDiagnosis(String icdCode, String diagnosisText) {
        String code = TextUtil.trimToEmpty(icdCode).toUpperCase(Locale.ROOT);
        String text = TextUtil.trimToEmpty(diagnosisText);
        List<SysLongRxDisease> rows = list(new LambdaQueryWrapper<SysLongRxDisease>()
                .orderByAsc(SysLongRxDisease::getSeqNo));
        for (SysLongRxDisease row : rows) {
            if (!code.isEmpty() && LongRxIcdMatcher.hit(row.getIcdCodes(), code)) {
                return row;
            }
        }
        if (text.isEmpty()) {
            return null;
        }
        for (SysLongRxDisease row : rows) {
            if (nameMatches(text, row.getDiseaseName())) {
                return row;
            }
        }
        return null;
    }

    @Override
    public String primaryCodeOf(SysLongRxDisease row) {
        if (row == null) {
            return "";
        }
        String primary = LongRxIcdMatcher.primaryOf(row.getIcdCodes());
        if (!primary.isEmpty()) {
            return primary;
        }
        return INNER_CODE_PREFIX + String.format("%02d", row.getSeqNo() == null ? 0 : row.getSeqNo());
    }

    /**
     * 病种名互含判定：省目录名带限定语（「肺心病（出现右心衰者）」），诊断常写简称。
     * 双向子串、阈长 2 字，太短的名字（「其他」这类）不参与。
     */
    private boolean nameMatches(String a, String b) {
        String x = TextUtil.trimToEmpty(a);
        String y = TextUtil.trimToEmpty(b);
        if (x.length() < 2 || y.length() < 2) {
            return false;
        }
        return x.contains(y) || y.contains(x);
    }

    private Integer parseSeq(String code) {
        try {
            return Integer.valueOf(code.substring(INNER_CODE_PREFIX.length()));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private List<LongRxDiseaseVO> toVOList(List<SysLongRxDisease> rows) {
        List<LongRxDiseaseVO> vos = new ArrayList<>(rows.size());
        for (SysLongRxDisease row : rows) {
            LongRxDiseaseVO vo = new LongRxDiseaseVO();
            vo.setId(String.valueOf(row.getId()));
            vo.setSeqNo(row.getSeqNo());
            vo.setSystemName(row.getSystemName());
            vo.setDiseaseName(row.getDiseaseName());
            vo.setIcdCodes(row.getIcdCodes());
            vo.setPrimaryCode(primaryCodeOf(row));
            vo.setEnabled(row.getEnabled());
            vos.add(vo);
        }
        return vos;
    }
}
