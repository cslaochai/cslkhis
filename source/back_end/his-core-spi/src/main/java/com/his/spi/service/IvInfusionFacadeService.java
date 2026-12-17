package com.his.spi.service;

import com.his.spi.vo.IvBottleVO;
import com.his.spi.vo.IvChargeItemVO;

import java.util.List;

/**
 * 门诊输液来源端口：输液室的任务单从哪来。
 *
 * <p>事实宿主是临床域的处方（{@code biz_prescription} / {@code biz_prescription_detail}）：
 * 医生开立静滴处方 → 患者缴费 → 输液室按「处方 + 组合组」接单执行。
 * 输液室只读处方快照，不反向改处方状态；处方作废/退药由药房与收费域负责。</p>
 */
public interface IvInfusionFacadeService {

    /**
     * 待接单的输液瓶（已缴费、未退药、给药途径属静脉类的处方明细，按 处方+组合组 聚合）。
     *
     * @param keyword 患者姓名 / 处方号 / 患者号 模糊（为空不过滤）
     * @param limit   最大条数（服务端夹取）
     * @return 按缴费时间升序（先缴先输）
     */
    List<IvBottleVO> listPendingBottles(String keyword, int limit);

    /**
     * 按处方与组合组重取一瓶（签到前的服务端复核，不能信任前端传来的患者与药品）。
     *
     * @return 处方不存在、未缴费、非静脉途径或无有效明细时返回 {@code null}
     */
    IvBottleVO getBottle(Long prescriptionId, Integer comboGroup);

    /**
     * 静脉输液收费项目（sys_treatment_item 中输液室口径的项目与单价）。
     *
     * @return 项目未维护时返回 {@code null}（输液仍可执行，但记不了费，由调用方留痕）
     */
    IvChargeItemVO intravenousChargeItem();
}