package com.his.spi.service;

import com.his.spi.vo.OperationPackSourceVO;

import java.util.List;

/**
 * 手术申请取数端口（表的宿主模块 = his-ms-operation）。
 *
 * <p>存在的理由：器械包回收必须挂到"哪台手术用完的"，否则护士交上来的包和手术清点单
 * 各说各话。这里只提供只读取数（近 N 天本科室手术、按 ID 取单），写操作仍归手术模块。
 */
public interface OperationPackSourceFacadeService {

    /**
     * 某员工/某科室近 N 天的手术申请单（不含已取消），用于回收申请时选来源手术。
     *
     * <p>口径 = 「我参与的手术（洗手/巡回）**或** 本科室申请的手术」：器械是手术室护士送交的，
     * 而手术单的申请科室是病区——只按科室过滤，手术室护士永远拉不到单；只按人不限科室，
     * 没被指派的人又一条都看不到。两条并起来才既真实又不跨院暴露。
     *
     * @param employeeId 当前员工ID（可空）
     * @param deptId     当前岗位科室ID（可空，两者都空返回空列表，不放大成全院）
     * @param days       回溯天数（1~30，越界按 7 天处理）
     */
    List<OperationPackSourceVO> listRecentByOperator(Long employeeId, Long deptId, int days);

    /**
     * 按手术申请单ID取摘要（含该台手术的器械清点结果）。
     *
     * @return 不存在或已删除返回 {@code null}
     */
    OperationPackSourceVO findByApplyId(Long applyId);
}
