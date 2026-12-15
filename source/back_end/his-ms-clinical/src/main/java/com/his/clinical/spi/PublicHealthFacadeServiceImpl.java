package com.his.clinical.spi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.clinical.entity.BizInfectiousReport;
import com.his.clinical.mapper.BizInfectiousReportMapper;
import com.his.spi.service.PublicHealthFacadeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 公共卫生端口实现：按「同一患者 + 体检日之后开卡 + 未退报」判断报卡是否已落实。
 */
@Service
@RequiredArgsConstructor
public class PublicHealthFacadeServiceImpl implements PublicHealthFacadeService {

    /**
     * 报卡状态：已退报（不视为有效报卡）
     */
    private static final int STATUS_RETURNED = 4;

    private final BizInfectiousReportMapper bizInfectiousReportMapper;

    @Override
    public boolean hasActiveInfectiousReport(Long patientId, LocalDateTime since) {
        if (patientId == null) {
            return false;
        }
        LambdaQueryWrapper<BizInfectiousReport> query = new LambdaQueryWrapper<BizInfectiousReport>()
                .eq(BizInfectiousReport::getPatientId, patientId)
                .eq(BizInfectiousReport::getDelFlag, 0)
                .ne(BizInfectiousReport::getReportStatus, STATUS_RETURNED);
        if (since != null) {
            query.ge(BizInfectiousReport::getReportTime, since);
        }
        return bizInfectiousReportMapper.selectCount(query) > 0;
    }
}