package com.his.clinical.service;

import com.his.clinical.dto.MyVisitQueryDTO;
import com.his.clinical.vo.MyVisitListVO;
import com.his.common.base.PageResult;

/**
 * 「我的就诊」：门诊医生当天本人接诊患者的回看入口。
 * 只读，数据范围在服务端按登录医生强制收口。
 */
public interface MyVisitService {

    /**
     * 当天本人接诊患者分页。
     */
    PageResult<MyVisitListVO> page(MyVisitQueryDTO query);
}
