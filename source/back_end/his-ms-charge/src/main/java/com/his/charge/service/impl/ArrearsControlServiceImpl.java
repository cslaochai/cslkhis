package com.his.charge.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.his.charge.dto.ArrearsBoardQueryDTO;
import com.his.charge.dto.ArrearsPolicyUpsertDTO;
import com.his.charge.mapper.BizArrearsPolicyMapper;
import com.his.charge.service.ArrearsControlService;
import com.his.charge.support.ArrearsPolicySettings;
import com.his.charge.vo.ArrearsPatientVO;
import com.his.charge.vo.ArrearsPolicyVO;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.spi.service.GreenChannelFacadeService;
import com.his.spi.vo.GreenChannelBriefVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;


/**
 * 欠费管控服务：阈值读写 + 在院欠费患者榜。
 *
 * <p>585 起阈值不再落 {@code biz_arrears_policy}，统一读写 sys_config 的 charge.arrears.* 键
 * （见 {@link ArrearsPolicySettings}）；本类的 upsertPolicy 只是欠费管控页的旧入口，
 * 与「参数设置 → 收费 / 欠费」写的是同一组参数，不会出现两套口径。
 */
@Service
@RequiredArgsConstructor
public class ArrearsControlServiceImpl implements ArrearsControlService {

    private final BizArrearsPolicyMapper bizArrearsPolicyMapper;

    private final ArrearsPolicySettings arrearsPolicySettings;

    private final GreenChannelFacadeService greenChannelFacadeService;

    @Override
    public ArrearsPolicyVO getPolicy() {
        ArrearsPolicyVO vo = new ArrearsPolicyVO();
        vo.setWarnLine(arrearsPolicySettings.warnLine());
        vo.setStopLine(arrearsPolicySettings.stopLine());
        vo.setStopEnabled(arrearsPolicySettings.stopEnabled() ? 1 : 0);
        vo.setStopClasses(arrearsPolicySettings.stopClassesText());
        vo.setGreenChannelExempt(arrearsPolicySettings.greenChannelExempt() ? 1 : 0);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ArrearsPolicyVO upsertPolicy(ArrearsPolicyUpsertDTO dto) {
        // 缺省沿用当前值：本页只改其中一项时，另一项不许被写成空
        BigDecimal warnLine = dto.getWarnLine() == null ? arrearsPolicySettings.warnLine() : dto.getWarnLine();
        BigDecimal stopLine = dto.getStopLine() == null ? arrearsPolicySettings.stopLine() : dto.getStopLine();
        if (dto.getStopEnabled() != null && dto.getStopEnabled() == 1
                && stopLine.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("开启停费管控必须设置停费线");
        }
        if (warnLine.compareTo(stopLine) > 0) {
            throw new BusinessException("预警线不能高于停费线（预警先于停费）");
        }
        int stopEnabled = dto.getStopEnabled() == null
                ? (arrearsPolicySettings.stopEnabled() ? 1 : 0) : dto.getStopEnabled();
        arrearsPolicySettings.save(warnLine, stopLine, stopEnabled,
                TextUtil.hasText(dto.getStopClasses()) ? dto.getStopClasses() : null, dto.getGreenChannelExempt());
        return getPolicy();
    }

    @Override
    public IPage<ArrearsPatientVO> arrearsBoard(ArrearsBoardQueryDTO query) {
        String kw = query.getKeyword() == null ? null : query.getKeyword().trim();
        if (kw != null && kw.isEmpty()) {
            kw = null;
        }
        IPage<ArrearsPatientVO> page = bizArrearsPolicyMapper.selectArrearsBoard(
                new Page<>(query.getPageNum(), query.getPageSize()), kw);
        fillGreenChannel(page.getRecords());
        return page;
    }

    /**
     * 绿色通道批量回填：只查当前页的入院ID（一次 IN 查询），页面据此显示「绿色通道·不停费」。
     */
    private void fillGreenChannel(List<ArrearsPatientVO> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        List<Long> admissionIds = records.stream()
                .map(ArrearsPatientVO::getAdmissionId).filter(Objects::nonNull).collect(Collectors.toList());
        if (admissionIds.isEmpty()) {
            return;
        }
        Map<Long, String> channelMap = new HashMap<>();
        for (GreenChannelBriefVO brief : greenChannelFacadeService.listGreenChannel(admissionIds)) {
            channelMap.put(brief.getAdmissionId(), brief.getGreenChannel());
        }
        records.forEach(vo -> vo.setGreenChannel(channelMap.get(vo.getAdmissionId())));
    }
}
