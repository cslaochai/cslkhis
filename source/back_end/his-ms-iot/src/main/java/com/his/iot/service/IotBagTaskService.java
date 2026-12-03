package com.his.iot.service;

import com.his.iot.dto.IotBagTaskCompleteDTO;
import com.his.iot.vo.IotBagTaskCompleteVO;
import com.his.iot.vo.IotBagTaskVO;

import java.util.List;

/**
 * 换瓶待办：把「输液泵余量不足/输空」这类设备事件，翻成护士能执行的床旁换瓶动作。
 * <p>
 * 设备只知道「我这台泵空了」，落到哪个患者、哪张床、归哪个科室只有 HIS 的绑定关系知道；
 * 所以这一层在 HIS 做，不依赖任何新表：待办是事件表的一个筛选视图，完成动作是
 * 「销警 + 下行 BAG_CHANGED 指令」。
 */
public interface IotBagTaskService {

    /**
     * 当前待换瓶清单（限定科室数据范围）。
     *
     * @param deptId 科室；为空时受限角色落授权集合、非受限角色看全院
     */
    List<IotBagTaskVO> listPending(Long deptId);

    /**
     * 执行换瓶：校验设备在院绑定 → 下发新袋容量 → 一并销掉该泵所有未处理的换瓶告警。
     *
     * @throws com.his.common.exception.BusinessException 事件不存在/已处理、设备未绑定在院患者、
     *         数据权限不足、下行指令未发出
     */
    IotBagTaskCompleteVO complete(IotBagTaskCompleteDTO dto);
}
