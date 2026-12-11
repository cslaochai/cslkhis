package com.his.iot.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.IotEventCodeEnum;
import com.his.common.enums.RobotDispatchPriorityEnum;
import com.his.common.enums.RobotDispatchSourceEnum;
import com.his.common.enums.RobotDispatchStatusEnum;
import com.his.common.enums.RobotGoodsTypeEnum;
import com.his.common.enums.RobotStationTypeEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.iot.dto.IotLatestQueryDTO;
import com.his.iot.dto.RobotDispatchAssignDTO;
import com.his.iot.dto.RobotDispatchCancelDTO;
import com.his.iot.dto.RobotDispatchCreateDTO;
import com.his.iot.dto.RobotDispatchPageQueryDTO;
import com.his.iot.entity.IotDevice;
import com.his.iot.entity.IotEvent;
import com.his.iot.entity.IotRobotDispatchOrder;
import com.his.iot.entity.RobotStation;
import com.his.iot.mapper.IotDeviceMapper;
import com.his.iot.mapper.IotEventMapper;
import com.his.iot.mapper.IotRobotDispatchOrderMapper;
import com.his.iot.service.IotDeviceService;
import com.his.iot.service.IotTelemetryService;
import com.his.iot.service.RobotDispatchService;
import com.his.iot.service.RobotStationService;
import com.his.iot.support.IotMqttPublisher;
import com.his.iot.support.RobotDispatchConst;
import com.his.iot.vo.IotDeviceVO;
import com.his.iot.vo.IotLatestVO;
import com.his.iot.vo.IotMetricVO;
import com.his.iot.vo.RobotDispatchOrderVO;
import com.his.iot.vo.RobotDispatchTrackVO;
import com.his.iot.vo.RobotDispatchTraceVO;
import com.his.iot.vo.RobotFleetVO;
import com.his.spi.service.RedisSequenceService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 物流机器人调度实现。
 * <p>
 * 车队全院共享：任务单由各站点/设备科发起，调度按空闲状态与电量选车，指令经 MQTT 下行到机器人；
 * 执行过程事件（TASK_START / TASK_COMPLETE 等）回写单据状态与行程回执。
 */
@Service
@RequiredArgsConstructor
public class RobotDispatchServiceImpl extends ServiceImpl<IotRobotDispatchOrderMapper, IotRobotDispatchOrder>
        implements RobotDispatchService {

    private static final Logger log = LoggerFactory.getLogger(RobotDispatchServiceImpl.class);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    /** 孤儿单回收操作人：与补派的 system:robotDispatch 分开落值，回查能区分「派车」和「回收」。 */
    private static final String ORPHAN_OPERATOR = "system:robotReconcile";
    /** 我的配送单只看最近 24 小时：更早的单走调度台历史查询，浮窗里堆着反而找不到在途那张。 */
    private static final long MY_TRACK_HOURS = 24;
    /** 浮窗最多列 10 张：站点一天发不了这么多，多了也翻不到。 */
    private static final int MY_TRACK_LIMIT = 10;
    /** 同路线参考时长最小样本：少于 3 张不给数字，避免把一单的偶然值当「预计」。 */
    private static final int REFERENCE_MIN_SAMPLES = 3;
    /** 轨迹事件码：机器人执行过程回执。按落单→完成的时间窗捞，再按单号过滤，不建额外索引。 */
    private static final List<String> TRACE_EVENT_CODES = List.of(
            IotEventCodeEnum.CARGO_LOADED.getCode(),
            IotEventCodeEnum.TASK_START.getCode(),
            IotEventCodeEnum.ELEVATOR_WAIT.getCode(),
            IotEventCodeEnum.TASK_RESUME.getCode(),
            IotEventCodeEnum.CARGO_UNLOAD.getCode(),
            IotEventCodeEnum.TASK_COMPLETE.getCode());

    /** 可接新单的遥测状态：原地空闲直接可派；充电中的车按电量单独判定（见 pickFreeRobot）。 */
    private static final Set<String> DISPATCHABLE_STATES = Set.of("IDLE");
    /** 派单最低电量(%)：回桩线再高 10 个点，低于此值车要回桩补能，不接新单。 */
    private static final double MIN_DISPATCH_BATTERY = RobotDispatchConst.CHARGE_START_BATTERY + 10d;
    /** 楼层文本解析：B1 → -1，2F → 2，12F → 12。存量单据没有站点ID时兜底用。 */
    private static final Pattern FLOOR_PATTERN = Pattern.compile("^(B?)(\\d+)");

    private final IotDeviceMapper iotDeviceMapper;
    private final IotEventMapper iotEventMapper;
    private final IotDeviceService iotDeviceService;
    private final IotTelemetryService iotTelemetryService;
    private final IotMqttPublisher publisher;
    private final RedisSequenceService redisSequenceService;
    private final RobotStationService stationService;
    private final ObjectMapper json = new ObjectMapper();

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RobotDispatchOrderVO create(RobotDispatchCreateDTO dto) {
        CurrentUser user = requireUser();

        // 站点主数据是唯一事实：名称、楼栋楼层、来源都由站点带出，下单人不再手填
        // 发起站点前端不选：显式传入（仿真/直连）才校验，否则按当前岗位科室定位，定位不到记手工派单
        RobotStation apply = dto.getApplyStationId() == null
                ? stationService.findApplyStation(user.getDeptId(), user.getDeptName())
                : stationService.requireEnabled(dto.getApplyStationId());
        RobotStation from = stationService.requireStation(dto.getFromStationId(), true);
        RobotStation to = stationService.requireStation(dto.getToStationId(), false);
        if (Objects.equals(from.getId(), to.getId())) {
            throw new BusinessException(400, "取货点与收货点不能是同一站点");
        }

        // 重量 = 品类单箱基准重量 × 箱数（品类口径见 RobotGoodsTypeEnum，不接受手填总重）
        Double unitKg = RobotGoodsTypeEnum.unitWeightOf(dto.getGoodsType());
        if (unitKg == null) {
            throw new BusinessException(400, "物品品类不合法：" + dto.getGoodsType());
        }
        int boxes = dto.getBoxCount();
        int maxBox = (int) Math.floor(RobotDispatchConst.NOMINAL_PAYLOAD_KG / unitKg);
        if (boxes > maxBox) {
            throw new BusinessException(400, dto.getGoodsType() + "单趟最多 " + maxBox
                    + " 箱（单车额定 " + (int) RobotDispatchConst.NOMINAL_PAYLOAD_KG + "kg）");
        }

        IotRobotDispatchOrder order = new IotRobotDispatchOrder();
        order.setOrderNo(nextOrderNo());
        order.setSourceType(apply == null
                ? RobotDispatchSourceEnum.MANUAL.getCode()
                : RobotStationTypeEnum.sourceTypeOf(apply.getStationType()));
        order.setSourceDeptName(TextUtil.cut(
                apply != null ? apply.getStationName() : user.getDeptName(), 100, ""));
        order.setApplyStationId(apply == null ? null : apply.getId());
        order.setRequesterId(user.getEmployeeId());
        order.setRequesterName(TextUtil.hasText(user.getRealName()) ? user.getRealName() : user.getUsername());
        order.setGoodsType(dto.getGoodsType());
        order.setGoodsName(TextUtil.cut(dto.getGoodsName(), 200));
        order.setFromStationId(from.getId());
        order.setFromStation(from.getStationName());
        order.setToStationId(to.getId());
        order.setToStation(to.getStationName());
        order.setToFloor(to.getFloorNo());
        order.setPriority(dto.getPriority());
        order.setBoxCount(boxes);
        order.setLoadKg(round1(unitKg * boxes));
        order.setStatus(RobotDispatchStatusEnum.PENDING_DISPATCH.getCode());
        order.setRemark(TextUtil.cut(dto.getRemark(), 500));
        baseMapper.insert(order);

        if (Boolean.TRUE.equals(dto.getAutoAssign())) {
            try {
                RobotDispatchAssignDTO assign = new RobotDispatchAssignDTO();
                assign.setId(order.getId());
                assign.setRobotNo(dto.getRobotNo());
                assign(assign);
            } catch (BusinessException e) {
                // 无空闲车 / 下行通道不可用：单据保留在待调度队列，不丢单，稍后可在列表里手工派车
                log.warn("任务单 {} 自动派车未成功，留在待调度队列：{}", order.getOrderNo(), e.getMessage());
            }
        }
        return toVo(baseMapper.selectById(order.getId()), robotNameMap());
    }

    @Override
    public IPage<RobotDispatchOrderVO> listPage(RobotDispatchPageQueryDTO query) {
        String kw = TextUtil.trim(query.getKeyword());
        LambdaQueryWrapper<IotRobotDispatchOrder> w = new LambdaQueryWrapper<IotRobotDispatchOrder>()
                .eq(query.getStatus() != null, IotRobotDispatchOrder::getStatus, query.getStatus())
                .eq(query.getPriority() != null, IotRobotDispatchOrder::getPriority, query.getPriority())
                .eq(TextUtil.hasText(query.getSourceType()), IotRobotDispatchOrder::getSourceType, query.getSourceType())
                .eq(TextUtil.hasText(query.getRobotNo()), IotRobotDispatchOrder::getRobotNo, query.getRobotNo())
                .and(TextUtil.hasText(kw), x -> x
                        .like(IotRobotDispatchOrder::getOrderNo, kw)
                        .or().like(IotRobotDispatchOrder::getGoodsName, kw)
                        .or().like(IotRobotDispatchOrder::getFromStation, kw)
                        .or().like(IotRobotDispatchOrder::getToStation, kw)
                        .or().like(IotRobotDispatchOrder::getRequesterName, kw))
                .orderByDesc(IotRobotDispatchOrder::getPriority)
                .orderByDesc(IotRobotDispatchOrder::getCreateTime)
                .orderByDesc(IotRobotDispatchOrder::getId);
        Page<IotRobotDispatchOrder> page = baseMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), w);
        Map<String, String> robotNames = robotNameMap();
        Page<RobotDispatchOrderVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(page.getRecords().stream().map(o -> toVo(o, robotNames)).toList());
        return result;
    }

    @Override
    public RobotDispatchOrderVO getDetail(Long id) {
        return toVo(requireOrder(id), robotNameMap());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assign(RobotDispatchAssignDTO dto) {
        CurrentUser user = requireUser();
        doAssign(dto.getId(), dto.getRobotNo(), user.getRealName(), user.getEmployeeId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignAs(Long orderId, String robotNo, String operatorName, Long operatorId) {
        doAssign(orderId, robotNo, operatorName, operatorId);
    }

    /**
     * 派车主体：人工派车与队列补派共用一条路径（选车 → 锁车 → 复核在途 → 下发 → 改单）。
     * <p>
     * operator 由调用方显式给出：手工派车取当前登录人，补派没有登录态，由任务传 {@code system:robotDispatch}。
     * 不在这里回落"未知操作人"——取不到就是传错了，宁可报错。
     */
    private void doAssign(Long orderId, String requestedRobotNo, String operatorName, Long operatorId) {
        IotRobotDispatchOrder order = requireOrder(orderId);
        if (!Objects.equals(RobotDispatchStatusEnum.PENDING_DISPATCH.getCode(), order.getStatus())) {
            throw new BusinessException(400, "当前状态不可派车：" + RobotDispatchStatusEnum.getLabelOrUnknown(order.getStatus()));
        }

        String robotNo = TextUtil.hasText(requestedRobotNo) ? requestedRobotNo : pickFreeRobot(order);
        // 锁车行 + 复核：选车到锁车之间可能被另一张单抢先派走，锁住之后再确认一次才算数
        lockRobot(robotNo);
        assertRobotIdle(robotNo);
        assertDockCodeReady(order);

        ObjectNode payload = buildPayload(order);
        boolean sent = publisher.publishCommand("robot", robotNo, "ASSIGN_TASK", order.getOrderNo(), payload);
        if (!sent) {
            throw new BusinessException(503, "指令下发通道不可用，派车未生效；请确认 MQTT broker 后重新派车");
        }

        order.setRobotNo(robotNo);
        order.setStatus(RobotDispatchStatusEnum.DISPATCHED.getCode());
        order.setDispatchBy(operatorName);
        order.setDispatchById(operatorId);
        order.setDispatchTime(LocalDateTime.now());
        // 必须显式设：strictUpdateFill 只在字段为空时才填，实体从库里带出来的还是落单时间，
        // 不写这一行，队列刚派出去的老单会被 RobotOrderTimeoutTask 当「30 分钟无进展」秒杀
        order.setUpdateTime(LocalDateTime.now());
        baseMapper.updateById(order);
    }

    /**
     * 派车前校验起止站点是否对过厂商停靠点码。
     * <p>
     * 真机（MQTT broker 已配置）缺码直接拒派：报文只剩站点名和楼层，车会停在楼里某处或找不到点，
     * 比"没派出去"更难排查。仿真通道（broker 未配置）只记警告照常放行，演示仍按名称/楼层兜底。
     * 历史单据没有站点 id（只有文本快照），无从校验，不在此列。
     */
    private void assertDockCodeReady(IotRobotDispatchOrder order) {
        List<String> missing = new ArrayList<>();
        collectMissingDock(missing, order.getFromStationId(), "取货点");
        collectMissingDock(missing, order.getToStationId(), "收货点");
        if (missing.isEmpty()) {
            return;
        }
        String detail = String.join("、", missing) + " 未填厂商停靠点码";
        if (publisher.isBrokerConfigured()) {
            throw new BusinessException(400, detail + "，机器人无法定位停靠；请在「机器人站点」补齐后重新派车");
        }
        log.warn("派车 {}：{}（仿真通道无真机，按站点名/楼层兜底下发）", order.getOrderNo(), detail);
    }

    private void collectMissingDock(List<String> missing, Long stationId, String role) {
        if (stationId == null) {
            return;
        }
        RobotStation station = stationService.findById(stationId);
        if (station != null && !TextUtil.hasText(station.getDockCode())) {
            missing.add(role + "「" + station.getStationName() + "」");
        }
    }

    @Override
    public List<Long> pendingOrderIds(int limit) {
        int cap = Math.max(1, Math.min(limit, 50));
        return baseMapper.selectList(new LambdaQueryWrapper<IotRobotDispatchOrder>()
                        .eq(IotRobotDispatchOrder::getStatus, RobotDispatchStatusEnum.PENDING_DISPATCH.getCode())
                        .orderByDesc(IotRobotDispatchOrder::getPriority)
                        .orderByAsc(IotRobotDispatchOrder::getCreateTime)
                        .orderByAsc(IotRobotDispatchOrder::getId)
                        .last("LIMIT " + cap))
                .stream().map(IotRobotDispatchOrder::getId).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(RobotDispatchCancelDTO dto) {
        IotRobotDispatchOrder order = requireOrder(dto.getId());
        if (!List.<Integer>of(RobotDispatchStatusEnum.PENDING_DISPATCH.getCode(),
                RobotDispatchStatusEnum.DISPATCHED.getCode()).contains(order.getStatus())) {
            throw new BusinessException(400, "当前状态不可取消：" + RobotDispatchStatusEnum.getLabelOrUnknown(order.getStatus()));
        }
        if (Objects.equals(RobotDispatchStatusEnum.DISPATCHED.getCode(), order.getStatus())
                && TextUtil.hasText(order.getRobotNo())) {
            publisher.publishCommand("robot", order.getRobotNo(), "CANCEL_TASK", order.getOrderNo(), null);
        }
        order.setStatus(RobotDispatchStatusEnum.CANCELLED.getCode());
        order.setCancelReason(TextUtil.cut(dto.getCancelReason(), 500));
        order.setUpdateTime(LocalDateTime.now());
        baseMapper.updateById(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reconcileOrphanOrders(int staleMinutes) {
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(Math.max(1, staleMinutes));
        List<IotRobotDispatchOrder> active = baseMapper.selectList(new LambdaQueryWrapper<IotRobotDispatchOrder>()
                .in(IotRobotDispatchOrder::getStatus,
                        List.of(RobotDispatchStatusEnum.DISPATCHED.getCode(),
                                RobotDispatchStatusEnum.DELIVERING.getCode()))
                .isNotNull(IotRobotDispatchOrder::getRobotNo)
                .lt(IotRobotDispatchOrder::getUpdateTime, deadline));
        if (active.isEmpty()) {
            return;
        }
        // 遥测是实测事实：车已经回空闲/在桩，就不可能还在跑这张单
        Map<String, IotLatestVO> latestByNo = iotTelemetryService.latestShared("robot").stream()
                .collect(Collectors.toMap(IotLatestVO::getDeviceNo, v -> v, (a, b) -> a));
        int released = 0;
        LocalDateTime now = LocalDateTime.now();
        for (IotRobotDispatchOrder order : active) {
            IotLatestVO latest = latestByNo.get(order.getRobotNo());
            String state = latest == null ? null : metricText(latest, "state");
            if (!"IDLE".equals(state) && !"CHARGING".equals(state)) {
                continue;
            }
            order.setStatus(RobotDispatchStatusEnum.ABNORMAL.getCode());
            order.setRobotNo(null);
            order.setCancelReason("机器人已恢复" + ("CHARGING".equals(state) ? "充电" : "空闲")
                    + "，在途单认定丢失，系统回收车号");
            order.setCompleteTime(now);
            order.setUpdateBy(ORPHAN_OPERATOR);
            order.setUpdateTime(now);
            baseMapper.updateById(order);
            released++;
        }
        if (released > 0) {
            log.warn("孤儿单回收：{} 张在途单的机器人已空闲/在桩，转异常并释放车号", released);
        }
    }

    @Override
    public List<RobotFleetVO> fleet() {
        // 车队全院共享：走不收口的清单，受限岗位也要看到整队
        List<IotDeviceVO> roster = iotDeviceService.listSharedFleet("robot");

        IotLatestQueryDTO latestQuery = new IotLatestQueryDTO();
        latestQuery.setDeviceType("robot");
        Map<String, IotLatestVO> latestByNo = iotTelemetryService.latestList(latestQuery).stream()
                .collect(Collectors.toMap(IotLatestVO::getDeviceNo, v -> v, (a, b) -> a));

        // 活跃任务（已派单/配送中）挂到对应车上
        List<IotRobotDispatchOrder> activeOrders = baseMapper.selectList(
                new LambdaQueryWrapper<IotRobotDispatchOrder>()
                        .in(IotRobotDispatchOrder::getStatus,
                                List.of(RobotDispatchStatusEnum.DISPATCHED.getCode(),
                                        RobotDispatchStatusEnum.DELIVERING.getCode())));
        Map<String, IotRobotDispatchOrder> activeByRobot = activeOrders.stream()
                .collect(Collectors.toMap(IotRobotDispatchOrder::getRobotNo, o -> o, (a, b) -> a));

        List<RobotFleetVO> fleet = new ArrayList<>();
        for (IotDeviceVO device : roster) {
            RobotFleetVO vo = new RobotFleetVO();
            vo.setRobotNo(device.getDeviceNo());
            vo.setDeviceName(device.getDeviceName());
            vo.setLocation(device.getLocation());
            IotLatestVO latest = latestByNo.get(device.getDeviceNo());
            if (latest != null) {
                vo.setTs(latest.getTs());
                vo.setOnline(latest.getTs() != null);
                vo.setBattery(metricNumber(latest, "battery"));
                vo.setLoadKg(metricNumber(latest, "loadKg"));
                Double boxCount = metricNumber(latest, "boxCount");
                vo.setBoxCount(boxCount == null ? null : boxCount.intValue());
                vo.setLocationText(metricText(latest, "location"));
                String state = metricText(latest, "state");
                vo.setState(state);
                vo.setStateLabel(stateLabel(state));
            } else {
                vo.setOnline(false);
                vo.setState("OFFLINE");
                vo.setStateLabel("离线");
            }
            IotRobotDispatchOrder active = activeByRobot.get(device.getDeviceNo());
            if (active != null) {
                vo.setCurrentOrderNo(active.getOrderNo());
                vo.setCurrentGoods(active.getGoodsName());
                vo.setCurrentToStation(active.getToStation());
                vo.setCurrentPriority(active.getPriority());
            }
            fleet.add(vo);
        }
        fleet.sort(Comparator.comparing(RobotFleetVO::getRobotNo));
        return fleet;
    }

    @Override
    public List<RobotDispatchTrackVO> myTracking() {
        CurrentUser user = requireUser();
        if (user.getEmployeeId() == null) {
            return List.of();
        }
        List<IotRobotDispatchOrder> orders = baseMapper.selectList(new LambdaQueryWrapper<IotRobotDispatchOrder>()
                .eq(IotRobotDispatchOrder::getRequesterId, user.getEmployeeId())
                .ge(IotRobotDispatchOrder::getCreateTime, LocalDateTime.now().minusHours(MY_TRACK_HOURS))
                .orderByDesc(IotRobotDispatchOrder::getCreateTime)
                .orderByDesc(IotRobotDispatchOrder::getId)
                .last("LIMIT " + MY_TRACK_LIMIT));
        if (orders.isEmpty()) {
            return List.of();
        }
        Map<String, String> robotNames = robotNameMap();
        // 车在哪只能看遥测：站点岗位没有科室收口权限，走 latestList 会被 fail-closed 打成 403
        Map<String, IotLatestVO> latestByNo = iotTelemetryService.latestShared("robot").stream()
                .collect(Collectors.toMap(IotLatestVO::getDeviceNo, v -> v, (a, b) -> a));
        // 同路线参考时长按路线缓存：一次轮询最多 10 张单，同路线重复算就是白跑聚合查询
        Map<String, Integer> referenceSecByRoute = new HashMap<>();
        List<RobotDispatchTrackVO> result = new ArrayList<>(orders.size());
        for (IotRobotDispatchOrder order : orders) {
            result.add(toTrack(order, robotNames, latestByNo, referenceSecByRoute));
        }
        return result;
    }

    @Override
    public void syncFromEvent(String eventCode, String orderNo, JsonNode data, String deviceNo, LocalDateTime ts) {
        if (!TextUtil.hasText(orderNo)) {
            return;
        }
        IotRobotDispatchOrder order = baseMapper.selectOne(
                new LambdaQueryWrapper<IotRobotDispatchOrder>()
                        .eq(IotRobotDispatchOrder::getOrderNo, orderNo)
                        .last("LIMIT 1"));
        if (order == null) {
            return;
        }
        switch (eventCode) {
            case "TASK_START" -> {
                if (Objects.equals(RobotDispatchStatusEnum.PENDING_DISPATCH.getCode(), order.getStatus())
                        || Objects.equals(RobotDispatchStatusEnum.DISPATCHED.getCode(), order.getStatus())) {
                    order.setStatus(RobotDispatchStatusEnum.DELIVERING.getCode());
                    if (!TextUtil.hasText(order.getRobotNo()) && TextUtil.hasText(deviceNo)) {
                        order.setRobotNo(deviceNo);
                    }
                    order.setUpdateTime(LocalDateTime.now());
                    baseMapper.updateById(order);
                }
            }
            case "TASK_COMPLETE" -> {
                order.setStatus(RobotDispatchStatusEnum.COMPLETED.getCode());
                order.setCompleteTime(ts);
                if (data != null) {
                    order.setSigner(text(data, "signer"));
                    order.setTotalSec(intOf(data, "totalSec"));
                    order.setElevatorSec(intOf(data, "elevatorSec"));
                    order.setQueueSec(intOf(data, "queueSec"));
                    order.setRideSec(intOf(data, "rideSec"));
                    Double meters = doubleOf(data, "odometerM");
                    order.setOdometerM(meters);
                }
                order.setUpdateTime(LocalDateTime.now());
                baseMapper.updateById(order);
            }
            default -> {
                // ELEVATOR_WAIT / CARGO_LOADED 等过程事件不改单据状态，只在事件中心留痕
            }
        }
    }

    // ================= 内部 =================

    /**
     * 单张配送单 → 追踪卡：状态、车在哪、排队第几、已用时、真实轨迹。
     * 所有数字都来自库里的事实或遥测，不做「预计已到达」这类推断。
     */
    private RobotDispatchTrackVO toTrack(IotRobotDispatchOrder order, Map<String, String> robotNames,
                                         Map<String, IotLatestVO> latestByNo,
                                         Map<String, Integer> referenceSecByRoute) {
        int status = order.getStatus() == null ? 0 : order.getStatus();
        RobotDispatchTrackVO vo = new RobotDispatchTrackVO();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setStatus(order.getStatus());
        vo.setStatusLabel(RobotDispatchStatusEnum.getLabelOrUnknown(order.getStatus()));
        vo.setPriority(order.getPriority());
        vo.setPriorityLabel(RobotDispatchPriorityEnum.getLabel(order.getPriority()));
        vo.setGoodsType(order.getGoodsType());
        vo.setGoodsName(order.getGoodsName());
        vo.setBoxCount(order.getBoxCount());
        vo.setLoadKg(order.getLoadKg());
        vo.setFromStation(order.getFromStation());
        vo.setToStation(order.getToStation());
        vo.setToFloor(order.getToFloor());
        vo.setRobotNo(order.getRobotNo());
        vo.setRobotName(order.getRobotNo() == null ? null : robotNames.get(order.getRobotNo()));
        vo.setSigner(order.getSigner());
        vo.setCreateTime(order.getCreateTime());
        vo.setDispatchTime(order.getDispatchTime());
        vo.setCompleteTime(order.getCompleteTime());

        IotLatestVO latest = order.getRobotNo() == null ? null : latestByNo.get(order.getRobotNo());
        // 只给在途单挂实时车况：已签收的单再看「配送中 / 10F 护士站」只会让人以为没送到
        if (latest != null && status <= RobotDispatchStatusEnum.DELIVERING.getCode()) {
            String state = metricText(latest, "state");
            vo.setRobotState(state);
            vo.setRobotStateLabel(stateLabel(state));
            vo.setRobotLocation(metricText(latest, "location"));
            vo.setRobotBattery(metricNumber(latest, "battery"));
        }

        if (RobotDispatchStatusEnum.PENDING_DISPATCH.getCode() == status) {
            vo.setQueuePosition(queuePositionOf(order));
        }
        vo.setWaitNote(waitNoteOf(order, vo.getQueuePosition(), latestByNo));
        vo.setElapsedSec(elapsedSecOf(order));
        // 参考全程只给在途的单算：已结束的单看 totalSec 就够，不用再跑一次聚合
        if (RobotDispatchStatusEnum.DISPATCHED.getCode() == status
                || RobotDispatchStatusEnum.DELIVERING.getCode() == status) {
            vo.setReferenceSec(referenceSecOf(order, referenceSecByRoute));
        }
        vo.setTrace(buildTrace(order, eventsOf(order), robotNames));
        return vo;
    }

    /**
     * 待调度队列里的位次：与 {@code pendingOrderIds} 同一排序口径（优先级降序 + 落单时间升序），
     * 数它前面还有几张就是位次，不把整队捞回内存。
     */
    private Integer queuePositionOf(IotRobotDispatchOrder order) {
        // 优先级列 NOT NULL 有默认值，这里兜一层是防历史行（改表前落的数据）把 null 带进 gt 条件
        Integer priority = order.getPriority() == null ? RobotDispatchPriorityEnum.NORMAL.getCode() : order.getPriority();
        Long ahead = baseMapper.selectCount(new LambdaQueryWrapper<IotRobotDispatchOrder>()
                .eq(IotRobotDispatchOrder::getStatus, RobotDispatchStatusEnum.PENDING_DISPATCH.getCode())
                .and(w -> w.gt(IotRobotDispatchOrder::getPriority, priority)
                        .or(q -> q.eq(IotRobotDispatchOrder::getPriority, priority)
                                .and(r -> r.lt(IotRobotDispatchOrder::getCreateTime, order.getCreateTime())
                                        .or(s -> s.eq(IotRobotDispatchOrder::getCreateTime, order.getCreateTime())
                                                .lt(IotRobotDispatchOrder::getId, order.getId()))))));
        return ahead == null ? 1 : (int) (ahead + 1);
    }

    /**
     * 等待/异常原因：待调度给排队位次 + 车队忙闲，异常/取消给单上的原因。
     * 这两句正是「叫了车之后一片沉默」里最缺的反馈——排队第几、为什么还没接。
     */
    private String waitNoteOf(IotRobotDispatchOrder order, Integer queuePosition,
                              Map<String, IotLatestVO> latestByNo) {
        int status = order.getStatus() == null ? 0 : order.getStatus();
        if (RobotDispatchStatusEnum.PENDING_DISPATCH.getCode() == status) {
            long idle = latestByNo.values().stream()
                    .filter(v -> "IDLE".equals(metricText(v, "state")))
                    .count();
            StringBuilder sb = new StringBuilder();
            if (queuePosition != null) {
                sb.append("排队第 ").append(queuePosition).append(" 位 · ");
            }
            if (idle > 0) {
                sb.append("车队有 ").append(idle).append(" 台空闲，10 秒内自动接单");
            } else {
                sb.append("车队暂无空闲车（执行中/充电/离线），有车空闲后自动接单");
            }
            return sb.toString();
        }
        if (RobotDispatchStatusEnum.ABNORMAL.getCode() == status
                || RobotDispatchStatusEnum.CANCELLED.getCode() == status) {
            return reasonOf(order);
        }
        return null;
    }

    /** 已用时：签收单取行程回执的总时长，其余按落单到现在（或完成时间）现算。 */
    private Integer elapsedSecOf(IotRobotDispatchOrder order) {
        if (order.getTotalSec() != null) {
            return order.getTotalSec();
        }
        if (order.getCreateTime() == null) {
            return null;
        }
        LocalDateTime end = order.getCompleteTime() != null ? order.getCompleteTime() : LocalDateTime.now();
        return (int) Math.max(0L, Duration.between(order.getCreateTime(), end).getSeconds());
    }

    /** 同路线历史平均全程(秒)：样本够才给，样本不足返回 null（前端不展示，不猜 ETA）。 */
    private Integer referenceSecOf(IotRobotDispatchOrder order, Map<String, Integer> cache) {
        if (order.getFromStationId() == null || order.getToStationId() == null) {
            return null;
        }
        String key = order.getFromStationId() + "->" + order.getToStationId();
        if (cache.containsKey(key)) {
            return cache.get(key);
        }
        Integer value = null;
        List<Map<String, Object>> rows = baseMapper.selectMaps(new QueryWrapper<IotRobotDispatchOrder>()
                .select("COUNT(*) AS c", "AVG(total_sec) AS avg_sec")
                .eq("status", RobotDispatchStatusEnum.COMPLETED.getCode())
                .eq("from_station_id", order.getFromStationId())
                .eq("to_station_id", order.getToStationId())
                .isNotNull("total_sec"));
        if (!rows.isEmpty()) {
            Map<String, Object> row = rows.get(0);
            Object count = row.get("c");
            Object avg = row.get("avg_sec");
            if (count instanceof Number c && c.longValue() >= REFERENCE_MIN_SAMPLES && avg instanceof Number a) {
                value = a.intValue();
            }
        }
        cache.put(key, value);
        return value;
    }

    /**
     * 本单的执行事件：按机器人编号 + 落单→完成的时间窗捞候选，再按单号过滤。
     * <p>
     * 单号可能出现在 data_json 里，也可能只在 detail 文本里（装车完成那条的 data_json 是空的），
     * 两处都要认，否则轨迹会缺「装车完成」这一节。
     */
    private List<IotEvent> eventsOf(IotRobotDispatchOrder order) {
        if (!TextUtil.hasText(order.getRobotNo())) {
            return List.of();
        }
        LocalDateTime from = order.getCreateTime() == null
                ? LocalDateTime.now().minusHours(1) : order.getCreateTime().minusMinutes(1);
        LocalDateTime to = order.getCompleteTime() != null
                ? order.getCompleteTime().plusMinutes(2) : LocalDateTime.now().plusMinutes(1);
        List<IotEvent> rows = iotEventMapper.selectList(new LambdaQueryWrapper<IotEvent>()
                .eq(IotEvent::getDeviceNo, order.getRobotNo())
                .in(IotEvent::getEventCode, TRACE_EVENT_CODES)
                .ge(IotEvent::getTs, from)
                .le(IotEvent::getTs, to)
                .orderByAsc(IotEvent::getTs)
                .last("LIMIT 100"));
        String orderNo = order.getOrderNo();
        return rows.stream()
                .filter(e -> (e.getDataJson() != null && e.getDataJson().contains(orderNo))
                        || (e.getDetail() != null && e.getDetail().contains(orderNo)))
                .toList();
    }

    /** 轨迹节点：落单 → 派车 → 机器人执行事件（装车/起送/等梯）→ 签收 / 异常 / 取消。 */
    private List<RobotDispatchTraceVO> buildTrace(IotRobotDispatchOrder order, List<IotEvent> events,
                                                  Map<String, String> robotNames) {
        List<RobotDispatchTraceVO> nodes = new ArrayList<>();
        nodes.add(traceNode("SUBMITTED", "已提交", order.getCreateTime(),
                TextUtil.hasText(order.getRequesterName()) ? "发起人 " + order.getRequesterName() : ""));
        if (order.getDispatchTime() != null) {
            String robotNo = order.getRobotNo();
            String robotName = robotNo == null ? null : robotNames.get(robotNo);
            nodes.add(traceNode("DISPATCHED", "已派车", order.getDispatchTime(),
                    robotNo == null ? "" : (TextUtil.hasText(robotName) ? robotName + "（" + robotNo + "）" : robotNo)));
        }
        for (IotEvent e : events) {
            if (IotEventCodeEnum.TASK_COMPLETE.getCode().equals(e.getEventCode())) {
                // 签收节点统一用单据的 completeTime：事件偶尔晚到，单据时间才是业务口径
                continue;
            }
            // 结束时刻之后的事件是同一台车的下一趟任务（事件窗口向后多捞了 2 分钟），不能挂到这张单上
            if (order.getCompleteTime() != null && e.getTs() != null && e.getTs().isAfter(order.getCompleteTime())) {
                continue;
            }
            nodes.add(traceNode(e.getEventCode(),
                    IotEventCodeEnum.getLabel(e.getEventCode(), e.getEventCode()),
                    e.getTs(), stripOrderNo(e.getDetail(), order.getOrderNo())));
        }
        int status = order.getStatus() == null ? 0 : order.getStatus();
        if (RobotDispatchStatusEnum.COMPLETED.getCode() == status) {
            nodes.add(traceNode("SIGNED", "已签收", order.getCompleteTime(),
                    TextUtil.hasText(order.getSigner()) ? "签收人 " + order.getSigner() : ""));
        } else if (RobotDispatchStatusEnum.ABNORMAL.getCode() == status) {
            nodes.add(traceNode("ABNORMAL", "配送异常", order.getCompleteTime(), reasonOf(order)));
        } else if (RobotDispatchStatusEnum.CANCELLED.getCode() == status) {
            nodes.add(traceNode("CANCELLED", "已取消",
                    order.getCompleteTime() == null ? order.getUpdateTime() : order.getCompleteTime(),
                    reasonOf(order)));
        }
        // 派车时间与机器人首个事件偶有先后错位（MQTT 下发与回执不同源），统一按时间升序重排；
        // 结束节点（签收/异常/取消）永远压在最后，避免出现「已签收之后又在等电梯」
        RobotDispatchTraceVO terminal = null;
        if (!nodes.isEmpty()) {
            String tailCode = nodes.get(nodes.size() - 1).getCode();
            if ("SIGNED".equals(tailCode) || "ABNORMAL".equals(tailCode) || "CANCELLED".equals(tailCode)) {
                terminal = nodes.remove(nodes.size() - 1);
            }
        }
        nodes.sort(Comparator.comparing(RobotDispatchTraceVO::getTs,
                Comparator.nullsLast(Comparator.naturalOrder())));
        if (terminal != null) {
            nodes.add(terminal);
        }
        return nodes;
    }

    private static RobotDispatchTraceVO traceNode(String code, String label, LocalDateTime ts, String note) {
        RobotDispatchTraceVO node = new RobotDispatchTraceVO();
        node.setCode(code);
        node.setLabel(label);
        node.setTs(ts);
        node.setNote(note == null ? "" : note);
        return node;
    }

    /** 机器人事件的 detail 以「任务单 RBxxx：」开头，卡片上已经有单号，去掉前缀只留动作描述。 */
    private static String stripOrderNo(String detail, String orderNo) {
        if (!TextUtil.hasText(detail)) {
            return "";
        }
        String text = detail;
        if (TextUtil.hasText(orderNo)) {
            // 「任务单」与单号之间可能有空格（仿真器两种写法都发过），一并吃掉，别留下「任务单 ：…」
            text = text.replaceAll("任务单\\s*" + Pattern.quote(orderNo), "").replace(orderNo, "");
        }
        text = text.trim();
        if (text.startsWith("：") || text.startsWith(":")) {
            text = text.substring(1).trim();
        }
        return text;
    }

    private static String reasonOf(IotRobotDispatchOrder order) {
        if (TextUtil.hasText(order.getCancelReason())) {
            return order.getCancelReason();
        }
        return TextUtil.hasText(order.getRemark()) ? order.getRemark() : "";
    }

    /**
     * 自动派车选车：先过硬约束（无活跃单、状态可接单、无告警、电量够跑完来回、载重装得下），
     * 再按「取货楼层就近 + 电量余量 + 载重余量」加权打分，取最高分；同分按编号兜底。
     * <p>
     * 电量按「够不够跑完这一趟并回桩」判，而不是卡一个固定百分比：拉一趟上十几层楼、背 14kg 货，
     * 和一楼上下搬 3kg，耗电差着好几倍。充电中的车也不再一票否决——充到离桩线（70%）就进候选，
     * 30%~70% 之间继续补能，避免「充 30% 就派出去、跑两趟又回桩」的抖动。
     * 这一层是平台侧兜底：设备侧（仿真器/厂商 RCS）正常会在离桩线自行转空闲。
     * 所有候选都不满足时单据留在待调度队列，队列任务每 10 秒重试一次，不丢单、不需要人工点。
     */
    private String pickFreeRobot(IotRobotDispatchOrder order) {
        Set<String> busyRobots = baseMapper.selectList(
                        new LambdaQueryWrapper<IotRobotDispatchOrder>()
                                .in(IotRobotDispatchOrder::getStatus,
                                        List.of(RobotDispatchStatusEnum.DISPATCHED.getCode(),
                                                RobotDispatchStatusEnum.DELIVERING.getCode()))
                                .isNotNull(IotRobotDispatchOrder::getRobotNo))
                .stream().map(IotRobotDispatchOrder::getRobotNo).collect(Collectors.toSet());

        List<IotDeviceVO> roster = iotDeviceService.listSharedFleet("robot");

        // 选车在定时线程里也要跑，遥测必须走不收口的共享车队口径，否则拿不到车队状态、永远无候选
        Map<String, IotLatestVO> latestByNo = iotTelemetryService.latestShared("robot").stream()
                .collect(Collectors.toMap(IotLatestVO::getDeviceNo, v -> v, (a, b) -> a));

        int fromFloor = fromFloorOf(order);
        double needKg = order.getLoadKg() == null ? 0d : order.getLoadKg();
        int needPct = tripCostPct(order, fromFloor);

        List<Candidate> candidates = new ArrayList<>();
        Map<String, Integer> rejectReasons = new HashMap<>();
        int chargingCount = 0;
        double maxChargingBattery = -1d;

        for (IotDeviceVO robot : roster) {
            String no = robot.getDeviceNo();
            if (busyRobots.contains(no)) {
                rejectReasons.merge("执行中", 1, Integer::sum);
                continue;
            }
            IotLatestVO latest = latestByNo.get(no);
            String state = latest == null ? null : metricText(latest, "state");
            Double battery = latest == null ? null : metricNumber(latest, "battery");
            Double onboardKg = latest == null ? null : metricNumber(latest, "loadKg");
            String location = latest == null ? null : metricText(latest, "location");
            Integer alarm = latest == null ? null : latest.getAlarmLevel();

            // 充电中的车单独走电量判定：到离桩线才进候选，没到线继续补能，不当成"没车"报给用户
            boolean charging = "CHARGING".equals(state);
            if (state != null && !charging && !DISPATCHABLE_STATES.contains(state)) {
                rejectReasons.merge(rejectStateReason(state), 1, Integer::sum);
                continue;
            }
            if (alarm != null && alarm >= 2) {
                rejectReasons.merge("告警", 1, Integer::sum);
                continue;
            }
            if (charging) {
                chargingCount++;
                if (battery != null) {
                    maxChargingBattery = Math.max(maxChargingBattery, battery);
                }
            }
            if (battery != null) {
                if (battery < MIN_DISPATCH_BATTERY) {
                    rejectReasons.merge("低电回桩", 1, Integer::sum);
                    continue;
                }
                if (charging && battery < RobotDispatchConst.CHARGE_RELEASE_BATTERY) {
                    rejectReasons.merge("充电中(未达离桩线)", 1, Integer::sum);
                    continue;
                }
                // 接得住这一单的前提是跑完回来还剩得下余量，否则半路没电比不派更麻烦
                if (battery - needPct < RobotDispatchConst.RETURN_RESERVE_BATTERY) {
                    rejectReasons.merge("电量不够跑完回桩", 1, Integer::sum);
                    continue;
                }
            }
            double freeKg = RobotDispatchConst.NOMINAL_PAYLOAD_KG - (onboardKg == null ? 0d : onboardKg);
            if (freeKg < needKg) {
                rejectReasons.merge("超载", 1, Integer::sum);
                continue;
            }
            candidates.add(new Candidate(robot,
                    dispatchScore(fromFloor, floorOf(location), battery, freeKg, needKg, charging)));
        }

        if (candidates.isEmpty()) {
            throw new BusinessException(400, noCandidateMessage(rejectReasons, chargingCount, maxChargingBattery));
        }

        candidates.sort(Comparator.comparingDouble(Candidate::score).reversed()
                .thenComparing(c -> c.robot().getDeviceNo()));
        return candidates.get(0).robot().getDeviceNo();
    }

    /** 候选车：台账 + 调度评分。 */
    private record Candidate(IotDeviceVO robot, double score) {
    }

    /**
     * 调度评分（满分 100）：就近 40 + 电量 40 + 载重余量 20。
     * 楼层或电量取不到时给中性分，不因缺一次遥测就把车淘汰；载重余量按本单重量折算。
     * 在桩兜底的车扣 12 分：有真空闲车时优先派空闲车，充电车只在车队吃紧时补位。
     */
    private double dispatchScore(int fromFloor, int robotFloor, Double battery, double freeKg,
                                 double needKg, boolean charging) {
        double score;
        if (fromFloor != Integer.MIN_VALUE && robotFloor != Integer.MIN_VALUE) {
            int diff = Math.abs(fromFloor - robotFloor);
            score = diff == 0 ? 40 : diff == 1 ? 28 : diff <= 3 ? 16 : 8;
        } else {
            score = 20;
        }
        score += battery == null ? 20 : battery / 100d * 40d;
        double capacityRatio = needKg <= 0 ? 1d : Math.max(0d, Math.min(1d, freeKg / needKg));
        score += capacityRatio * 20d;
        return charging ? score - 12d : score;
    }

    /**
     * 本趟预估耗电(%)：基准 4 个点，每跨一层楼加 0.4，每公斤载重加 0.1，上限 12。
     * 粗估而非精算：估过头会把正常车全拦下，所以宁松勿紧；真机跑一段时间后，
     * 用 TASK_COMPLETE 回执里的 odometerM 与起止电量差回归真实系数即可替换这几个常量。
     */
    private int tripCostPct(IotRobotDispatchOrder order, int fromFloor) {
        double pct = RobotDispatchConst.TRIP_BASE_COST_PCT;
        Integer toFloor = order.getToFloor();
        if (toFloor != null && fromFloor != Integer.MIN_VALUE) {
            pct += Math.abs(toFloor - fromFloor) * RobotDispatchConst.TRIP_COST_PCT_PER_FLOOR;
        }
        double loadKg = order.getLoadKg() == null ? 0d : order.getLoadKg();
        pct += loadKg * RobotDispatchConst.TRIP_COST_PCT_PER_KG;
        return (int) Math.min(RobotDispatchConst.TRIP_MAX_ESTIMATE_PCT, Math.max(2d, Math.round(pct)));
    }

    /**
     * 无可派车时的提示：除了各部原因台数，再给出「最快一台还差多久可派」。
     * 值班看到 ETA 就不会干等，也不会以为调度坏了——这条正是替代原来「都在充电，不能派单」的文案。
     */
    private String noCandidateMessage(Map<String, Integer> reasons, int chargingCount, double maxChargingBattery) {
        StringBuilder sb = new StringBuilder("当前没有可派机器人：").append(summarize(reasons));
        if (chargingCount > 0 && maxChargingBattery >= 0) {
            double gap = RobotDispatchConst.CHARGE_RELEASE_BATTERY - maxChargingBattery;
            if (gap <= 0) {
                sb.append("；充电中 ").append(chargingCount).append(" 台最高 ")
                        .append((int) maxChargingBattery).append("%，已达离桩线，下一轮补派即会接单");
            } else {
                int eta = Math.max(1, (int) Math.ceil(gap / RobotDispatchConst.CHARGE_PCT_PER_MINUTE));
                sb.append("；充电中 ").append(chargingCount).append(" 台最高 ")
                        .append((int) maxChargingBattery).append("%，约 ").append(eta).append(" 分钟后可派");
            }
        }
        sb.append("；任务单留在待调度队列，每 10 秒自动补派一次");
        return sb.toString();
    }

    /**
     * 取货楼层：有站点ID就直接读站点 floor_no（站点是唯一事实），
     * 存量单据没有站点ID时才退回从文本抠楼层。
     */
    private int fromFloorOf(IotRobotDispatchOrder order) {
        if (order.getFromStationId() != null) {
            RobotStation station = stationService.findById(order.getFromStationId());
            if (station != null && station.getFloorNo() != null) {
                return station.getFloorNo();
            }
        }
        return floorOf(order.getFromStation());
    }

    /** 从站点/位置文本解析楼层：B1 → -1，2F → 2，12F → 12；解析不出返回 MIN_VALUE。 */
    private static int floorOf(String station) {
        if (!TextUtil.hasText(station)) {
            return Integer.MIN_VALUE;
        }
        Matcher m = FLOOR_PATTERN.matcher(station.trim());
        if (!m.find()) {
            return Integer.MIN_VALUE;
        }
        int n = Integer.parseInt(m.group(2));
        return "B".equals(m.group(1)) ? -n : n;
    }

    private static String rejectStateReason(String state) {
        return switch (state) {
            case "PAUSED" -> "已暂停";
            case "RETURNING" -> "返程中";
            case "ALARM" -> "告警";
            case "LOADING", "DELIVERING", "WAITING_ELEVATOR", "SIGNING" -> "执行中";
            default -> "忙碌";
        };
    }

    private static String summarize(Map<String, Integer> reasons) {
        if (reasons.isEmpty()) {
            return "车队暂不可用";
        }
        return reasons.entrySet().stream()
                .map(e -> e.getValue() + " 台" + e.getKey())
                .collect(Collectors.joining("、"));
    }

    /**
     * 锁住车号对应的机器人台账行（FOR UPDATE），同时校验存在与启用。
     * <p>
     * 必须在本方法所属事务内调用：行锁到事务提交才释放，用来把"同车并发派单"串行化。
     */
    private IotDevice lockRobot(String robotNo) {
        if (!TextUtil.hasText(robotNo)) {
            throw new BusinessException(400, "未指定机器人");
        }
        IotDevice robot = iotDeviceMapper.selectRobotForUpdate(robotNo);
        if (robot == null || !Objects.equals(robot.getEnabled(), 1)) {
            throw new BusinessException(400, "机器人不存在或已停用：" + robotNo);
        }
        return robot;
    }

    /**
     * 锁车之后复核在途单：并发派车时前一张单可能刚提交（DISPATCHED/DELIVERING），
     * 此时本单必须放弃，换车或留在队列，不能把同一台车派两次。
     */
    private void assertRobotIdle(String robotNo) {
        long active = baseMapper.selectCount(new LambdaQueryWrapper<IotRobotDispatchOrder>()
                .eq(IotRobotDispatchOrder::getRobotNo, robotNo)
                .in(IotRobotDispatchOrder::getStatus,
                        List.of(RobotDispatchStatusEnum.DISPATCHED.getCode(),
                                RobotDispatchStatusEnum.DELIVERING.getCode())));
        if (active > 0) {
            throw new BusinessException(400, "机器人已被其他任务占用：" + robotNo + "；任务单留在待调度队列");
        }
    }

    private ObjectNode buildPayload(IotRobotDispatchOrder order) {
        ObjectNode p = json.createObjectNode();
        p.put("orderNo", order.getOrderNo());
        p.put("sourceType", order.getSourceType());
        p.put("sourceDeptName", order.getSourceDeptName());
        p.put("goodsType", order.getGoodsType());
        p.put("goodsName", order.getGoodsName());
        p.put("fromStation", order.getFromStation());
        p.put("toFloor", order.getToFloor());
        p.put("toStation", order.getToStation());
        p.put("priority", order.getPriority());
        p.put("boxCount", order.getBoxCount());
        p.put("loadKg", order.getLoadKg());
        // 真机认厂商停靠点码（RCS 地图 point），不认站点名：站点维护里对过码就下发，车辆据此精确定位停靠
        RobotStation from = stationService.findById(order.getFromStationId());
        if (from != null && TextUtil.hasText(from.getDockCode())) {
            p.put("fromDockCode", from.getDockCode());
        }
        RobotStation to = stationService.findById(order.getToStationId());
        if (to != null && TextUtil.hasText(to.getDockCode())) {
            p.put("toDockCode", to.getDockCode());
        }
        if (TextUtil.hasText(order.getRequesterName())) {
            p.put("requesterName", order.getRequesterName());
        }
        return p;
    }

    private Map<String, String> robotNameMap() {
        return iotDeviceService.listSharedFleet("robot").stream()
                .collect(Collectors.toMap(IotDeviceVO::getDeviceNo, IotDeviceVO::getDeviceName, (a, b) -> a));
    }

    private RobotDispatchOrderVO toVo(IotRobotDispatchOrder order, Map<String, String> robotNames) {
        RobotDispatchOrderVO vo = new RobotDispatchOrderVO();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setSourceType(order.getSourceType());
        vo.setSourceTypeLabel(RobotDispatchSourceEnum.getLabel(order.getSourceType()));
        vo.setSourceDeptName(order.getSourceDeptName());
        vo.setApplyStationId(order.getApplyStationId());
        vo.setRequesterId(order.getRequesterId());
        vo.setRequesterName(order.getRequesterName());
        vo.setGoodsType(order.getGoodsType());
        vo.setGoodsName(order.getGoodsName());
        vo.setFromStation(order.getFromStation());
        vo.setFromStationId(order.getFromStationId());
        vo.setToFloor(order.getToFloor());
        vo.setToStation(order.getToStation());
        vo.setToStationId(order.getToStationId());
        vo.setPriority(order.getPriority());
        vo.setPriorityLabel(RobotDispatchPriorityEnum.getLabel(order.getPriority()));
        vo.setBoxCount(order.getBoxCount());
        vo.setLoadKg(order.getLoadKg());
        vo.setStatus(order.getStatus());
        vo.setStatusLabel(RobotDispatchStatusEnum.getLabelOrUnknown(order.getStatus()));
        vo.setRobotNo(order.getRobotNo());
        vo.setRobotName(order.getRobotNo() == null ? null : robotNames.get(order.getRobotNo()));
        vo.setSigner(order.getSigner());
        vo.setDispatchBy(order.getDispatchBy());
        vo.setDispatchTime(order.getDispatchTime());
        vo.setCompleteTime(order.getCompleteTime());
        vo.setTotalSec(order.getTotalSec());
        vo.setElevatorSec(order.getElevatorSec());
        vo.setQueueSec(order.getQueueSec());
        vo.setRideSec(order.getRideSec());
        vo.setOdometerM(order.getOdometerM());
        vo.setCancelReason(order.getCancelReason());
        vo.setRemark(order.getRemark());
        vo.setCreateTime(order.getCreateTime());
        return vo;
    }

    private IotRobotDispatchOrder requireOrder(Long id) {
        IotRobotDispatchOrder order = baseMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(400, "任务单不存在：" + id);
        }
        return order;
    }

    private CurrentUser requireUser() {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null) {
            throw new BusinessException(401, "未获取到登录用户");
        }
        return user;
    }

    private String nextOrderNo() {
        long seq = redisSequenceService.next("ROBOT_DISPATCH");
        return "RB" + LocalDate.now().format(DAY) + String.format("%05d", seq % 100000);
    }

    /** 载重留一位小数：3.6kg × 3 箱 = 10.8kg，不出现 10.799999 这种浮点尾巴。 */
    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private static String stateLabel(String state) {
        if (state == null) {
            return "离线";
        }
        return switch (state) {
            case "IDLE" -> "空闲";
            case "DELIVERING", "LOADING", "SIGNING", "WAITING_ELEVATOR", "RETURNING" -> "配送中";
            case "CHARGING" -> "充电中";
            case "PAUSED" -> "已暂停";
            case "ALARM" -> "告警";
            default -> state;
        };
    }

    private static Double metricNumber(IotLatestVO latest, String key) {
        IotMetricVO m = latest.getMetrics() == null ? null
                : latest.getMetrics().stream().filter(x -> key.equals(x.getKey())).findFirst().orElse(null);
        return m == null ? null : m.getNumeric();
    }

    private static String metricText(IotLatestVO latest, String key) {
        IotMetricVO m = latest.getMetrics() == null ? null
                : latest.getMetrics().stream().filter(x -> key.equals(x.getKey())).findFirst().orElse(null);
        return m == null ? null : m.getValue();
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node == null ? null : node.path(field);
        return v == null || v.isMissingNode() || v.isNull() ? null : v.asText();
    }

    private static Integer intOf(JsonNode node, String field) {
        JsonNode v = node == null ? null : node.path(field);
        return v == null || v.isMissingNode() || v.isNull() ? null : v.asInt();
    }

    private static Double doubleOf(JsonNode node, String field) {
        JsonNode v = node == null ? null : node.path(field);
        return v == null || v.isMissingNode() || v.isNull() ? null : v.asDouble();
    }
}
