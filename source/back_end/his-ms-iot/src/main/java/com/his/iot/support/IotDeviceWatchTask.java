package com.his.iot.support;

import com.his.common.enums.IotEventCodeEnum;
import com.his.common.enums.IotEventLevelEnum;
import com.his.iot.service.IotEventService;
import com.his.iot.service.IotTelemetryService;
import com.his.iot.vo.IotLatestVO;
import com.his.iot.vo.IotMetricVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 设备心跳巡检：把「设备没声了」这件事从遥测层翻成告警事件。
 * <p>
 * 为什么必须有这层：MQTT 事件主题只有设备主动上报的异常（阻塞、出区、温度超限），
 * 设备掉线/断网/信标信号弱时压根不会发报文——只靠事件中心永远等不到，设备科看到的是
 * 「页面上一片静止」，不是「一条告警」。这里按最新遥测的 ts 反推在线状态。
 * <p>
 * 口径：
 * <ul>
 *   <li>资产定位标签 120 秒、其余联网设备 180 秒无新采样判离线（与前端 STALE_MS 对齐）；</li>
 *   <li>最后上报超过 24 小时的按「未接入」豁免，不给新装未调试设备刷屏；</li>
 *   <li>同一设备同一码 30 分钟内只落一次事件，设备恢复后清空去重，下次断开立刻提示。</li>
 * </ul>
 * 巡检走 {@link IotTelemetryService#latestAll}（全院、不走科室收口），因为后台线程没有登录态。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IotDeviceWatchTask {

    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final long TICK_MILLIS = 60_000L;

    private final IotTelemetryService telemetryService;
    private final IotEventService eventService;

    /**
     * 巡检总开关。联调期只接了一两类设备、或时序库整体没数据时关掉，避免设备科收到成片离线。
     * 默认开：生产上「设备哑了没人知道」比「提示多了」危险得多。
     */
    @Value("${his.iot.watch-enabled:true}")
    private boolean watchEnabled;

    /** deviceNo|eventCode → 上次落事件时间，用于重复提示窗口 */
    private final Map<String, Instant> lastAlert = new ConcurrentHashMap<>();

    @Scheduled(fixedDelay = TICK_MILLIS)
    public void scan() {
        if (!watchEnabled) {
            return;
        }
        for (DeviceTypeSchema.Schema schema : DeviceTypeSchema.all()) {
            List<IotLatestVO> latest;
            try {
                latest = telemetryService.latestAll(schema.deviceType());
            } catch (Exception e) {
                // 一类设备查询失败不能拖垮其余类型（TDengine 偶发超时）
                log.warn("设备心跳巡检查询失败 type={}：{}", schema.deviceType(), e.getMessage());
                continue;
            }
            for (IotLatestVO device : latest) {
                try {
                    inspect(device);
                } catch (Exception e) {
                    log.warn("设备心跳巡检单台失败 deviceNo={}：{}", device.getDeviceNo(), e.getMessage());
                }
            }
        }
        purgeExpiredAlerts();
    }

    private void inspect(IotLatestVO device) {
        if (device.getDeviceNo() == null || device.getTs() == null) {
            return;
        }
        boolean asset = "asset".equals(device.getDeviceType());
        long ageSeconds = Math.max(0, Duration.between(device.getTs(), LocalDateTime.now()).getSeconds());
        if (ageSeconds > IotAlarmConst.NEVER_ONLINE_HOURS * 3600L) {
            // 长期没上报 = 未接入/已拆除，不按离线告警处理（否则设备科列表被历史设备刷满）
            clearDevice(device.getDeviceNo());
            return;
        }
        long staleSeconds = asset ? IotAlarmConst.ASSET_STALE_SECONDS : IotAlarmConst.DEVICE_STALE_SECONDS;
        if (ageSeconds > staleSeconds) {
            raise(device, IotEventCodeEnum.DEVICE_OFFLINE, IotEventLevelEnum.WARNING,
                    String.format("已 %d 分钟未上报，最后上报 %s", ageSeconds / 60, TS_FORMAT.format(device.getTs())));
            // 离线时位置/信号都不可信，不再叠加弱信号告警
            return;
        }
        // 设备已在正常刷新：清空去重，下次断开可立刻提示
        clearDevice(device.getDeviceNo());
        if (!asset) {
            return;
        }
        String area = metricText(device, "area");
        if (area == null || area.isBlank()) {
            raise(device, IotEventCodeEnum.POSITION_UNKNOWN, IotEventLevelEnum.WARNING,
                    "设备在线但未上报位置，定位网关可能异常，" + "最后上报 " + TS_FORMAT.format(device.getTs()));
            return;
        }
        Integer rssi = metricInt(device, "rssi");
        if (rssi != null && rssi < IotAlarmConst.SIGNAL_WEAK_RSSI) {
            raise(device, IotEventCodeEnum.SIGNAL_WEAK, IotEventLevelEnum.WARNING,
                    String.format("定位信号 %d dBm（阈值 %d），当前区域 %s", rssi, IotAlarmConst.SIGNAL_WEAK_RSSI, area));
        }
    }

    private void raise(IotLatestVO device, IotEventCodeEnum code, IotEventLevelEnum level, String detail) {
        String key = device.getDeviceNo() + "|" + code.getCode();
        Instant last = lastAlert.get(key);
        if (last != null && Duration.between(last, Instant.now()).toMinutes() < IotAlarmConst.REPEAT_ALERT_MINUTES) {
            return;
        }
        lastAlert.put(key, Instant.now());
        eventService.saveDeviceEvent(device.getDeviceNo(), device.getDeviceType(), code.getCode(), level.getCode(),
                detail, metricsJson(device), System.currentTimeMillis(), LocalDateTime.now());
        log.info("设备巡检告警：{} {} {}", device.getDeviceNo(), code.getCode(), detail);
    }

    private void clearDevice(String deviceNo) {
        // 只有「本轮之前挂过告警」才回写销警：否则每分钟会对全院正常设备各跑一条 UPDATE（影响 0 行）白烧 IO
        boolean hadAlert = lastAlert.keySet().removeIf(k -> k.startsWith(deviceNo + "|"));
        if (hadAlert) {
            int closed = eventService.resolveRecoveredAlarms(deviceNo);
            if (closed > 0) {
                log.info("设备 {} 恢复上报，自动销警 {} 条", deviceNo, closed);
            }
        }
    }

    private void purgeExpiredAlerts() {
        Instant cut = Instant.now().minus(Duration.ofMinutes(IotAlarmConst.REPEAT_ALERT_MINUTES * 4));
        lastAlert.entrySet().removeIf(e -> e.getValue().isBefore(cut));
    }

    private String metricText(IotLatestVO device, String key) {
        IotMetricVO metric = find(device, key);
        return metric == null || metric.getValue() == null ? null : String.valueOf(metric.getValue());
    }

    private Integer metricInt(IotLatestVO device, String key) {
        String text = metricText(device, key);
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private IotMetricVO find(IotLatestVO device, String key) {
        if (device.getMetrics() == null) {
            return null;
        }
        for (IotMetricVO metric : device.getMetrics()) {
            if (key.equals(metric.getKey())) {
                return metric;
            }
        }
        return null;
    }

    /** 事件明细 JSON：保留当时的指标快照，现场排查时不用再翻时序库 */
    private String metricsJson(IotLatestVO device) {
        StringBuilder sb = new StringBuilder(160);
        sb.append("{\"ts\":\"").append(device.getTs() == null ? "" : TS_FORMAT.format(device.getTs())).append("\",\"metrics\":{");
        if (device.getMetrics() != null) {
            boolean first = true;
            for (IotMetricVO metric : device.getMetrics()) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                sb.append('"').append(metric.getKey()).append("\":\"")
                        .append(metric.getValue() == null ? "" : String.valueOf(metric.getValue()).replace("\"", "'"))
                        .append('"');
            }
        }
        return sb.append("}}").toString();
    }
}
