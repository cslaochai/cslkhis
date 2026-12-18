package com.his.iot.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.iot.dto.*;
import com.his.iot.vo.DeviceRentalCatalogVO;
import com.his.iot.vo.DeviceRentalOrderVO;

import java.util.List;

/**
 * 设备共享调配：共享池目录、申请单、审批、发放、归还、验收。
 */
public interface IotDeviceRentalService {

    /**
     * 共享池目录（设备台账可共享且在用），带当前可借/总台数。
     */
    List<DeviceRentalCatalogVO> listCatalog(String keyword);

    /**
     * 申请单分页。临床岗位只看本科室申请；设备科/管理员看全院。
     */
    IPage<DeviceRentalOrderVO> listPage(DeviceRentalPageQueryDTO query);

    DeviceRentalOrderVO getDetail(Long id);

    /**
     * 临床科室发起申请（一行一台设备）。
     */
    Long create(DeviceRentalCreateDTO dto);

    /**
     * 补发审批：仅待审批单可调，重开一轮工作流（审批在统一待办处理，页面不再直接改审批状态）。
     */
    void resubmitApproval(Long id);

    /**
     * 设备科发放：分配具体设备；IoT 泵同时绑定患者。
     */
    void issue(DeviceRentalActionDTO dto);

    /**
     * 某患者在用的借用单（护士在医嘱执行页还机用，带明细设备号）。
     * 只取「使用中」：待验收及以后已经还过了，不该再出现在还机入口。
     */
    List<DeviceRentalOrderVO> listInUseByAdmission(Long admissionId);

    /**
     * 临床申请归还：设备进入待验收。
     */
    void markReturn(DeviceRentalReturnDTO dto);

    /**
     * 设备科验收：IoT 设备解绑，明细完成，库存恢复。
     */
    void accept(DeviceRentalActionDTO dto);

    /**
     * 到点该归还的单：状态使用中 + 预计归还时间已到（含已超期），按最该还的排前面。
     *
     * <p>预计归还时间是临床答应的还机时点。到点不还，设备就一直挂在患者身上，
     * 共享池可借数被永久占用，患者出院后绑定也清不掉。
     *
     * @param limit 单轮最多取多少单，防一次把调度线程拖住
     */
    List<Long> listDueReturnOrderIds(int limit);

    /**
     * 单笔到点自动归还：归还 + 验收（验收才真正解绑）。
     *
     * <p>必须逐单调用（各自独立事务）：某台泵的绑定已被换机解掉时这一单会失败，
     * 不能把同批其它单一起回滚掉。已不是使用中 / 未到点的直接跳过，重复调用安全。
     *
     * <p>为什么要连验收一起做：仿真口径下泵不可能真被人送回设备科，卡在待验收等于没还。
     */
    void autoReturnOne(Long id);
}
