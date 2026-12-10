package com.his.iot.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.IotEventCodeEnum;
import com.his.common.enums.IotEventHandleStatusEnum;
import com.his.common.enums.IotEventLevelEnum;
import com.his.common.exception.BusinessException;
import com.his.common.utils.UserUtils;
import com.his.iot.dto.IotEventHandleDTO;
import com.his.iot.dto.IotEventPageQueryDTO;
import com.his.iot.entity.IotDevice;
import com.his.iot.entity.IotDeviceBind;
import com.his.iot.entity.IotEvent;
import com.his.iot.mapper.IotDeviceMapper;
import com.his.iot.mapper.IotEventMapper;
import com.his.iot.service.IotDeviceBindService;
import com.his.iot.service.IotEventService;
import com.his.iot.service.RobotDispatchService;
import com.his.iot.support.DeviceTypeSchema;
import com.his.iot.support.IotAlarmConst;
import com.his.iot.support.IotAlarmRecovery;
import com.his.iot.support.IotAlarmScope;
import com.his.iot.support.IotAlarmPushService;
import com.his.iot.vo.IotEventVO;
import com.his.spi.service.CssdBatchLockService;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.InpatientFacadeService;
import com.his.spi.vo.WardVO;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 设备事件落库与处理。
 * <p>
 * 幂等靠表上的 (device_no, seq, ts) 唯一键：设备 QoS1 重发、HIS 重连补发都会命中同一键，
 * 这里吃 {@link DuplicateKeyException} 当成功，不写业务判断（并发下判重必漏）。
 */
@Service
@RequiredArgsConstructor
public class IotEventServiceImpl extends ServiceImpl<IotEventMapper, IotEvent> implements IotEventService {

    private static final Logger log = LoggerFactory.getLogger(IotEventServiceImpl.class);
    /** detail 列宽 varchar(500)，长文本先截断，别让一条告警把整批写库拖失败 */
    private static final int DETAIL_MAX = 500;
    private static final int REMARK_MAX = 500;
    /** 推给前端的展示时间：SSE 帧走 JSON，LocalDateTime 序列化成 ISO 反而要在页面再格式化 */
    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final IotAlarmPushService alarmPushService;
    private final IotDeviceBindService deviceBindService;
    private final IotDeviceMapper deviceMapper;
    private final DeptScopeService deptScopeService;
    private final RobotDispatchService robotDispatchService;
    private final InpatientFacadeService inpatientFacadeService;
    private final CssdBatchLockService cssdBatchLockService;
    private final ObjectMapper json = new ObjectMapper();

    @Override
    public void saveDeviceEvent(String deviceNo, String deviceType, String eventCode, Integer level, String detail,
                                String dataJson, Long seq, LocalDateTime ts) {
        if (deviceNo == null || eventCode == null || eventCode.isBlank()) {
            return;
        }
        // 设备挂在患者身上的才有使用科室（按此科室推给护士站）；没绑患者时回落到设备档案归属科室，
        // 否则资产信标、离院设备的事件 dept_id 恒为 null，按科室过滤的告警列表整类丢失
        IotDeviceBind bind = deviceBindService.findActiveBind(deviceNo);
        Long deptId = bind == null ? null : bind.getDeptId();
        IotDevice archive = null;
        // 绑定缺床位时也要读档案：输液泵常按「固定安装位置」登记（消化内科 04床 / 护士站），
        // 没绑患者就没有床号，档案位置是唯一的定位线索
        if (deptId == null || (bind != null && bind.getBedNo() == null)) {
            archive = archiveDevice(deviceNo);
            if (deptId == null) {
                deptId = archive == null ? null : archive.getDeptId();
            }
        }
        IotEvent event = new IotEvent();
        event.setDeviceNo(deviceNo);
        event.setDeviceType(deviceType == null ? "" : deviceType);
        event.setDeptId(deptId);
        fillLocationSnapshot(event, bind, archive);
        event.setEventCode(eventCode);
        event.setLevel(level == null ? IotEventLevelEnum.INFO.getCode() : level);
        event.setDetail(truncate(detail == null ? IotEventCodeEnum.getLabel(eventCode, eventCode) : detail, DETAIL_MAX));
        event.setDataJson(dataJson);
        event.setSeq(seq == null ? 0L : seq);
        event.setTs(ts == null ? LocalDateTime.now() : ts);
        // 只有「警告/严重」才是待办：开门、回床、换瓶、任务完成这些提示级流水如果也落成未处理，
        // 事件中心永远清不掉（dev 库曾积到 4.6 万条），活跃告警聚合也要多扫这几万行（见增量 SQL 480）。
        if (event.getLevel() >= IotEventLevelEnum.WARNING.getCode()) {
            event.setHandledFlag(IotEventHandleStatusEnum.PENDING.getCode());
        } else {
            event.setHandledFlag(IotEventHandleStatusEnum.HANDLED.getCode());
            event.setHandleBy("system:infoFlow");
            event.setHandleTime(event.getTs());
            event.setHandleRemark("提示级流水，无需人工处理");
        }
        event.setCreateTime(LocalDateTime.now());
        try {
            save(event);
        } catch (DuplicateKeyException e) {
            // QoS1 重发：同一个 (device_no, seq, ts) 已经落过库，也不再重复推送一帧，否则大屏会响两遍
            log.debug("设备事件重复报文已忽略：{} {} {}", deviceNo, eventCode, event.getTs());
            return;
        }
        pushAlarm(event);
        closeAlarmsOnRecovery(event);
        syncDispatchOrder(event, dataJson);
        lockCssdBatch(event);
        closeBagTasksOnBagReplaced(event);
    }

    /**
     * 设备上报恢复事件 → 自动销掉配对的未处理告警（配对见 {@link IotAlarmRecovery}）。
     * <p>
     * 与「人工处理」「超时兜底」并列的第三条闭环路径：设备自己证明故障消失了，就不该再挂在待办里。
     * 销警失败不影响事件落库（MQTT 订阅线程），只记日志。
     */
    private void closeAlarmsOnRecovery(IotEvent event) {
        List<String> alarmCodes = IotAlarmRecovery.alarmCodesOf(event.getEventCode());
        if (alarmCodes == null || alarmCodes.isEmpty()) {
            return;
        }
        try {
            int closed = baseMapper.update(null, Wrappers.<IotEvent>lambdaUpdate()
                    .eq(IotEvent::getDeviceNo, event.getDeviceNo())
                    .in(IotEvent::getEventCode, alarmCodes)
                    .eq(IotEvent::getHandledFlag, IotEventHandleStatusEnum.PENDING.getCode())
                    .set(IotEvent::getHandledFlag, IotEventHandleStatusEnum.HANDLED.getCode())
                    .set(IotEvent::getHandleBy, "系统（设备恢复）")
                    .set(IotEvent::getHandleTime, LocalDateTime.now())
                    .set(IotEvent::getHandleRemark,
                            "设备上报恢复：" + IotEventCodeEnum.getLabel(event.getEventCode(), event.getEventCode())));
            if (closed > 0) {
                log.info("设备 {} 上报恢复 {}，自动销警 {} 条", event.getDeviceNo(), event.getEventCode(), closed);
            }
        } catch (Exception e) {
            log.warn("恢复事件自动销警失败 deviceNo={}：{}", event.getDeviceNo(), e.getMessage());
        }
    }

    /**
     * 设备回执「已换瓶」→ 自动销掉这台泵还挂着的换瓶告警。
     * <p>
     * 床旁真实发生的动作只有两种：护士换了瓶按了泵面板，或者 HIS 下发指令后泵自己恢复。
     * 两种都会发 BAG_REPLACED，说明药已经续上，待办再挂着就是在催一件已经做完的事。
     * 销警失败不影响事件落库（MQTT 订阅线程），只记日志。
     */
    private void closeBagTasksOnBagReplaced(IotEvent event) {
        if (!"infusion".equals(event.getDeviceType())
                || !IotEventCodeEnum.BAG_REPLACED.getCode().equals(event.getEventCode())) {
            return;
        }
        try {
            int closed = baseMapper.update(null, Wrappers.<IotEvent>lambdaUpdate()
                    .eq(IotEvent::getDeviceNo, event.getDeviceNo())
                    .in(IotEvent::getEventCode,
                            IotEventCodeEnum.NEAR_EMPTY.getCode(),
                            IotEventCodeEnum.INFUSION_DONE.getCode())
                    .eq(IotEvent::getHandledFlag, IotEventHandleStatusEnum.PENDING.getCode())
                    .set(IotEvent::getHandledFlag, IotEventHandleStatusEnum.HANDLED.getCode())
                    .set(IotEvent::getHandleBy, "系统（设备回执）")
                    .set(IotEvent::getHandleTime, LocalDateTime.now())
                    .set(IotEvent::getHandleRemark, "输液泵回执已换瓶，自动销警"));
            if (closed > 0) {
                log.info("输液泵 {} 回执已换瓶，自动销警 {} 条", event.getDeviceNo(), closed);
            }
        } catch (Exception e) {
            log.warn("换瓶回执自动销警失败 deviceNo={}：{}", event.getDeviceNo(), e.getMessage());
        }
    }

    /**
     * 灭菌器报生物监测阳性 / 程序失败 → 整锅器械包退回清洗。
     * <p>
     * 设备本身不知道这一锅装的是哪些包（真实灭菌器靠扫码录入锅次），所以按「设备编号 = 灭菌锅次」对账：
     * 器械灭菌节点填的 sterilizerNo 就是设备号（STER-01），时间窗 48h。
     * 锁定失败不影响事件落库与告警推送，只记日志——不能让器械侧异常把物联网事件线程拖死。
     */
    private void lockCssdBatch(IotEvent event) {
        if (!"sterilizer".equals(event.getDeviceType())) {
            return;
        }
        String code = event.getEventCode();
        if (!IotEventCodeEnum.BI_POSITIVE.getCode().equals(code)
                && !IotEventCodeEnum.STERILIZE_FAILED.getCode().equals(code)) {
            return;
        }
        try {
            int locked = cssdBatchLockService.lockBySterilizer(event.getDeviceNo(), code, event.getDetail());
            if (locked > 0) {
                log.warn("灭菌器 {} 报 {}，已退回清洗 {} 个器械包", event.getDeviceNo(), code, locked);
            }
        } catch (Exception e) {
            log.warn("器械批次锁定失败 deviceNo={} eventCode={}：{}", event.getDeviceNo(), code, e.getMessage());
        }
    }

    /**
     * 机器人执行事件回写配送任务单：TASK_START 推到配送中，TASK_COMPLETE 回填签收人与行程回执。
     * 事件报文解析失败不影响事件落库本身，只记日志。
     */
    private void syncDispatchOrder(IotEvent event, String dataJson) {
        if (!"robot".equals(event.getDeviceType()) || dataJson == null || dataJson.isBlank()) {
            return;
        }
        try {
            JsonNode data = json.readTree(dataJson);
            String orderNo = data.path("orderNo").asText(null);
            robotDispatchService.syncFromEvent(event.getEventCode(), orderNo, data,
                    event.getDeviceNo(), event.getTs());
        } catch (Exception e) {
            log.warn("配送任务单状态回写失败 deviceNo={} eventCode={}：{}",
                    event.getDeviceNo(), event.getEventCode(), e.getMessage());
        }
    }

    /**
     * 设备档案：事件没有在用绑定时用它兜底科室。
     * 档案查不到（设备已停用/报废）返回 null，事件照样落库，只是不按科室推送。
     */
    private IotDevice archiveDevice(String deviceNo) {
        try {
            return deviceMapper.selectOne(Wrappers.<IotDevice>lambdaQuery()
                    .eq(IotDevice::getDeviceNo, deviceNo)
                    .eq(IotDevice::getEnabled, 1)
                    .last("LIMIT 1"));
        } catch (Exception e) {
            log.warn("设备档案科室回填失败 deviceNo={}：{}", deviceNo, e.getMessage());
            return null;
        }
    }

    /**
     * 告警定位快照（科室 / 病区 / 床号）：绑定挂在患者身上时，病区与床号取在用绑定，
     * 科室名/病区名经住院域病区端口现取；未绑患者的设备回落档案归属科室名，病区与床号留空。
     * 取名失败不影响事件落库（MQTT 订阅线程），定位列留空由前端兜底「—」。
     */
    private void fillLocationSnapshot(IotEvent event, IotDeviceBind bind, IotDevice archive) {
        if (bind != null) {
            event.setWardId(bind.getWardId());
            event.setBedNo(bind.getBedNo());
            if (bind.getWardId() != null) {
                try {
                    WardVO ward = inpatientFacadeService.getWard(bind.getWardId());
                    if (ward != null) {
                        event.setWardName(ward.getWardName());
                        event.setDeptName(ward.getDeptName());
                    }
                } catch (Exception e) {
                    log.warn("病区定位名称回填失败 deviceNo={} wardId={}：{}",
                            event.getDeviceNo(), bind.getWardId(), e.getMessage());
                }
            }
        }
        if (archive != null) {
            // 档案位置（「消化内科 04床」/「心血管内科护士站」）：没绑患者的泵靠它定位，
            // 有床号时前端优先床位、不再重复显示，无床号时用它兜底
            event.setLocation(archive.getLocation());
            if (event.getDeptName() == null) {
                event.setDeptName(archive.getDeptName());
            }
        }
    }

    /**
     * 告警推送：分两条链路，各推各的。
     * <ul>
     *   <li>使用科室（绑定科室优先，其次档案归属）：护士站要知道「我这台泵出事了」；</li>
     *   <li>设备科总台（级别≥警告）：设备资产是设备科的责任范围，无论有没有绑患者都要收到。</li>
     * </ul>
     * 早期实现只在有患者绑定时才推，结果设备科登录后只能收到输液泵告警，资产出区/离线/弱信号全静默。
     * <p>推送失败不能影响落库（MQTT 订阅线程还在跑），只记日志。
     */
    private void pushAlarm(IotEvent event) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("type", "iot-alarm");
            payload.put("eventId", event.getId());
            payload.put("deviceNo", event.getDeviceNo());
            payload.put("deviceType", event.getDeviceType());
            DeviceTypeSchema.Schema schema = DeviceTypeSchema.of(event.getDeviceType());
            payload.put("deviceTypeLabel", schema == null ? event.getDeviceType() : schema.label());
            payload.put("eventCode", event.getEventCode());
            payload.put("eventCodeText", IotEventCodeEnum.getLabel(event.getEventCode(), event.getEventCode()));
            payload.put("level", event.getLevel());
            payload.put("levelText", IotEventLevelEnum.getLabel(event.getLevel()));
            payload.put("detail", event.getDetail());
            payload.put("wardId", event.getWardId());
            payload.put("bedNo", event.getBedNo());
            payload.put("deptName", event.getDeptName());
            payload.put("wardName", event.getWardName());
            payload.put("locationText", event.getLocation());
            payload.put("deptId", event.getDeptId());
            payload.put("ts", event.getTs() == null ? null : TS_FORMAT.format(event.getTs()));
            if (event.getDeptId() != null) {
                alarmPushService.pushAlarm(event.getDeptId(), payload);
            }
            // 级别≥警告、且属设备/资产故障才进设备科总台：
            // 提示级的「已换瓶 / 已回区」属作业流水，患者离床/体征恢复属护理事件，都不该占设备科的通知位
            if (event.getLevel() != null && event.getLevel() >= IotEventLevelEnum.WARNING.getCode()
                    && IotAlarmScope.isDeviceFault(event.getEventCode())) {
                alarmPushService.pushDeviceDept(payload);
            }
        } catch (Exception e) {
            log.warn("设备告警推送失败 deviceNo={} eventCode={}", event.getDeviceNo(), event.getEventCode(), e);
        }
    }

    @Override
    public SseEmitter subscribeAlarm(Long deptId) {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null) {
            throw new BusinessException(401, "未获取到登录用户，不能订阅设备告警");
        }
        // 数据权限执行点：传了科室就校验（越权直接抛），没传落到当前岗位科室
        Long target = deptScopeService.resolveDeptId(deptId);
        if (target == null) {
            target = user.getDeptId();
        }
        if (target == null) {
            throw new BusinessException(400, "未指定科室，且当前岗位没有科室归属");
        }
        // 子树聚合：订阅父科室时挂到自身 + 后代科室；受限角色再与授权集合交一次，不挂未授权后代
        Set<Long> scope = new HashSet<>(deptScopeService.descendantDeptIds(target));
        if (deptScopeService.isScoped()) {
            Set<Long> allowed = deptScopeService.allowedDeptIds();
            if (allowed != null) {
                scope.retainAll(allowed);
            }
        }
        // 设备科岗位额外挂「设备总台」：全院设备的出区、离线、弱信号都要进设备科的通知位，
        // 这些设备大多没有患者绑定，按使用科室推送永远到不了设备科
        boolean deviceDept = IotAlarmConst.DEVICE_DEPT_ROLE_CODE.equals(user.getCurrentRole())
                || (user.getCurrentRole() == null && user.getRoles() != null
                && user.getRoles().contains(IotAlarmConst.DEVICE_DEPT_ROLE_CODE));
        if (deviceDept) {
            scope.add(IotAlarmConst.DEVICE_DEPT_BROADCAST_KEY);
        }
        if (scope.isEmpty()) {
            throw new BusinessException(400, "当前科室子树内无可订阅的科室");
        }
        return alarmPushService.register(scope);
    }

    @Override
    public IPage<IotEventVO> listPage(IotEventPageQueryDTO query) {
        Page<IotEvent> page = new Page<>(query.getPageNum(), query.getPageSize());
        // 选中父科室时按子树聚合：先过授权门禁，再展开「自身 + 后代」，受限角色与授权集合交一次；
        // 不传科室时受限角色直接落授权集合，不能退化成不加科室条件=全院
        Set<Long> deptIds;
        if (query.getDeptId() != null) {
            Long target = deptScopeService.resolveDeptId(query.getDeptId());
            if (target == null) {
                throw new BusinessException(400, "未指定科室，且当前岗位没有科室归属");
            }
            deptIds = new HashSet<>(deptScopeService.descendantDeptIds(target));
            if (deptScopeService.isScoped()) {
                Set<Long> allowed = deptScopeService.allowedDeptIds();
                if (allowed != null) {
                    deptIds.retainAll(allowed);
                }
            }
        } else if (deptScopeService.isScoped()) {
            deptIds = new HashSet<>(deptScopeService.allowedDeptIds());
        } else {
            deptIds = null;
        }
        boolean hasScope = deptIds != null && !deptIds.isEmpty();
        page(page, Wrappers.<IotEvent>lambdaQuery()
                .eq(query.getDeviceType() != null && !query.getDeviceType().isBlank(),
                        IotEvent::getDeviceType, query.getDeviceType())
                .eq(query.getDeviceNo() != null && !query.getDeviceNo().isBlank(),
                        IotEvent::getDeviceNo, query.getDeviceNo())
                .in(hasScope, IotEvent::getDeptId, deptIds)
                // 传了科室但授权子树为空：强制空结果，不能退化成不加科室条件=全院
                .eq(!hasScope && query.getDeptId() != null, IotEvent::getDeptId, -1L)
                .eq(query.getHandledFlag() != null, IotEvent::getHandledFlag, query.getHandledFlag())
                .ge(query.getMinLevel() != null, IotEvent::getLevel, query.getMinLevel())
                .ge(query.getStartTime() != null, IotEvent::getTs, query.getStartTime())
                .le(query.getEndTime() != null, IotEvent::getTs, query.getEndTime())
                .orderByDesc(IotEvent::getTs));

        List<IotEventVO> records = page.getRecords().stream().map(this::toVO).toList();
        Page<IotEventVO> voPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        voPage.setRecords(records);
        return voPage;
    }

    @Override
    public void handle(IotEventHandleDTO dto) {
        CurrentUser operator = UserUtils.getCurrentUser();
        if (operator == null) {
            throw new BusinessException(401, "未获取到登录用户，不能处理告警");
        }
        IotEvent event = getById(dto.getId());
        if (event == null) {
            throw new BusinessException(400, "事件不存在或已处理，不能重复处理");
        }
        // 数据权限门禁：非授权科室的告警不能在本岗位闭环
        deptScopeService.assertDeptAccessible(event.getDeptId());
        // 条件更新：两个护士同时点「已处理」时，第二次受影响行数为 0。
        // 原来先 select 再判状态再 update，并发下两边都能改，状态还能被改写一遍
        boolean updated = update(Wrappers.<IotEvent>lambdaUpdate()
                .eq(IotEvent::getId, dto.getId())
                .eq(IotEvent::getHandledFlag, IotEventHandleStatusEnum.PENDING.getCode())
                .set(IotEvent::getHandledFlag, dto.getHandledFlag())
                .set(IotEvent::getHandleById, operator.getEmployeeId())
                .set(IotEvent::getHandleBy, operator.getRealName())
                .set(IotEvent::getHandleTime, LocalDateTime.now())
                .set(IotEvent::getHandleRemark, truncate(dto.getRemark(), REMARK_MAX)));
        if (!updated) {
            throw new BusinessException(400, "事件不存在或已处理，不能重复处理");
        }
    }

    /**
     * 心跳巡检判定设备「又活了」时调用：销掉该设备的离线/弱信号/位置未知告警。
     * <p>
     * 没有走 {@code handle()}：那条路要登录态（人工处理），这里是后台线程，操作人写系统标识。
     * 只动 {@code handled_flag=0} 的行，历史已处理的告警不受影响。
     */
    @Override
    public int resolveRecoveredAlarms(String deviceNo) {
        if (deviceNo == null || deviceNo.isBlank()) {
            return 0;
        }
        try {
            return baseMapper.update(null, Wrappers.<IotEvent>lambdaUpdate()
                    .eq(IotEvent::getDeviceNo, deviceNo)
                    .in(IotEvent::getEventCode, IotAlarmRecovery.heartbeatAlarms())
                    .eq(IotEvent::getHandledFlag, IotEventHandleStatusEnum.PENDING.getCode())
                    .set(IotEvent::getHandledFlag, IotEventHandleStatusEnum.HANDLED.getCode())
                    .set(IotEvent::getHandleBy, "系统（设备恢复上报）")
                    .set(IotEvent::getHandleTime, LocalDateTime.now())
                    .set(IotEvent::getHandleRemark, "设备恢复上报，自动销警"));
        } catch (Exception e) {
            // 心跳巡检线程：销警失败不能把整轮巡检打断
            log.warn("设备恢复自动销警失败 deviceNo={}：{}", deviceNo, e.getMessage());
            return 0;
        }
    }

    private IotEventVO toVO(IotEvent e) {
        IotEventVO vo = new IotEventVO();
        vo.setId(e.getId());
        vo.setDeviceNo(e.getDeviceNo());
        vo.setDeviceType(e.getDeviceType());
        vo.setDeptName(e.getDeptName());
        vo.setWardName(e.getWardName());
        vo.setBedNo(e.getBedNo());
        vo.setLocation(e.getLocation());
        vo.setEventCode(e.getEventCode());
        vo.setEventCodeText(IotEventCodeEnum.getLabel(e.getEventCode(), e.getEventCode()));
        vo.setLevel(e.getLevel());
        vo.setLevelText(IotEventLevelEnum.getLabel(e.getLevel()));
        vo.setDetail(e.getDetail());
        vo.setDataJson(e.getDataJson());
        vo.setTs(e.getTs());
        vo.setHandledFlag(e.getHandledFlag());
        vo.setHandledFlagText(IotEventHandleStatusEnum.getLabel(e.getHandledFlag()));
        vo.setHandleBy(e.getHandleBy());
        vo.setHandleTime(e.getHandleTime());
        vo.setHandleRemark(e.getHandleRemark());
        return vo;
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
