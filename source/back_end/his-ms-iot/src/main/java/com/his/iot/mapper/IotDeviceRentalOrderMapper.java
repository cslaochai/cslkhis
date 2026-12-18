package com.his.iot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.iot.entity.IotDeviceRentalOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface IotDeviceRentalOrderMapper extends BaseMapper<IotDeviceRentalOrder> {

    /**
     * 工作流审批结果回写申请单：仅待审批（status=1）可落，避免并发/重复回调洗状态。
     * <p>目标状态（2-待发放 / 7-已驳回）由调用方按流程终态传入（SQL 文本内码值不在枚举治理范围）。
     */
    @Update("UPDATE biz_device_rental_order SET status = #{status}, approve_by_id = #{approveById}, " +
            "approve_by = #{approveBy}, approve_remark = #{approveRemark}, approve_time = NOW(), update_time = NOW() " +
            "WHERE id = #{id} AND status = 1 AND del_flag = 0")
    int markApproveResult(@Param("id") Long id,
                          @Param("status") Integer status,
                          @Param("approveById") Long approveById,
                          @Param("approveBy") String approveBy,
                          @Param("approveRemark") String approveRemark);
}
