package com.his.charge.support;

import com.his.common.exception.BusinessException;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * chaipay 协议签名工具（RSA2）。
 *
 * <p>待签串规则与支付宝一致：参数按 key 升序、剔除 sign 与 sign_type、空值不参与、k=v 用 & 连接。
 * 这套规则必须与 corridor 侧 ChaipaySign 逐字一致，否则两个系统各自都能自测通过、一联调就全挂。
 */
public final class ChaipaySigner {

    private static final String ALGORITHM = "SHA256withRSA";

    private ChaipaySigner() {
    }

    public static String canonical(Map<String, String> params) {
        return new TreeMap<>(params).entrySet().stream()
                .filter(e -> !"sign".equals(e.getKey()) && !"sign_type".equals(e.getKey()))
                .filter(e -> e.getValue() != null && !e.getValue().isBlank())
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining("&"));
    }

    public static String sign(Map<String, String> params, String privateKeyBase64) {
        try {
            Signature signer = Signature.getInstance(ALGORITHM);
            signer.initSign(privateKey(privateKeyBase64));
            signer.update(canonical(params).getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(signer.sign());
        } catch (Exception e) {
            throw new BusinessException("chaipay 签名失败：" + e.getMessage());
        }
    }

    public static boolean verify(Map<String, String> params, String publicKeyBase64) {
        String sign = params.get("sign");
        if (sign == null || sign.isBlank()) {
            return false;
        }
        try {
            Signature verifier = Signature.getInstance(ALGORITHM);
            verifier.initVerify(publicKey(publicKeyBase64));
            verifier.update(canonical(params).getBytes(StandardCharsets.UTF_8));
            return verifier.verify(Base64.getDecoder().decode(sign));
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * form 表单编码。签名里带 + / =，不编码会被服务端当空格解出来，验签必挂。
     */
    public static String toFormBody(Map<String, String> params) {
        return params.entrySet().stream()
                .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(e.getValue() == null ? "" : e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }

    private static PrivateKey privateKey(String base64) throws Exception {
        byte[] der = Base64.getDecoder().decode(base64.replaceAll("\\s+", ""));
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
    }

    private static PublicKey publicKey(String base64) throws Exception {
        byte[] der = Base64.getDecoder().decode(base64.replaceAll("\\s+", ""));
        return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
    }
}
