package com.his.pharmacy.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.pharmacy.dto.CssdDemandIssueDTO;
import com.his.pharmacy.dto.CssdDemandPageQueryDTO;
import com.his.pharmacy.dto.CssdDemandPrepDTO;
import com.his.pharmacy.vo.CssdDemandVO;

import java.util.List;

/**
 * 器械包需求单：按台次带出的备包任务，从「待配包」走到「已签收」。
 *
 * <p>这条链的写操作只有三个，且分属两个岗位：供应室配包、发放（{@code asset:cssd:edit}），
 * 手术间签收（{@code asset:cssd:apply}）。手术医师不参与器械包，也看不到备包明细。
 */
public interface CssdDemandService {

    /**
     * 需求单分页（供应室视角：待配包 / 已发放）。
     */
    IPage<CssdDemandVO> listPage(CssdDemandPageQueryDTO query);

    /**
     * 某台手术的器械包清单（手术申请详情页签）。
     */
    List<CssdDemandVO> listByApply(Long applyId);

    /**
     * 需求单详情。
     */
    CssdDemandVO getDetailById(Long id);

    /**
     * 配包：按需求生成/绑定器械包实例，状态 0→1。
     *
     * <p>灭菌方式取模板默认值，允许供应室覆盖；包实例落「5-待发放」等发。
     */
    CssdDemandVO prep(CssdDemandPrepDTO dto);

    /**
     * 发放：状态 1→2，包实例转「6-已发放」，记送达方式。
     */
    CssdDemandVO issue(CssdDemandIssueDTO dto);

    /**
     * 手术间签收：状态 2→3，包实例转「7-已签收」，记签收人与时间。
     */
    CssdDemandVO sign(Long id);
}
