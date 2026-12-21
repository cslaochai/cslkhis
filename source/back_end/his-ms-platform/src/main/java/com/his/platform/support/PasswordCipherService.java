package com.his.platform.support;

import cn.hutool.core.util.HexUtil;
import cn.hutool.crypto.asymmetric.KeyType;
import cn.hutool.crypto.asymmetric.SM2;
import cn.hutool.crypto.digest.DigestUtil;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.platform.config.PasswordCryptoProperties;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.asn1.gm.GMNamedCurves;
import org.bouncycastle.asn1.x9.X9ECParameters;
import org.bouncycastle.crypto.engines.SM2Engine;
import org.bouncycastle.crypto.params.ECDomainParameters;
import org.bouncycastle.math.ec.ECPoint;
import org.springframework.stereotype.Component;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * 登录口令传输加密的唯一实现点：SM2 国密（C1C3C2），负责把前端密文还原成明文口令。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PasswordCipherService {

    /**
     * 未压缩公钥点前缀
     */
    private static final String C1_PREFIX = "04";
    /**
     * C1 段 64 字节（不含 04 前缀）+ C3 段 32 字节 = 96 字节；最短明文 1 字节
     */
    private static final int MIN_CIPHER_HEX_LEN = 2 * (96 + 1);
    /**
     * 口令最长 64 字节（UTF-8），再长就是有人拿接口当存储用了
     */
    private static final int MAX_PLAIN_BYTES = 64;
    private static final int MAX_CIPHER_HEX_LEN = 2 * (96 + MAX_PLAIN_BYTES);

    private static final Pattern HEX = Pattern.compile("^[0-9a-fA-F]+$");

    private final PasswordCryptoProperties passwordCryptoProperties;

    @Getter
    private volatile String privateKeyHex;
    private volatile String publicKeyHex;
    /**
     * 公钥指纹，前端用来判断"公钥换了要不要重拉"
     */
    private volatile String keyId;
    /**
     * 密钥装配延后到第一次真正被用到（取公钥或解密口令）。
     * BouncyCastle 的 SM2 曲线表首次加载要 1~2 秒，放在 @PostConstruct 里会白等整个启动过程；
     * 登录页第一次拉公钥付这一次成本即可。synchronized 双检保证并发首登只装配一次。
     */
    private volatile boolean initialized;

    /**
     * 启动期守门：登录口令加密必须有固定私钥，缺失直接拒绝启动。
     *
     * <p>以前私钥留空会在首次取公钥时临时生成一对，重启即换钥——前端缓存的公钥当场失效，
     * 多实例之间更是随机解不开，而这类问题只在运行期暴露。现在改为启动期失败。
     * 这里只校验字符串形状，不做 SM2 曲线装配（那次要 1~2 秒，仍延后到首次使用）。
     */
    @PostConstruct
    void validatePrivateKeyConfigured() {
        String prv = TextUtil.trimToNull(passwordCryptoProperties.getPrivateKey());
        if (prv == null) {
            throw new IllegalStateException("未配置 his.security.sm2.private-key：登录口令 SM2 加密必须使用固定私钥，"
                    + "禁止启动时临时生成（重启后前端缓存的公钥失效，多实例部署会随机登录失败）");
        }
        if (prv.length() != 64 || !HEX.matcher(prv).matches()) {
            throw new IllegalStateException(
                    "his.security.sm2.private-key 必须是 64 位十六进制 SM2 私钥，当前长度=" + prv.length());
        }
    }

    /**
     * 公钥指纹：首次调用时装配密钥（前端下拉公钥接口）
     */
    public String getKeyId() {
        ensureInit();
        return keyId;
    }

    /**
     * 未压缩公钥点：首次调用时装配密钥
     */
    public String getPublicKeyHex() {
        ensureInit();
        return publicKeyHex;
    }

    /**
     * 由私钥推导公钥：Q = dG
     */
    private static String derivePublicKey(String privateKeyHex) {
        ECDomainParameters domain = sm2Domain();
        ECPoint q = domain.getG().multiply(new BigInteger(privateKeyHex, 16)).normalize();
        return pointToHex(q);
    }

    /**
     * 椭圆曲线点 → 未压缩公钥点文本（04 前缀 + X + Y，两段各补零到 64 位十六进制）。
     * 对外发布公钥、给前端 sm-crypto 做加密入参时都必须是这个形状。
     */
    private static String pointToHex(ECPoint point) {
        return C1_PREFIX
                + leftPad64(point.getAffineXCoord().toBigInteger().toString(16))
                + leftPad64(point.getAffineYCoord().toBigInteger().toString(16));
    }

    /**
     * SM2 推荐曲线的域参数（曲线、基点、阶、协因子）。
     * 生成密钥对与由私钥推导公钥共用同一套曲线，两边不一致会解不出明文。
     */
    private static ECDomainParameters sm2Domain() {
        X9ECParameters params = GMNamedCurves.getByName("sm2p256v1");
        return new ECDomainParameters(params.getCurve(), params.getG(), params.getN(), params.getH());
    }

    /**
     * 坐标文本左侧补零到 64 位十六进制（定长 32 字节），已够长则原样返回。
     * 拼未压缩公钥点时用：坐标高位是 0 时十六进制会短一位，长度不齐前端解密就失败。
     */
    private static String leftPad64(String hex) {
        if (hex.length() >= 64) {
            return hex;
        }
        return "0".repeat(64 - hex.length()) + hex;
    }

    /**
     * 装配期定下本次会话用的密钥对：配了私钥就按它推导（或直接用配置的）公钥，没配则临时生成一对并告警；
     * 同时算出公钥指纹供前端判断要不要重拉公钥。
     */
    private void ensureInit() {
        if (initialized) {
            return;
        }
        synchronized (this) {
            if (initialized) {
                return;
            }
            doInit();
            initialized = true;
        }
    }

    private void doInit() {
        String prv = TextUtil.trimToNull(passwordCryptoProperties.getPrivateKey());
        if (prv == null) {
            // 启动期 validatePrivateKeyConfigured 已拦；这里兜住绕过 @PostConstruct 的直连/测试入口
            throw new IllegalStateException("his.security.sm2.private-key 未配置，登录口令加密不可用");
        }
        String derived = derivePublicKey(prv);
        String configuredPub = TextUtil.trimToNull(passwordCryptoProperties.getPublicKey());
        if (configuredPub != null && !configuredPub.toLowerCase().equals(derived)) {
            throw new IllegalStateException("his.security.sm2.public-key 与 private-key 不是同一对："
                    + "前端会拿错公钥加密，登录密码必然解密失败");
        }
        this.privateKeyHex = prv.toLowerCase();
        this.publicKeyHex = (configuredPub == null ? derived : configuredPub.toLowerCase());
        this.keyId = DigestUtil.sha256Hex(this.publicKeyHex).substring(0, 16);
        log.info("[登录加密] SM2 就绪，keyId={}，公钥={}...", keyId, publicKeyHex.substring(0, 16));
    }

    /**
     * 解密前端传来的口令密文。
     *
     * @param cipherHex sm-crypto 的 {@code doEncrypt} 输出（十六进制，不带 04 前缀）
     * @return 明文口令
     */
    public String decrypt(String cipherHex) {
        ensureInit();
        if (!TextUtil.hasText(cipherHex)) {
            throw new BusinessException("登录密码不能为空");
        }
        String cipher = cipherHex.trim();
        if (!HEX.matcher(cipher).matches()
                || cipher.length() % 2 != 0
                || cipher.length() < MIN_CIPHER_HEX_LEN
                || cipher.length() > MAX_CIPHER_HEX_LEN) {
            throw new BusinessException("登录密码未加密传输，已被拒绝，请刷新页面后重试");
        }

        String fullHex = C1_PREFIX + cipher;
        try {
            SM2 sm2 = new SM2(privateKeyHex, publicKeyHex);
            sm2.setMode(SM2Engine.Mode.C1C3C2);
            byte[] plain = sm2.decrypt(HexUtil.decodeHex(fullHex), KeyType.PrivateKey);
            if (plain == null || plain.length == 0) {
                throw new BusinessException("登录密码密文解析失败，请刷新页面后重试");
            }
            String password = new String(plain, StandardCharsets.UTF_8);
            if (password.isEmpty()) {
                throw new BusinessException("登录密码密文解析失败，请刷新页面后重试");
            }
            return password;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("[登录加密] SM2 解密失败，keyId={}，密文长度={}，原因={}（多半是公钥已轮换，前端需重拉）",
                    keyId, cipher.length(), e.getMessage());
            throw new BusinessException("登录密码密文解析失败，请刷新页面后重试");
        }
    }

}
