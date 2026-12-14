package com.his.pharmacy.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.pharmacy.entity.BizPurchaseOrderEquipmentDetail;
import com.his.pharmacy.vo.PurchaseOrderEquipmentItemVO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 设备采购明细 Mapper
 */
@Mapper
public interface BizPurchaseOrderEquipmentDetailMapper extends BaseMapper<BizPurchaseOrderEquipmentDetail> {

    /**
     * 订单下的设备明细
     */
    @Select("SELECT id, order_id, equipment_name, brand, model, category, quantity, unit_price, amount, " +
            "       received_qty, dept_id, dept_name, warranty_months, remark, create_time " +
            "FROM biz_purchase_order_detail_equipment " +
            "WHERE del_flag = 0 AND order_id = #{orderId} ORDER BY id ASC")
    List<PurchaseOrderEquipmentItemVO> selectByOrder(@Param("orderId") Long orderId);

    /**
     * 明细条数（审批前置校验用）
     */
    @Select("SELECT COUNT(*) FROM biz_purchase_order_detail_equipment WHERE del_flag = 0 AND order_id = #{orderId}")
    long countByOrder(@Param("orderId") Long orderId);

    /**
     * 已验收台数合计（判"验收完成"与"能否改单"）
     */
    @Select("SELECT IFNULL(SUM(received_qty), 0) FROM biz_purchase_order_detail_equipment WHERE del_flag = 0 AND order_id = #{orderId}")
    int sumReceivedByOrder(@Param("orderId") Long orderId);

    /**
     * 物理删除订单明细
     *
     * ⚠ 必须物理删除：uk_order_equipment(order_id, equipment_name, model) 不含 del_flag，
     *   逻辑删会占着唯一键，重新录入同型号设备直接 Duplicate entry。
     */
    @Delete("DELETE FROM biz_purchase_order_detail_equipment WHERE order_id = #{orderId}")
    int deleteByOrderIdPhysically(@Param("orderId") Long orderId);

    /**
     * 推进已验收台数（验收成功后回写；条件里再带一次余量判断，防并发验收超收）
     */
    @Update("UPDATE biz_purchase_order_detail_equipment SET received_qty = received_qty + #{qty} " +
            "WHERE id = #{detailId} AND del_flag = 0 AND received_qty + #{qty} <= quantity")
    int increaseReceived(@Param("detailId") Long detailId, @Param("qty") int qty);
}