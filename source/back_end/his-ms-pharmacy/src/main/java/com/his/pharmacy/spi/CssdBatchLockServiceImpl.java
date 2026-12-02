package com.his.pharmacy.spi;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.his.common.enums.CssdNodeStatusEnum;
import com.his.common.enums.QualifiedResultEnum;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.pharmacy.entity.BizCssdPack;
import com.his.pharmacy.entity.BizCssdTrace;
import com.his.pharmacy.mapper.BizCssdPackMapper;
import com.his.pharmacy.mapper.BizCssdTraceMapper;
import com.his.spi.service.CssdBatchLockService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 灭菌批次锁定端口实现。
 * <p>
 * 只注入两个 mapper，不碰 CSSD 编排服务——端口是叶子，一牵编排服务就会把整张服务图拖进物联网事件线程。
 * <p>
 * 真实口径：生物监测（BI）阳性意味着整锅物品灭菌不彻底，必须整批召回重处理，
 * 不能只把报告里那一包退回。所以按「灭菌器 + 锅次时间窗」捞包，而不是按单个包号。
 */
@Service
@RequiredArgsConstructor
public class CssdBatchLockServiceImpl implements CssdBatchLockService {

    private static final Logger log = LoggerFactory.getLogger(CssdBatchLockServiceImpl.class);

    /**
     * 召回时间窗：快速生物监测 1~3h 出结果、常规 24~48h。窗口取 48h；
     * 更早的批次已经发放到临床，退回归属「已发放召回」，是另一套流程（要通知使用科室），不能在这里偷偷改状态。
     */
    private static final long LOCK_WINDOW_HOURS = 48;

    /** 无登录态入口的系统操作人（物联网事件线程），口径同 §12 七处豁免 */
    private static final String SYSTEM_OPERATOR = "system:iotSterilize";

    private final BizCssdPackMapper bizCssdPackMapper;
    private final BizCssdTraceMapper bizCssdTraceMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int lockBySterilizer(String sterilizerNo, String eventCode, String detail) {
        if (!TextUtil.hasText(sterilizerNo)) {
            return 0;
        }
        LocalDateTime since = TimeUtil.nowSeconds().minusHours(LOCK_WINDOW_HOURS);
        List<BizCssdPack> packs = bizCssdPackMapper.selectList(Wrappers.<BizCssdPack>lambdaQuery()
                .eq(BizCssdPack::getSterilizerNo, sterilizerNo.trim())
                // 只锁还没发出去的：灭菌中(4) 与 待发放(5)；已发放(6)/已签收(7) 走临床召回流程
                .in(BizCssdPack::getStatus,
                        CssdNodeStatusEnum.STERILIZING.getCode(), CssdNodeStatusEnum.STORED.getCode())
                .ge(BizCssdPack::getLastNodeTime, since));
        if (packs.isEmpty()) {
            return 0;
        }

        LocalDateTime now = TimeUtil.nowSeconds();
        for (BizCssdPack p : packs) {
            p.setStatus(CssdNodeStatusEnum.WASHING.getCode());
            p.setLastNodeTime(now);
            p.setUpdateBy(SYSTEM_OPERATOR);
            bizCssdPackMapper.updateById(p);

            BizCssdTrace t = new BizCssdTrace();
            t.setPackId(p.getId());
            t.setPackNo(p.getPackNo());
            // 追溯节点记在灭菌环节：这批包是「灭菌不合格」，不是流程新起了一段
            t.setNodeType(CssdNodeStatusEnum.STERILIZING.getCode());
            t.setNodeTime(now);
            t.setOperatorName(SYSTEM_OPERATOR);
            t.setSterilizerNo(sterilizerNo.trim());
            t.setBatchNo(p.getBatchNo());
            t.setResult(QualifiedResultEnum.NG.getCode());
            t.setRemark(TextUtil.trim("灭菌器告警自动锁定（" + eventCode + "）：" + detail));
            t.setCreateBy(SYSTEM_OPERATOR);
            bizCssdTraceMapper.insert(t);
        }
        log.warn("灭菌器 {} 报 {}，已锁定并退回清洗 {} 个器械包", sterilizerNo, eventCode, packs.size());
        return packs.size();
    }
}
