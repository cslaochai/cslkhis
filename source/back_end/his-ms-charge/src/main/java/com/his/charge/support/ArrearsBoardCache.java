package com.his.charge.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.his.charge.vo.ArrearsPatientVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * 在院欠费榜缓存。
 *
 * <p>榜单要聚合 28 万行费用记录，单次 0.5~0.6 秒；页面每次翻页、改关键字都重算一遍不现实。
 * 这里缓存**全量榜单**（约 1100 行）60 秒，关键字过滤、排序、分页都在内存做。
 * 处置申请提交、核销落账、作废会改变欠费额，必须调 {@link #evict()}，否则核销完榜单最多滞后一分钟。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ArrearsBoardCache {

    /**
     * 缓存键（结构变更时改版本号，避免读到旧结构）
     */
    public static final String KEY = "his:charge:arrears:board:v1";

    /**
     * 有效时长：账务看板允许一分钟内的轻微滞后，靠处置动作主动失效兜住业务口径
     */
    private static final Duration TTL = Duration.ofSeconds(60);

    private static final TypeReference<List<ArrearsPatientVO>> LIST_TYPE = new TypeReference<>() {
    };

    private final StringRedisTemplate stringRedisTemplate;

    private final ObjectMapper objectMapper;

    /**
     * 取缓存的榜单；未命中或反序列化失败返回 null
     */
    public List<ArrearsPatientVO> get() {
        String cached = stringRedisTemplate.opsForValue().get(KEY);
        if (cached == null || cached.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readValue(cached, LIST_TYPE);
        } catch (Exception e) {
            // 缓存结构不一致（改过 VO 字段）时按未命中处理，下一次写入覆盖
            log.warn("欠费榜缓存反序列化失败，按未命中重算：{}", e.getMessage());
            return null;
        }
    }

    /**
     * 写缓存
     */
    public void put(List<ArrearsPatientVO> rows) {
        try {
            stringRedisTemplate.opsForValue().set(KEY, objectMapper.writeValueAsString(rows), TTL);
        } catch (Exception e) {
            log.warn("欠费榜缓存写入失败：{}", e.getMessage());
        }
    }

    /**
     * 作废缓存：欠费额变化后调用
     */
    public void evict() {
        stringRedisTemplate.delete(KEY);
    }
}
