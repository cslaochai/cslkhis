package com.his.outpatient.spi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.common.enums.PublishStatusEnum;
import com.his.outpatient.entity.BizSchedule;
import com.his.outpatient.mapper.BizScheduleMapper;
import com.his.spi.service.EmployeeScheduleImpactFacadeService;
import com.his.spi.vo.DeptScheduleImpactVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/**
 * 岗位变动影响端口实现：只注入排班 mapper，按「人 × 科室 × 起始日」数未来排班行。
 *
 * <p>刻意不走编排 Service —— 这个端口是给平台侧岗位保存路径调用的，
 * 牵进排班编排服务会把整张服务图拖进岗位保存的事务边界。
 */
@Service
@RequiredArgsConstructor
public class EmployeeScheduleImpactFacadeServiceImpl implements EmployeeScheduleImpactFacadeService {

    private final BizScheduleMapper bizScheduleMapper;

    @Override
    public DeptScheduleImpactVO impactOf(Long employeeId, Long deptId, LocalDate from) {
        if (employeeId == null || deptId == null) {
            return null;
        }
        LocalDate start = from == null ? LocalDate.now() : from;
        List<BizSchedule> rows = bizScheduleMapper.selectList(new LambdaQueryWrapper<BizSchedule>()
                .eq(BizSchedule::getEmployeeId, employeeId)
                .eq(BizSchedule::getDeptId, deptId)
                .ge(BizSchedule::getScheduleDate, start)
                .orderByAsc(BizSchedule::getScheduleDate));
        if (rows.isEmpty()) {
            return null;
        }
        DeptScheduleImpactVO vo = new DeptScheduleImpactVO();
        vo.setDeptId(deptId);
        vo.setTotal(rows.size());
        int published = 0;
        for (BizSchedule row : rows) {
            if (PublishStatusEnum.isEffective(row.getPublishStatus())) {
                published++;
            }
            if (vo.getDeptName() == null && row.getDeptName() != null) {
                vo.setDeptName(row.getDeptName());
            }
        }
        vo.setPublishedTotal(published);
        vo.setFirstDate(rows.get(0).getScheduleDate());
        vo.setLastDate(rows.get(rows.size() - 1).getScheduleDate());
        return vo;
    }
}
