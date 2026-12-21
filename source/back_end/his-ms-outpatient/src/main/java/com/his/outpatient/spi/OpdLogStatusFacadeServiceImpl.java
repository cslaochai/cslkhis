package com.his.outpatient.spi;

import com.his.outpatient.service.OpdLogStatusService;
import com.his.spi.service.OpdLogStatusFacadeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 门诊日志状态端口实现：收费模块缴费/退费后按账单刷新就诊状态。
 *
 * <p>只注入门诊自己的状态同步服务（其实现只依赖 ClincOpdLogMapper），不牵任何编排服务，
 * 避免把整张门诊服务图拖进收费模块的依赖链（端口必须是叶子）。
 */
@Service
@RequiredArgsConstructor
public class OpdLogStatusFacadeServiceImpl implements OpdLogStatusFacadeService {

    private final OpdLogStatusService opdLogStatusService;

    @Override
    public void refreshByBill(Long billId) {
        opdLogStatusService.refreshByBill(billId);
    }
}
