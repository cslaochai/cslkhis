package com.his.operation.spi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.common.enums.OperationApplyStatusEnum;
import com.his.operation.entity.BizOperationApply;
import com.his.operation.entity.BizOperationCount;
import com.his.operation.mapper.BizOperationApplyMapper;
import com.his.operation.mapper.BizOperationCountMapper;
import com.his.spi.service.OperationPackSourceFacadeService;
import com.his.spi.vo.OperationPackSourceVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 手术申请取数端口实现（手术申请单 / 器械清点单的宿主模块）。
 *
 * <p>只注入两个 Mapper，不牵本模块的编排 Service —— 端口实现必须是叶子
 * （AGENTS §5），否则供应室一取手术单就会把整张手术服务图拖进 Bean 依赖。
 */
@Service
@RequiredArgsConstructor
public class OperationPackSourceFacadeServiceImpl implements OperationPackSourceFacadeService {

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final BizOperationApplyMapper applyMapper;

    private final BizOperationCountMapper countMapper;

    @Override
    public List<OperationPackSourceVO> listRecentByOperator(Long employeeId, Long deptId, int days) {
        if (employeeId == null && deptId == null) {
            // 人和科室都取不到就不给看：放宽成全表条件等于把全院手术单摊给任何护士
            return List.of();
        }
        int back = days < 1 ? 7 : Math.min(days, 30);
        LocalDateTime since = LocalDateTime.now().minusDays(back);
        List<BizOperationApply> rows = applyMapper.selectList(new LambdaQueryWrapper<BizOperationApply>()
                .eq(BizOperationApply::getDelFlag, 0)
                .ne(BizOperationApply::getOperationStatus, OperationApplyStatusEnum.CANCELLED.getCode())
                .ge(BizOperationApply::getCreateTime, since)
                .and(x -> {
                    if (employeeId != null) {
                        x.eq(BizOperationApply::getScrubNurseId, employeeId)
                                .or().eq(BizOperationApply::getCirculatingNurseId, employeeId);
                        if (deptId != null) {
                            x.or().eq(BizOperationApply::getApplyDeptId, deptId);
                        }
                    } else {
                        x.eq(BizOperationApply::getApplyDeptId, deptId);
                    }
                })
                .orderByDesc(BizOperationApply::getCreateTime)
                .orderByDesc(BizOperationApply::getId)
                .last("LIMIT 50"));
        if (rows.isEmpty()) {
            return List.of();
        }
        List<Long> applyIds = rows.stream().map(BizOperationApply::getId).toList();
        Map<Long, BizOperationCount> counts = countMapper.selectList(new LambdaQueryWrapper<BizOperationCount>()
                        .in(BizOperationCount::getApplyId, applyIds)
                        .eq(BizOperationCount::getDelFlag, 0))
                .stream()
                .collect(Collectors.toMap(BizOperationCount::getApplyId, Function.identity(), (a, b) -> a));
        return rows.stream().map(a -> toVo(a, counts.get(a.getId()))).toList();
    }

    @Override
    public OperationPackSourceVO findByApplyId(Long applyId) {
        if (applyId == null) {
            return null;
        }
        BizOperationApply apply = applyMapper.selectById(applyId);
        if (apply == null || Objects.equals(apply.getDelFlag(), 1)) {
            return null;
        }
        BizOperationCount count = countMapper.selectOne(new LambdaQueryWrapper<BizOperationCount>()
                .eq(BizOperationCount::getApplyId, applyId)
                .eq(BizOperationCount::getDelFlag, 0)
                .last("LIMIT 1"));
        return toVo(apply, count);
    }

    private OperationPackSourceVO toVo(BizOperationApply a, BizOperationCount c) {
        OperationPackSourceVO vo = new OperationPackSourceVO();
        vo.setApplyId(a.getId());
        vo.setApplyNo(a.getApplyNo());
        vo.setPatientId(a.getPatientId());
        vo.setPatientName(a.getPatientName());
        vo.setAdmissionId(a.getAdmissionId());
        vo.setPlannedOperationName(a.getPlannedOperationName());
        vo.setApplyDeptId(a.getApplyDeptId());
        vo.setApplyDeptName(a.getApplyDeptName());
        vo.setOperationRoom(a.getOperationRoom());
        vo.setScrubNurseId(a.getScrubNurseId());
        vo.setCirculatingNurseId(a.getCirculatingNurseId());
        vo.setOperationStatus(a.getOperationStatus());
        vo.setPlannedStartTime(a.getPlannedStartTime() == null ? null : a.getPlannedStartTime().format(DT));
        if (c != null) {
            vo.setCountStatus(c.getStatus());
            vo.setDiscrepancyFlag(c.getDiscrepancyFlag());
            vo.setCountDiffNote(c.getDiffNote());
        }
        return vo;
    }
}
