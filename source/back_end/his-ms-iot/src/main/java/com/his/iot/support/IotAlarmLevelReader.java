package com.his.iot.support;

import com.his.iot.mapper.IotEventMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 活跃告警级别只读取数：从事件表折出「设备 → 最高告警级别」。
 * <p>
 * 数据源是 MySQL 的业务表 {@code biz_iot_event}，不是 TDengine：告警是有处理状态、要人工闭环的业务事实，
 * 遥测超级表（st_coldchain / st_infusion …）只存温度、电量、信号这类采样值。两者在
 * {@code IotTelemetryServiceImpl#latest} 里按 device_no 合并成一份最新值快照，快照里的 alarmLevel 来自这里。
 * <p>
 * 为什么单列叶子组件：遥测侧要把告警级别并进最新值快照，而事件侧本身依赖配送（事件回写任务单）、
 * 配送又依赖遥测（选空闲车看电量），遥测再直接注入 IotEventService 就成
 * Event→Dispatch→Telemetry→Event 的 Bean 环。这里只注入 IotEventMapper，不含任何服务依赖，
 * 环在此处断开。
 */
@Component
@RequiredArgsConstructor
public class IotAlarmLevelReader {

    /**
     * 结果缓存窗口。一次遥测请求要折一次告警级别，而设备心跳巡检查每 60s 按 11 类设备各查一次、
     * 大屏页面 5~10s 轮询一次——同一份结果每分钟会被重算几十遍。5s 与前端最短轮询周期对齐，
     * 告警落库到页面可见最多晚 5s（实时告警走 SSE 推送，不依赖这里）；聚合 SQL 因此从每次请求降为每 5s 一次。
     */
    private static final long CACHE_MILLIS = 5_000L;

    private final IotEventMapper iotEventMapper;

    /** 缓存快照：不可变 Map，读侧只取不写，多个请求线程共享安全 */
    private volatile Map<String, Integer> snapshot = Map.of();

    /** 快照过期时间（epoch millis）。0 = 从未加载，首次访问必查库 */
    private volatile long expireAt;

    /**
     * 活跃告警聚合：deviceNo → 最高告警级别（2-警告 3-严重）。
     * 口径：未处理且级别≥2 的事件；提示级流水不计入。台账总览的告警状态以此为准，
     * 不在前端拿最新遥测快照二次推断。
     */
    public Map<String, Integer> activeAlarmDeviceLevels() {
        if (System.currentTimeMillis() < expireAt) {
            return snapshot;
        }
        // 只在过期瞬间做一次刷新，其余线程拿旧快照继续用：宁可晚 5s，也不让并发请求排队打库
        synchronized (this) {
            if (System.currentTimeMillis() < expireAt) {
                return snapshot;
            }
            Map<String, Integer> fresh = load();
            snapshot = fresh;
            expireAt = System.currentTimeMillis() + CACHE_MILLIS;
            return fresh;
        }
    }

    private Map<String, Integer> load() {
        Map<String, Integer> map = new HashMap<>();
        for (Map<String, Object> row : iotEventMapper.selectActiveAlarmLevels()) {
            Object no = row.get("deviceNo");
            Object lv = row.get("maxLevel");
            if (no == null || lv == null) {
                continue;
            }
            map.put(String.valueOf(no), ((Number) lv).intValue());
        }
        return Map.copyOf(map);
    }
}