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
     * 本科室近 N 天的手术申请单（不含已取消），用于回收申请时选来源手术。
     *
     * @param deptId 科室ID（为空返回空列表，不放大成全院）
     * @param days   回溯天数（1~30，越界按 7 天处理）
     */
    List<OperationPackSourceVO> listRecentByDept(Long deptId, int days);

    /**
     * 按手术申请单ID取摘要（含该台手术的器械清点结果）。
     *
     * @return 不存在或已删除返回 {@code null}
     */
    OperationPackSourceVO findByApplyId(Long applyId);
}
