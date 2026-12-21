package com.his.outpatient.spi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.outpatient.entity.Emergency;
import com.his.outpatient.mapper.EmergencyMapper;
import com.his.spi.service.GreenChannelFacadeService;
import com.his.spi.vo.GreenChannelBriefVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 绿色通道端口实现：只读本模块急诊行并摘出通道归属，不依赖急诊编排服务，
 * 因此收费域依赖本类不会与急诊域构成 Bean 环。
 */
@Service
@RequiredArgsConstructor
public class GreenChannelFacadeServiceImpl implements GreenChannelFacadeService {

    /** 三个中心的登记值即绿色通道；「无」与空值都不算 */
    private static final Set<String> GREEN_CHANNELS = Set.of("胸痛中心", "卒中中心", "创伤中心");

    private final EmergencyMapper emergencyMapper;

    @Override
    public String greenChannelOf(Long admissionId) {
        if (admissionId == null) {
            return null;
        }
        List<GreenChannelBriefVO> rows = listGreenChannel(List.of(admissionId));
        return rows.isEmpty() ? null : rows.get(0).getGreenChannel();
    }

    @Override
    public List<GreenChannelBriefVO> listGreenChannel(Collection<Long> admissionIds) {
        if (admissionIds == null || admissionIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<Emergency> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(Emergency::getAdmissionId, admissionIds)
                .in(Emergency::getGreenChannel, GREEN_CHANNELS)
                // 同一入院理论上只有一条急诊回指；真出现多条时按改过的最近一条算
                .orderByDesc(Emergency::getUpdateTime);
        Map<Long, GreenChannelBriefVO> byAdmission = new LinkedHashMap<>();
        for (Emergency row : emergencyMapper.selectList(wrapper)) {
            byAdmission.putIfAbsent(row.getAdmissionId(), toVo(row));
        }
        return List.copyOf(byAdmission.values());
    }

    private GreenChannelBriefVO toVo(Emergency row) {
        GreenChannelBriefVO vo = new GreenChannelBriefVO();
        vo.setAdmissionId(row.getAdmissionId());
        vo.setGreenChannel(row.getGreenChannel());
        return vo;
    }
}
