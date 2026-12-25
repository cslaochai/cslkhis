package com.his.platform.service.impl;

import com.his.common.util.TextUtil;
import com.his.platform.mapper.SysUserMapper;
import com.his.platform.service.RolePermissionCache;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * 角色 → 权限码集合的 Redis 读缓存。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RolePermissionCacheImpl implements RolePermissionCache {
    /**
     * TTL 兜底:失效点遗漏时最多 10 分钟后自愈
     */
    private static final Duration TTL = Duration.ofMinutes(10);

    private final SysUserMapper sysUserMapper;

    /**
     * Redis 为编译期强依赖（spring-data-redis 自动配置）；运行期 Redis 宕机由下方 try/catch 降级直查库。
     */
    private final StringRedisTemplate redis;

    /**
     * 取「角色 + 岗位科室」的权限码集合:先读缓存,miss 查库并回填。
     * 返回空集合是合法结果(该角色确实没配任何权限码),调用方按「真没权限」处理。
     */
    public List<String> permissionsOfRole(String roleCode, Long deptId) {
        if (!TextUtil.hasText(roleCode)) {
            return Collections.emptyList();
        }
        String key = cacheKey(roleCode, deptId);
        try {
            String cached = redis.opsForValue().get(key);
            if (cached != null) {
                return cached.isEmpty() ? Collections.emptyList() : Arrays.asList(cached.split(","));
            }
        } catch (Exception e) {
            log.warn("权限缓存读取失败,降级直查库(role={}, dept={})", roleCode, deptId, e);
        }

        List<String> permissions = sysUserMapper.selectPermissionsByRoleCode(roleCode, deptId);
        List<String> result = permissions == null ? Collections.emptyList() : permissions;

        try {
            redis.opsForValue().set(key, String.join(",", result), TTL);
        } catch (Exception e) {
            log.warn("权限缓存回填失败(role={}, dept={})", roleCode, deptId, e);
        }
        return result;
    }

    /** 缓存键带科室：专科模块按科室开通，同角色不同科室的权限码不同。deptId 为空按 0 存（不含专科码）。 */
    private String cacheKey(String roleCode, Long deptId) {
        return KEY_PREFIX + roleCode + ":dept:" + (deptId == null ? 0L : deptId);
    }

    /**
     * 失效单个角色的权限缓存(角色授权保存 / 角色删除后调用)：
     * 该角色下所有科室维度的键一并清掉。
     */
    public void invalidate(String roleCode) {
        if (!TextUtil.hasText(roleCode)) {
            return;
        }
        try {
            Set<String> keys = redis.keys(KEY_PREFIX + roleCode + "*");
            if (keys != null && !keys.isEmpty()) {
                redis.delete(keys);
            }
        } catch (Exception e) {
            // 失效失败不阻断业务:10 分钟 TTL 兜底
            log.warn("权限缓存失效失败(role={}),等待 TTL 兜底", roleCode, e);
        }
    }

    /**
     * 失效全部角色权限缓存(菜单权限码变更后调用;角色数级,量小 keys 可接受)
     */
    public void invalidateAll() {
        try {
            Set<String> keys = redis.keys(KEY_PREFIX + "*");
            if (keys != null && !keys.isEmpty()) {
                redis.delete(keys);
            }
        } catch (Exception e) {
            log.warn("权限缓存全量失效失败,等待 TTL 兜底", e);
        }
    }
}
