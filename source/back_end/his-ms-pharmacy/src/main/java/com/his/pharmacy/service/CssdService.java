package com.his.pharmacy.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.pharmacy.dto.CssdDTO;
import com.his.pharmacy.dto.CssdPackApplyDTO;
import com.his.pharmacy.dto.CssdPackConfirmDTO;
import com.his.pharmacy.dto.CssdPackMyPageQueryDTO;
import com.his.pharmacy.dto.CssdPackSignDTO;
import com.his.pharmacy.vo.CssdApplyResultVO;
import com.his.pharmacy.vo.CssdPackVO;
import com.his.spi.vo.OperationPackSourceVO;

import java.util.List;

public interface CssdService {

    CssdPackVO receive(CssdDTO.Receive dto);

    CssdPackVO advance(CssdDTO.Advance dto);

    IPage<CssdPackVO> listPage(CssdDTO.PageQuery q);

    CssdPackVO getDetailById(Long packId);

    /**
     * 临床科室发起回收申请：一次送交可含多只包，生成 applyGroupNo 相同的多只 0-待回收，
     * 并投「器械包待回收」待办给供应室（asset:cssd:edit 持权人）。
     */
    CssdApplyResultVO apply(CssdPackApplyDTO dto);

    /** 供应室确认回收（0-待回收 → 1-已回收）；同批包全部收齐后闭环供应室待办 */
    CssdPackVO receiveConfirm(CssdPackConfirmDTO dto);

    /** 申领科室签收（6-已发放 → 7-已签收） */
    CssdPackVO sign(CssdPackSignDTO dto);

    /** 当前岗位科室的器械包（待回收 / 待签收 / 已签收） */
    IPage<CssdPackVO> myListPage(CssdPackMyPageQueryDTO q);

    /**
     * 当前员工/科室近 N 天手术申请（回收申请选来源手术用），带该台手术的器械清点结果。
     * 口径 = 我参与的手术（洗手/巡回）或本科室申请的手术，员工与科室都由当前岗位决定，
     * 不收外部入参——否则等于让任何护士挑任意科室的手术单。
     */
    List<OperationPackSourceVO> listOperationSources(int days);
}
