package com.his.platform.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.platform.dto.MaintainIdsDTO;
import com.his.platform.dto.MaintainOrderAssignDTO;
import com.his.platform.dto.MaintainOrderFinishDTO;
import com.his.platform.dto.MaintainOrderPageQueryDTO;
import com.his.platform.dto.MaintainPlanGenerateDTO;
import com.his.platform.dto.MaintainPlanPageQueryDTO;
import com.his.platform.vo.MaintainOrderVO;
import com.his.platform.vo.MaintainPlanGenerateVO;
import com.his.platform.vo.MaintainPlanVO;

/**
 * 设备维保计划与派工单：设备科 PM（预防性维护）的计划—派工—完工闭环。
 */
public interface EquipmentMaintainPlanService {

    /** 计划分页 */
    IPage<MaintainPlanVO> planListPage(MaintainPlanPageQueryDTO q);

    /** 按年度为在用设备排期 */
    MaintainPlanGenerateVO generate(MaintainPlanGenerateDTO dto);

    /** 取消计划（待执行才可取消） */
    void cancelPlans(MaintainIdsDTO dto);

    /** 派工单分页 */
    IPage<MaintainOrderVO> orderListPage(MaintainOrderPageQueryDTO q);

    /** 批量派工：计划 → 派工单 */
    int assign(MaintainOrderAssignDTO dto);

    /** 完工：生成维保记录 + 回写设备档案 + 计划置已完成 */
    MaintainOrderVO finish(MaintainOrderFinishDTO dto);

    /** 作废派工单（计划退回待执行） */
    void voidOrders(MaintainIdsDTO dto);
}
