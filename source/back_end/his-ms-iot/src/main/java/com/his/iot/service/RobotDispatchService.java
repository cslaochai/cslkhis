package com.his.iot.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.fasterxml.jackson.databind.JsonNode;
import com.his.iot.dto.RobotDispatchAssignDTO;
import com.his.iot.dto.RobotDispatchCancelDTO;
import com.his.iot.dto.RobotDispatchCreateDTO;
import com.his.iot.dto.RobotDispatchPageQueryDTO;
import com.his.iot.vo.RobotDispatchOrderVO;
import com.his.iot.vo.RobotDispatchTrackVO;
import com.his.iot.vo.RobotFleetVO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 物流机器人调度：配送任务单创建、派车分配、状态回写、车队状态总览。
 */
public interface RobotDispatchService {

    /** 新建配送任务单；autoAssign=true 时落单后立即派车。返回落单后的单据（含单号、站点快照、总重）。 */
    RobotDispatchOrderVO create(RobotDispatchCreateDTO dto);

    /** 任务单分页。 */
    IPage<RobotDispatchOrderVO> listPage(RobotDispatchPageQueryDTO query);

    /** 任务单详情。 */
    RobotDispatchOrderVO getDetail(Long id);

    /** 派车：指定机器人或自动选空闲车；下行 ASSIGN_TASK 指令。 */
    void assign(RobotDispatchAssignDTO dto);

    /**
     * 待调度队列的单号：按「优先级降序 + 落单时间升序」排，急送先出队。
     * 供补派任务逐单调用 {@link #assignAs}，每单各自一个事务。
     */
    List<Long> pendingOrderIds(int limit);

    /**
     * 系统补派（无登录态）：操作人由调用方显式传入（定时任务传 {@code system:robotDispatch}），
     * 不在实现里回落默认值。派车选车、锁车、防双派与人工派车完全同一条路径。
     */
    void assignAs(Long orderId, String robotNo, String operatorName, Long operatorId);

    /**
     * 孤儿单回收：已派单/配送中超过 {@code staleMinutes} 分钟没有进展、而机器人遥测已经回到空闲（或在桩）的单据，
     * 认定指令丢失，转异常并释放车号。
     * <p>
     * 仿真进程重启、调试断点、机器休眠都会留下这种单：车已经是 IDLE，HIS 却一直当它忙碌，
     * 调度队列一张也派不出去。30 分钟的超时兜底太慢，这里用「遥测实测状态」提前对账。
     */
    void reconcileOrphanOrders(int staleMinutes);

    /** 取消任务单（待调度/已派单可取消）。 */
    void cancel(RobotDispatchCancelDTO dto);

    /** 车队状态：台账 + 最新遥测 + 当前执行任务。 */
    List<RobotFleetVO> fleet();

    /**
     * 发起人视角的配送单追踪：只返回当前登录人自己发起的单（最近 24 小时）。
     * <p>
     * 站点端叫车只有「发起」码、没有调度台的 list 权限，叫完车之后没有第二个入口能看到单走到哪了；
     * 这个接口按 requester_id 收口（不收科室、不开放全量），带机器人实时位置、排队位次与执行轨迹。
     */
    List<RobotDispatchTrackVO> myTracking();

    /**
     * 设备事件回执回写：按事件码把任务单状态推到配送中/已签收，回填签收人与行程回执。
     * 由事件落库链路调用，订单与事件按 orderNo 关联。
     */
    void syncFromEvent(String eventCode, String orderNo, JsonNode data, String deviceNo, LocalDateTime ts);
}
