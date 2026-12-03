package com.his.outpatient.service;

import com.his.common.base.PageResult;
import com.his.outpatient.dto.FrontDeskLoanPageQueryDTO;
import com.his.outpatient.dto.FrontDeskLoanReturnDTO;
import com.his.outpatient.dto.FrontDeskLoanUpsertDTO;
import com.his.outpatient.dto.FrontDeskLocationPageQueryDTO;
import com.his.outpatient.dto.FrontDeskLocationUpsertDTO;
import com.his.outpatient.dto.FrontDeskServiceCloseDTO;
import com.his.outpatient.dto.FrontDeskServicePageQueryDTO;
import com.his.outpatient.dto.FrontDeskServiceUpsertDTO;
import com.his.outpatient.vo.ClinicStopNoticeVO;
import com.his.outpatient.vo.FrontDeskLoanVO;
import com.his.outpatient.vo.FrontDeskLocationVO;
import com.his.outpatient.vo.FrontDeskOverviewVO;
import com.his.outpatient.vo.FrontDeskServiceRecordVO;

import java.util.List;

/**
 * 导诊服务台：便民物品借还 + 综合服务登记（失物/盖章/报告/陪诊）。
 *
 * <p>仅服务一楼导诊台（role7）；不碰挂号、收费、医保与检查预约。</p>
 */
public interface FrontDeskService {

    /** 顶部概览：借出中/超期/今日借出/待办事项 */
    FrontDeskOverviewVO overview();

    /** 便民借还分页 */
    PageResult<FrontDeskLoanVO> pageLoan(FrontDeskLoanPageQueryDTO dto);

    /** 借出登记，返回记录 id */
    String borrow(FrontDeskLoanUpsertDTO dto);

    /** 归还核销（写归还时间、消毒人） */
    void returnLoan(FrontDeskLoanReturnDTO dto);

    /** 服务登记分页 */
    PageResult<FrontDeskServiceRecordVO> pageService(FrontDeskServicePageQueryDTO dto);

    /** 新增服务登记，返回记录 id */
    String registerService(FrontDeskServiceUpsertDTO dto);

    /** 办结（写办结人/时间/领用人） */
    void closeService(FrontDeskServiceCloseDTO dto);

    /** 今日停诊公告（只读，来自门诊号源停诊） */
    List<ClinicStopNoticeVO> todayStopNotices();

    /** 院内位置指引分页（问路速查） */
    PageResult<FrontDeskLocationVO> pageLocation(FrontDeskLocationPageQueryDTO dto);

    /** 新增/修改位置指引，返回记录 id */
    String saveLocation(FrontDeskLocationUpsertDTO dto);
}

