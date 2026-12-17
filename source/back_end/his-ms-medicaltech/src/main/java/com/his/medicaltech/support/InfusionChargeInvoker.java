package com.his.medicaltech.support;

import com.his.common.util.TextUtil;
import com.his.spi.dto.FeeBookDTO;
import com.his.spi.service.ChargeFacadeService;
import com.his.spi.vo.FeeRecordVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 门诊输液费记账调用器 —— 独立事务，让「记账失败」不会把「这瓶已经输完了」一起回滚。
 *
 * <p>与门诊治疗按次计费同一口径（{@code TreatmentChargeInvoker}）：
 * 输完是既成事实，钱没记上只能留痕 + 允许补记，不能否认护理记录。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InfusionChargeInvoker {

    private final ChargeFacadeService chargeFacadeService;

    /**
     * 记一次静脉输液费。
     *
     * @return 记账行；{@code null} = 入参缺定位信息（挂号/患者快照），本次未计费
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public FeeRecordVO book(FeeBookDTO dto) {
        if (dto.getEncounterId() == null || dto.getSourceId() == null) {
            log.warn("输液费记账缺少就诊/来源定位（encounterId={} sourceId={}），本次不计费",
                    dto.getEncounterId(), dto.getSourceId());
            return null;
        }
        if (!TextUtil.hasText(dto.getPatientNo()) || !TextUtil.hasText(dto.getPatientName())) {
            log.warn("输液费记账缺少患者编号/姓名快照（sourceId={}），本次不计费", dto.getSourceId());
            return null;
        }
        return chargeFacadeService.bookFee(dto);
    }
}