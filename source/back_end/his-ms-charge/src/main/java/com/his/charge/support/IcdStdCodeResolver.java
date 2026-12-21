package com.his.charge.support;

import com.his.common.enums.IcdCodeKindEnum;
import com.his.common.util.TextUtil;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.IcdStdResolveVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 临床码 → 医保贯标码的唯一解析入口（结算清单用）。
 *
 * <p>结算清单上写的、报文里发的，必须是医保版码与医保版名称。这个类回答三件事：
 * 已落库的贯标码优先；没落库就按对照表现解析；解析不出来就如实返回未对照，<b>绝不拿临床码顶替</b>。
 *
 * <p>详情页展示与 4101 报盘都走这里，避免「页面显示的」和「发给医保的」是两套口径。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IcdStdCodeResolver {

    private final SystemFacadeService systemFacadeService;

    /**
     * 解析一条临床码。
     *
     * @param srcKind       码类别，见 {@link IcdCodeKindEnum}
     * @param srcCode       临床码（清单上的 icd_code / oper_code）
     * @param storedYbCode  库里已落的贯标码，非空即以此为准（编码员已确认过的结果不再重算）
     */
    public IcdStdResolveVO resolve(Integer srcKind, String srcCode, String storedYbCode) {
        IcdStdResolveVO resolved = query(srcKind, srcCode);
        if (TextUtil.hasText(storedYbCode)) {
            IcdStdResolveVO vo = new IcdStdResolveVO();
            vo.setSrcCode(srcCode);
            vo.setState(1);
            vo.setStateText("已确定医保码");
            vo.setYbCode(storedYbCode);
            // 名称仍取目录快照，找不到就留空，由调用方决定回退到临床名称
            vo.setYbName(resolved == null ? null : resolved.getYbName());
            vo.setCandidates(List.of());
            return vo;
        }
        if (resolved != null) {
            return resolved;
        }
        IcdStdResolveVO vo = new IcdStdResolveVO();
        vo.setSrcCode(srcCode);
        vo.setState(4);
        vo.setStateText("未维护医保对照");
        vo.setCandidates(List.of());
        return vo;
    }

    /**
     * 只要码值：确定才返回，多选/无对应/未维护一律 null（由报盘闸门拦）。
     */
    public String resolveCode(Integer srcKind, String srcCode, String storedYbCode) {
        IcdStdResolveVO vo = resolve(srcKind, srcCode, storedYbCode);
        return Integer.valueOf(1).equals(vo.getState()) ? vo.getYbCode() : null;
    }

    private IcdStdResolveVO query(Integer srcKind, String srcCode) {
        if (!TextUtil.hasText(srcCode)) {
            return null;
        }
        try {
            return systemFacadeService.resolveIcdStd(srcKind, srcCode);
        } catch (RuntimeException e) {
            // 对照表读取失败不得让清单详情/报盘整体崩掉，但必须留日志：否则整单 yb_code 静默为空
            log.error("[医保贯标] 解析临床码 {} 失败，本次按未对照处理", srcCode, e);
            return null;
        }
    }
}
