package com.his.common.util;

import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 医院印章图片加载器：印章图随工程打包在 classpath（static/seal/{章种}_seal.png），
 * 供报告 / 处方笺 / 值班表 PDF 落款加盖使用。
 *
 * <p>章种 key：medical=医务专用、finance=收费专用、outpatient=门诊专用、
 * settle=结算专用、checkup=体检中心专用、labexam=检查检验专用。图片字节读取一次后按章种缓存；读取失败返回 null，调用方按「无章可盖」降级，
 * 不阻断 PDF 生成。
 */
@Slf4j
public final class SealImageLoader {

    private static final String RESOURCE_PREFIX = "static/seal/";
    private static final Map<String, byte[]> CACHE = new ConcurrentHashMap<>();

    private SealImageLoader() {
    }

    /**
     * 取指定章种的印章图片字节（PNG）；资源缺失或读取失败时返回 null。
     */
    public static byte[] getSealBytes(String sealKey) {
        return CACHE.computeIfAbsent(sealKey, SealImageLoader::loadFromClasspath);
    }

    private static byte[] loadFromClasspath(String sealKey) {
        String resource = RESOURCE_PREFIX + sealKey + "_seal.png";
        try (InputStream in = SealImageLoader.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                log.warn("印章资源未找到：{}", resource);
                return null;
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int len;
            while ((len = in.read(buf)) != -1) {
                out.write(buf, 0, len);
            }
            return out.toByteArray();
        } catch (Exception e) {
            log.warn("读取印章图片失败：{}", e.getMessage());
            return null;
        }
    }

    /**
     * 仅供测试 / 资源热替换清理缓存，业务代码不调用。
     */
    public static void clearCache() {
        CACHE.clear();
    }
}
