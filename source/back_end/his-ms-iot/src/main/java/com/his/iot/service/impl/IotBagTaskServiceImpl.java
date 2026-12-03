package com.his.iot.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.IotEventCodeEnum;
import com.his.common.enums.IotEventHandleStatusEnum;
import com.his.common.enums.IotEventLevelEnum;
import com.his.common.exception.BusinessException;
import com.his.common.utils.UserUtils;
import com.his.iot.dto.IotBagTaskCompleteDTO;
import com.his.iot.entity.IotDeviceBind;
import com.his.iot.entity.IotEvent;
import com.his.iot.mapper.IotEventMapper;
import com.his.iot.service.IotBagTaskService;
import com.his.iot.service.IotDeviceBindService;
import com.his.iot.support.IotMqttPublisher;
import com.his.iot.vo.IotBagTaskCompleteVO;
import com.his.iot.vo.IotBagTaskVO;
import com.his.spi.service.DeptScopeService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 换瓶待办的落地实现：事件表筛选 + 绑定反查 + 下行指令。
 * <p>
 * 刻意不建任务表：一条换瓶待办的生命周期就三件事——泵报空、护士换瓶、泵恢复。
 * 事件本身（device_no / ts / handled_flag）已经是完整的账，单开一张表只会多一份需要同步的状态。
 */
@Service
@RequiredArgsConstructor
public class IotBagTaskServiceImpl extends ServiceImpl<IotEventMapper, IotEvent> implements IotBagTaskService {

    private static final Logger log = LoggerFactory.getLogger(IotBagTaskServiceImpl.class);

    /** 触发换瓶的两种事件：先报「余量不足」，继续滴到 0 再报「输液结束」。 */
    private static final Set<String> BAG_EVENT_CODES = Set.of(
            IotEventCodeEnum.NEAR_EMPTY.getCode(),
            IotEventCodeEnum.INFUSION_DONE.getCode());

    private static final double DEFAULT_BAG_ML = 300;
    private static final double MIN_BAG_ML = 20;
    private static final double MAX_BAG_ML = 1000;
    private static final int LIST_LIMIT = 200;
    private static final int REMARK_MAX = 500;
    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final DeptScopeService deptScopeService;
    private final IotDeviceBindService deviceBindService;
    private final IotMqttPublisher mqttPublisher;
    private final ObjectMapper json = new ObjectMapper();

    @Override
    public List<IotBagTaskVO> listPending(Long deptId) {
        // 数据权限口径与事件列表一致：传科室展开子树并通过授权门禁，不传时受限角色落授权集合
        Set<Long> deptIds;
        if (deptId != null) {
            Long target = deptScopeService.resolveDeptId(deptId);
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

        List<IotEvent> events = list(Wrappers.<IotEvent>lambdaQuery()
                .eq(IotEvent::getDeviceType, "infusion")
                .in(IotEvent::getEventCode, BAG_EVENT_CODES)
                .eq(IotEvent::getHandledFlag, IotEventHandleStatusEnum.PENDING.getCode())
                .in(hasScope, IotEvent::getDeptId, deptIds)
                // 传了科室但授权子树为空：不能退化成「不加条件 = 全院」
                .eq(!hasScope && deptId != null, IotEvent::getDeptId, -1L)
                .orderByDesc(IotEvent::getTs)
                .last("LIMIT " + LIST_LIMIT));

        List<IotBagTaskVO> out = new ArrayList<>();
        // 一台泵在「余量不足 → 输空」之间会连挂两条告警，床旁只有一件事要做：
        // 同一台设备只留最新一条（列表按 ts 倒序，先到者即最新），避免护士看到两行同一张床
        Set<String> devices = new HashSet<>();
        LocalDateTime now = LocalDateTime.now();
        for (IotEvent e : events) {
            if (!devices.add(e.getDeviceNo())) {
                continue;
            }
            IotDeviceBind bind = deviceBindService.findActiveBind(e.getDeviceNo());
            // 没绑在院患者的泵只有「某台泵空了」，没有床旁动作可执行，不进换瓶待办
            if (bind == null || bind.getAdmissionId() == null) {
                continue;
            }
            IotBagTaskVO vo = new IotBagTaskVO();
            vo.setEventId(e.getId());
            vo.setDeviceNo(e.getDeviceNo());
            vo.setEventCode(e.getEventCode());
            vo.setEventCodeText(IotEventCodeEnum.getLabel(e.getEventCode(), e.getEventCode()));
            vo.setLevel(e.getLevel());
            vo.setLevelText(IotEventLevelEnum.getLabel(e.getLevel()));
            vo.setDetail(e.getDetail());
            vo.setTs(e.getTs());
            vo.setWaitSeconds(e.getTs() == null ? 0 : Math.max(0, Duration.between(e.getTs(), now).getSeconds()));
            vo.setPatientId(bind.getPatientId());
            vo.setAdmissionId(bind.getAdmissionId());
            vo.setBedNo(bind.getBedNo() != null ? bind.getBedNo() : e.getBedNo());
            vo.setWardId(bind.getWardId() != null ? bind.getWardId() : e.getWardId());
            vo.setWardName(e.getWardName());
            vo.setDeptId(bind.getDeptId() != null ? bind.getDeptId() : e.getDeptId());
            vo.setDeptName(e.getDeptName());
            out.add(vo);
        }
        return out;
    }

    @Override
    public IotBagTaskCompleteVO complete(IotBagTaskCompleteDTO dto) {
        CurrentUser operator = UserUtils.getCurrentUser();
        if (operator == null) {
            throw new BusinessException(401, "未获取到登录用户，不能执行换瓶");
        }
        IotEvent event = getById(dto.getEventId());
        if (event == null) {
            throw new BusinessException(400, "换瓶待办不存在");
        }
        if (!"infusion".equals(event.getDeviceType()) || !BAG_EVENT_CODES.contains(event.getEventCode())) {
            throw new BusinessException(400, "该事件不是换瓶待办（仅输液泵余量不足/输空可执行换瓶）");
        }

        IotDeviceBind bind = deviceBindService.findActiveBind(event.getDeviceNo());
        if (bind == null || bind.getAdmissionId() == null) {
            throw new BusinessException(400, "该设备未绑定在院患者，不能登记床旁换瓶");
        }
        if (bind.getDeptId() != null) {
            deptScopeService.assertDeptAccessible(bind.getDeptId());
        }

        double bagMl = clampBag(dto.getNewBagVolumeMl());
        String requestId = "BAG-" + event.getId() + "-" + System.currentTimeMillis();
        LocalDateTime now = LocalDateTime.now();

        ObjectNode payload = json.createObjectNode();
        payload.put("eventId", String.valueOf(event.getId()));
        payload.put("admissionId", bind.getAdmissionId() == null ? null : String.valueOf(bind.getAdmissionId()));
        payload.put("bedNo", bind.getBedNo() == null ? "" : bind.getBedNo());
        payload.put("newBagVolumeMl", bagMl);
        payload.put("operator", operator.getRealName() == null ? "" : operator.getRealName());
        payload.put("at", TS_FORMAT.format(now));
        if (dto.getRemark() != null && !dto.getRemark().isBlank()) {
            payload.put("remark", dto.getRemark());
        }

        // 先下指令再销警：指令没发出去就销警，护士站会以为泵已经恢复，床旁还是停着的
        boolean sent = mqttPublisher.publishCommand("infusion", event.getDeviceNo(),
                "BAG_CHANGED", requestId, payload);
        if (!sent) {
            throw new BusinessException(500, "恢复输注指令未下发（MQTT 通道不通），换瓶未登记，请检查 IoT broker");
        }

        String remark = truncate("换瓶 " + (int) bagMl + "ml" + (dto.getRemark() == null ? "" : "：" + dto.getRemark()),
                REMARK_MAX);
        // 同一台泵可能同时挂着「余量不足」和「输空」两条，一并销掉，不留半拉的待办
        int closed = baseMapper.update(null, Wrappers.<IotEvent>lambdaUpdate()
                .eq(IotEvent::getDeviceNo, event.getDeviceNo())
                .in(IotEvent::getEventCode, BAG_EVENT_CODES)
                .eq(IotEvent::getHandledFlag, IotEventHandleStatusEnum.PENDING.getCode())
                .set(IotEvent::getHandledFlag, IotEventHandleStatusEnum.HANDLED.getCode())
                .set(IotEvent::getHandleById, operator.getEmployeeId())
                .set(IotEvent::getHandleBy, operator.getRealName())
                .set(IotEvent::getHandleTime, now)
                .set(IotEvent::getHandleRemark, remark));
        if (closed == 0) {
            // 设备回执 BAG_REPLACED 比这次提交先到，告警已被回执自动销掉：不算失败
            Long left = baseMapper.selectCount(Wrappers.<IotEvent>lambdaQuery()
                    .eq(IotEvent::getDeviceNo, event.getDeviceNo())
                    .in(IotEvent::getEventCode, BAG_EVENT_CODES)
                    .eq(IotEvent::getHandledFlag, IotEventHandleStatusEnum.PENDING.getCode()));
            if (left == null || left > 0) {
                throw new BusinessException(400, "该换瓶待办已被其他护士处理，请刷新待办清单");
            }
            log.info("换瓶 {} / {}：告警已由设备回执先行销警，本次按成功处理", event.getDeviceNo(), requestId);
        }

        log.info("换瓶完成：设备 {} 床 {} 新袋 {}ml，销警 {} 条，护士 {}", event.getDeviceNo(),
                bind.getBedNo(), (int) bagMl, closed, operator.getRealName());

        IotBagTaskCompleteVO out = new IotBagTaskCompleteVO();
        out.setEventId(event.getId());
        out.setDeviceNo(event.getDeviceNo());
        out.setAdmissionId(bind.getAdmissionId());
        out.setBedNo(bind.getBedNo());
        out.setNewBagVolumeMl(bagMl);
        out.setClosedEvents(closed);
        out.setCmdSent(true);
        out.setRequestId(requestId);
        return out;
    }

    private static double clampBag(Double ml) {
        if (ml == null || ml.isNaN()) {
            return DEFAULT_BAG_ML;
        }
        return Math.max(MIN_BAG_ML, Math.min(MAX_BAG_ML, Math.round(ml)));
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
