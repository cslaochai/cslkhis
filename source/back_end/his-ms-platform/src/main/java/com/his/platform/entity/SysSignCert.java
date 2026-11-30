package com.his.platform.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;


/**
 * 员工电子签名证书。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_sign_cert")
public class SysSignCert extends BaseEntity {

    /**
     * 证书编号（CERT + yyyyMMdd + 4位序号）
     */
    private String certNo;

    /**
     * 签名人员工ID（员工档案主键，不是系统用户主键）
     */
    private Long empId;

    /**
     * 签名人姓名
     */
    private String empName;

    /**
     * 所属科室ID
     */
    private Long deptId;
    /**
     * 所属科室名称
     */
    private String deptName;

    /**
     * 密钥算法（RSA2048）
     */
    private String keyAlgo;

    /**
     * 公钥（PEM）
     */
    private String publicKey;

    /**
     * 公钥指纹（SHA-256 十六进制）
     */
    private String keyFingerprint;

    /**
     * 私钥密文（PBKDF2 + AES-256-GCM）
     */
    private String protectedPrivateKey;

    /**
     * 私钥派生盐（Base64）
     */
    private String keySalt;

    /**
     * 私钥派生迭代次数
     */
    private Integer keyIterations;

    /**
     * 签发方式（1-人工签发 2-系统自动签发 3-CA在线签发）
     */
    private Integer issuedMode;

    /**
     * 证书状态（0-待CA签发 1-有效 2-已吊销）
     */
    private Integer certStatus;

    /**
     * 生效时间。
     *
     * <p>口径：待 CA 签发（certStatus=0）时是「申请时按申请有效天数估算」的预期值，不是证书真值；
     * CA 签发回填后由证书文件的 notBefore 覆盖（见 SignCertServiceImpl#bindCertificate）。
     */
    private LocalDateTime validFrom;
    /**
     * 失效时间。
     *
     * <p>口径同 validFrom：回填前为申请预期值，回填后由证书文件的 notAfter 覆盖。
     */
    private LocalDateTime validTo;

    /**
     * 吊销原因
     */
    private String revokeReason;
    /**
     * 吊销时间
     */
    private LocalDateTime revokeTime;
    /**
     * 吊销操作人姓名
     */
    private String revokeByName;
    /**
     * 吊销类型（1-业务吊销 2-应急吊销）；历史行未回填时为 null
     */
    private Integer revokeType;

    /**
     * 最近一次使用时间
     */
    private LocalDateTime lastUsedTime;
    /**
     * 累计签名次数
     */
    private Integer signCount;

    /**
     * 签名 PIN 哈希（软签二次确认用；PBKDF2 派生，明文不入库）
     */
    private String pinHash;

    /**
     * PIN 哈希派生盐（Base64）
     */
    private String pinSalt;

    /**
     * PIN 哈希派生迭代次数
     */
    private Integer pinIterations;

    /**
     * 逻辑删除标志（0 未删除 1 已删除）
     */
    @TableLogic
    private Integer delFlag;

    /**
     * 备注
     */
    private String remark;

    /**
     * CA 签发的叶子证书 PEM（csssl 回执写入；序列号与有效期以它为准）
     */
    private String certPem;

    /**
     * CA 证书链 PEM（签发者证书，不含叶子；历史证书为空）
     */
    private String chainPem;

    /**
     * CA 证书序列号（与 CA 侧同一张证书的唯一凭据）
     */
    private String caSerial;
}
