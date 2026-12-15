package com.his.charge.spi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.charge.entity.BizYbChronicCatalog;
import com.his.charge.entity.BizYbChronicReg;
import com.his.charge.mapper.BizYbChronicCatalogMapper;
import com.his.charge.mapper.BizYbChronicRegMapper;
import com.his.spi.service.YbChronicRegFacadeService;
import com.his.spi.vo.YbChronicRegBriefVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 医保慢特病备案取数端口实现：只碰备案 mapper，不注入编排 Service（叶子端口，避免拖出服务环）。
 */
@Service
@RequiredArgsConstructor
public class YbChronicRegFacadeServiceImpl implements YbChronicRegFacadeService {

    /**
     * 单次批量查询的患者数上限：慢病列表一页最多 200 行，超出按批切
     */
    private static final int BATCH_SIZE = 500;

    private final BizYbChronicRegMapper bizYbChronicRegMapper;

    private final BizYbChronicCatalogMapper bizYbChronicCatalogMapper;

    @Override
    public List<YbChronicRegBriefVO> listByPatients(List<Long> patientIds) {
        if (patientIds == null || patientIds.isEmpty()) {
            return List.of();
        }
        List<YbChronicRegBriefVO> result = new ArrayList<>();
        for (int from = 0; from < patientIds.size(); from += BATCH_SIZE) {
            List<Long> batch = patientIds.subList(from, Math.min(from + BATCH_SIZE, patientIds.size()));
            List<BizYbChronicReg> rows = bizYbChronicRegMapper.selectList(new LambdaQueryWrapper<BizYbChronicReg>()
                    .in(BizYbChronicReg::getPatientId, batch)
                    .orderByDesc(BizYbChronicReg::getId));
            if (rows.isEmpty()) {
                continue;
            }
            // 医保备案的病种码（MZ001）与临床 ICD-10 是两套编码，跨域匹配只能靠目录上的 icd_code 搭桥
            Map<Long, String> icdByCatalog = icdCodeOfCatalog(rows);
            for (BizYbChronicReg row : rows) {
                YbChronicRegBriefVO vo = new YbChronicRegBriefVO();
                vo.setPatientId(row.getPatientId());
                vo.setRegNo(row.getRegNo());
                vo.setDiseaseCode(row.getDiseaseCode());
                vo.setDiseaseName(row.getDiseaseName());
                vo.setIcdCode(icdByCatalog.get(row.getCatalogId()));
                vo.setRegStatus(row.getRegStatus());
                vo.setValidStart(row.getValidStart());
                vo.setValidEnd(row.getValidEnd());
                vo.setRegisterDate(row.getRegisterDate());
                result.add(vo);
            }
        }
        return result;
    }

    /**
     * 取本批备案引用的病种目录 ICD 口径（一次查询，避免逐行回表）。
     */
    private Map<Long, String> icdCodeOfCatalog(List<BizYbChronicReg> rows) {
        List<Long> catalogIds = rows.stream()
                .map(BizYbChronicReg::getCatalogId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (catalogIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> map = new HashMap<>();
        for (BizYbChronicCatalog catalog : bizYbChronicCatalogMapper.selectBatchIds(catalogIds)) {
            map.put(catalog.getId(), catalog.getIcdCode());
        }
        return map;
    }
}
