package com.his.spi.vo;

/**
 * 证书信任材料包导出结果：下载文件名 + ZIP 字节流。
 *
 * <p>供纠纷举证时交第三方复算证书链与身份绑定；不含任何私钥。</p>
 *
 * @param fileName 下载文件名（ASCII，避免附件名编码问题）
 * @param bytes    ZIP 包字节内容
 */
public record SignCertPackageVO(String fileName, byte[] bytes) {
}
