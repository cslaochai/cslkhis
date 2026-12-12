package com.his.clinical.vo;

/**
 * 签名证据包导出结果：下载文件名 + ZIP 字节流。
 *
 * @param fileName 下载文件名（ASCII，避免附件名编码问题）
 * @param bytes    ZIP 包字节内容
 */
public record SignEvidencePackageVO(String fileName, byte[] bytes) {
}
