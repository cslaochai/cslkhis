package com.his.inpatient.support;

import com.his.inpatient.vo.BedMapVO;
import com.his.inpatient.vo.BedScopeCountVO;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 床位图下拉的折叠：把「科室 × 病区」粒度的床位数折成科室下拉与病区下拉。
 *
 * <p>两个下拉原先各自一条全表聚合 SQL，现在共用 {@code BedMapMapper#selectBedScopeCounts()} 的同一份结果：
 * 科室合计 = 本科室各病区行相加（每张床只落在一个病区里，相加不重复计数）；
 * 病区行本身即下拉行，按「病区 + 科室」保留原有分组口径（一个病区跨科室时与原查询一样出多行）。
 */
public final class BedScopeOptions {

    private BedScopeOptions() {
    }

    /**
     * 科室下拉：按 dept_id 折叠，顺序沿用查询里的 dept_name 排序。
     */
    public static List<BedMapVO.DeptOption> deptOptions(List<BedScopeCountVO> rows) {
        Map<Long, BedMapVO.DeptOption> byDept = new LinkedHashMap<>();
        for (BedScopeCountVO row : rows) {
            if (row.getDeptId() == null) {
                continue;
            }
            BedMapVO.DeptOption option = byDept.computeIfAbsent(row.getDeptId(), id -> {
                BedMapVO.DeptOption created = new BedMapVO.DeptOption();
                created.setDeptId(id);
                created.setDeptName(row.getDeptName());
                return created;
            });
            option.setTotal(option.getTotal() + intOf(row.getTotal()));
            option.setOccupied(option.getOccupied() + intOf(row.getOccupied()));
            option.setReserved(option.getReserved() + intOf(row.getReserved()));
        }
        return new ArrayList<>(byDept.values());
    }

    /**
     * 病区下拉：deptIds 非空时只保留落在该科室集合内的病区（子树收口）；按病区名排序。
     */
    public static List<BedMapVO.WardOption> wardOptions(List<BedScopeCountVO> rows, Set<Long> deptIds) {
        List<BedMapVO.WardOption> options = new ArrayList<>();
        for (BedScopeCountVO row : rows) {
            if (row.getWardId() == null) {
                continue;
            }
            if (deptIds != null && !deptIds.contains(row.getDeptId())) {
                continue;
            }
            BedMapVO.WardOption option = new BedMapVO.WardOption();
            option.setWardId(row.getWardId());
            option.setWardName(row.getWardName());
            option.setDeptId(row.getDeptId());
            option.setTotal(intOf(row.getTotal()));
            option.setOccupied(intOf(row.getOccupied()));
            option.setReserved(intOf(row.getReserved()));
            options.add(option);
        }
        options.sort(Comparator.comparing(BedMapVO.WardOption::getWardName,
                        Comparator.nullsLast(String::compareTo))
                .thenComparing(BedMapVO.WardOption::getWardId, Comparator.nullsLast(Long::compareTo)));
        return options;
    }

    private static int intOf(Integer value) {
        return value == null ? 0 : value;
    }
}

