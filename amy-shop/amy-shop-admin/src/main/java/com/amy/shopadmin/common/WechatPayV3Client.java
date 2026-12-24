package com.amy.shopadmin.common;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 微信支付 API v3 客户端（对齐 Tigshop PHP WechatPayService + easywechat）：
 * 商户私钥/证书取自 AdminSystemSettingController#uploadFile 的 shop.cert-dir（apiclient_key.pem / apiclient_cert.pem），
 * 回调报文 AES-256-GCM 用 config.wechatPayKey（APIv3 密钥）解密。
 *
 * <p>报错文案与 PHP 一致：下单失败统一 {@code 支付发起失败：xxx}。</p>
 */
@Component
@RequiredArgsConstructor
public class WechatPayV3Client {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String CHARS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    private final ShopConfigStore configStore;

    @Value("${shop.cert-dir:./uploads/cert}")
    private String certDir;

    @Value("${shop.wechat-pay-api-base:https://api.mch.weixin.qq.com}")
    private String payApiBase;

    @Value("${shop.wechat-api-base:https://api.weixin.qq.com}")
    private String wechatApiBase;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    // ==================== 小程序 code2session ====================

    /** 对齐 WechatOAuthService::getMiniOpenid（经 MiniWechatService::codeToSession） */
    public String codeToOpenid(String code) {
        String appId = configStore.raw("wechatMiniProgramAppId");
        String secret = configStore.raw("wechatMiniProgramSecret");
        if (isBlank(appId) || isBlank(secret)) {
            throw new IllegalStateException("请先填写小程序appId和secret并保存");
        }
        String url = trimSlash(wechatApiBase) + "/sns/jscode2session?appid=" + enc(appId)
                + "&secret=" + enc(secret) + "&js_code=" + enc(code) + "&grant_type=authorization_code";
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(5))
                    .GET().build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            Map<String, Object> map = JSON.readValue(resp.body(), new TypeReference<LinkedHashMap<String, Object>>() {
            });
            Object openid = map.get("openid");
            if (openid != null && !String.valueOf(openid).isEmpty()) return String.valueOf(openid);
            Object errmsg = map.get("errmsg");
            if (errmsg != null && !String.valueOf(errmsg).isEmpty()) {
                throw new IllegalStateException(String.valueOf(errmsg));
            }
            return "";
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e.getMessage() == null ? "微信授权失败" : e.getMessage());
        }
    }

    // ==================== 下单（对应 WechatPayService::pay） ====================

    /** type=wechat + clientType: wechat(公众号JSAPI) / miniProgram(小程序) / h5 / app / pc(扫码) */
    public Map<String, Object> wechatPay(String payType, String outTradeNo, BigDecimal amount,
                                         String openid, String notifyUrl, String clientIp) {
        String appId;
        switch (payType) {
            case "pc", "h5", "wechat" -> appId = configStore.raw("wechatAppId");
            case "miniProgram" -> appId = configStore.raw("wechatMiniProgramAppId");
            case "app" -> appId = configStore.raw("wechatPayAppId");
            default -> throw new IllegalStateException("#无效支付类型");
        }
        try {
            switch (payType) {
                case "wechat":
                case "miniProgram": {
                    if (isBlank(openid)) throw new IllegalStateException("openid不能为空！");
                    Map<String, Object> res = jsapiPrepay(appId, outTradeNo, amount, openid, notifyUrl);
                    String prepayId = str(res.get("prepay_id"));
                    if (isBlank(prepayId)) throw new IllegalStateException(str(res.get("message")));
                    return buildBridgeConfig(prepayId, appId);
                }
                case "h5": {
                    Map<String, Object> res = h5Prepay(appId, outTradeNo, amount, notifyUrl, clientIp);
                    String url = str(res.get("h5_url"));
                    if (isBlank(url)) throw new IllegalStateException("支付唤起失败！");
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("url", url);
                    return out;
                }
                case "app": {
                    Map<String, Object> res = appPrepay(appId, outTradeNo, amount, notifyUrl);
                    String prepayId = str(res.get("prepay_id"));
                    if (isBlank(prepayId)) throw new IllegalStateException(str(res.get("message")));
                    return buildAppConfig(prepayId, appId);
                }
                case "pc": {
                    Map<String, Object> res = nativePrepay(appId, outTradeNo, amount, notifyUrl);
                    Map<String, Object> out = new LinkedHashMap<>();
                    res.forEach(out::put);
                    return out;
                }
                default:
                    throw new IllegalStateException("#无效支付类型");
            }
        } catch (IllegalStateException e) {
            String msg = e.getMessage() == null ? "" : e.getMessage();
            if (msg.startsWith("支付发起失败：") || "#".equals(msg.substring(0, Math.min(1, msg.length())))) {
                throw e;
            }
            throw new IllegalStateException("支付发起失败：" + msg);
        } catch (Exception e) {
            throw new IllegalStateException("支付发起失败：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        }
    }

    private Map<String, Object> jsapiPrepay(String appId, String outTradeNo, BigDecimal amount,
                                           String openid, String notifyUrl) {
        Map<String, Object> body = basePrepayBody(appId, outTradeNo, amount, notifyUrl);
        Map<String, Object> payer = new LinkedHashMap<>();
        if (isSpMode()) payer.put("sp_openid", openid);
        else payer.put("openid", openid);
        body.put("payer", payer);
        return post("/v3/pay/transactions/jsapi", body);
    }

    private Map<String, Object> h5Prepay(String appId, String outTradeNo, BigDecimal amount,
                                        String notifyUrl, String clientIp) {
        Map<String, Object> body = basePrepayBody(appId, outTradeNo, amount, notifyUrl);
        Map<String, Object> scene = new LinkedHashMap<>();
        scene.put("payer_client_ip", clientIp == null || clientIp.isBlank() ? "127.0.0.1" : clientIp);
        Map<String, Object> h5 = new LinkedHashMap<>();
        h5.put("type", "Wap");
        scene.put("h5_info", h5);
        body.put("scene_info", scene);
        return post("/v3/pay/transactions/h5", body);
    }

    private Map<String, Object> appPrepay(String appId, String outTradeNo, BigDecimal amount, String notifyUrl) {
        Map<String, Object> body = basePrepayBody(appId, outTradeNo, amount, notifyUrl);
        return post("/v3/pay/transactions/app", body);
    }

    private Map<String, Object> nativePrepay(String appId, String outTradeNo, BigDecimal amount, String notifyUrl) {
        Map<String, Object> body = basePrepayBody(appId, outTradeNo, amount, notifyUrl);
        return post("/v3/pay/transactions/native", body);
    }

    /** 对齐 WechatPayService::getPayData */
    private Map<String, Object> basePrepayBody(String appId, String outTradeNo, BigDecimal amount, String notifyUrl) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (isSpMode()) {
            body.put("sp_appid", appId);
            body.put("sp_mchid", configStore.raw("wechatPayMchid"));
            body.put("sub_mchid", configStore.raw("wechatPaySubMchid"));
        } else {
            body.put("mchid", configStore.raw("wechatPayMchid"));
            body.put("appid", appId);
        }
        body.put("out_trade_no", outTradeNo);
        body.put("description", "商品购买");
        body.put("notify_url", notifyUrl);
        Map<String, Object> amt = new LinkedHashMap<>();
        amt.put("total", amount == null ? 0 : amount.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).intValue());
        amt.put("currency", "CNY");
        body.put("amount", amt);
        return body;
    }

    /** 服务商模式：wechatMchidType=2 且 wechatPaySubMchid 非空 */
    private boolean isSpMode() {
        String type = configStore.raw("wechatMchidType");
        String sub = configStore.raw("wechatPaySubMchid");
        return "2".equals(type == null ? "" : type.trim()) && !isBlank(sub);
    }

    /** 对齐 easywechat Utils::buildBridgeConfig（公众号/小程序） */
    private Map<String, Object> buildBridgeConfig(String prepayId, String appId) throws Exception {
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String nonceStr = randomStr(32);
        String pkg = "prepay_id=" + prepayId;
        String message = appId + "\n" + timestamp + "\n" + nonceStr + "\n" + pkg + "\n";
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("appId", appId);
        out.put("timeStamp", timestamp);
        out.put("nonceStr", nonceStr);
        out.put("package", pkg);
        out.put("signType", "RSA");
        out.put("paySign", rsaSign(message));
        return out;
    }

    /** 对齐 easywechat Utils::buildAppConfig + WechatPayService::buildAppPayData */
    private Map<String, Object> buildAppConfig(String prepayId, String appId) throws Exception {
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String nonceStr = randomStr(32);
        String message = appId + "\n" + timestamp + "\n" + nonceStr + "\n" + prepayId + "\n";
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("appId", appId);
        out.put("nonceStr", nonceStr);
        out.put("package", "Sign=WXPay");
        out.put("partnerId", configStore.raw("wechatPayMchid"));
        out.put("prepayId", prepayId);
        out.put("timeStamp", timestamp);
        out.put("sign", rsaSign(message));
        return out;
    }

    // ==================== 查单与回调 ====================

    /** 对齐 WechatPayService::queryOrderPay */
    public Map<String, Object> queryByOutTradeNo(String outTradeNo) {
        String mchid = configStore.raw("wechatPayMchid");
        String path = "/v3/pay/transactions/out-trade-no/" + outTradeNo + "?mchid=" + enc(mchid);
        return request("GET", path, null);
    }

    /** 对齐 WechatPayService::decryptToString：AES-256-GCM，密钥为 APIv3 密钥 */
    public String decryptResource(String associatedData, String nonce, String ciphertext) {
        try {
            String key = configStore.raw("wechatPayKey");
            if (key == null || key.getBytes(StandardCharsets.UTF_8).length != 32) {
                throw new IllegalStateException("微信支付APIv3密钥长度必须为32位");
            }
            byte[] data = Base64.getDecoder().decode(ciphertext);
            if (data.length <= 16) throw new IllegalStateException("回调密文解析失败");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE,
                    new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "AES"),
                    new GCMParameterSpec(128, nonce.getBytes(StandardCharsets.UTF_8)));
            if (associatedData != null && !associatedData.isEmpty()) {
                cipher.updateAAD(associatedData.getBytes(StandardCharsets.UTF_8));
            }
            return new String(cipher.doFinal(data), StandardCharsets.UTF_8);
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e.getMessage() == null ? "回调密文解析失败" : e.getMessage());
        }
    }

    // ==================== HTTP + 签名 ====================

    private Map<String, Object> post(String path, Map<String, Object> body) {
        try {
            return request("POST", path, JSON.writeValueAsString(body));
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    private Map<String, Object> request(String method, String pathAndQuery, String body) {
        try {
            String mchid = configStore.raw("wechatPayMchid");
            if (isBlank(mchid)) throw new IllegalStateException("商户号未配置");
            long ts = Instant.now().getEpochSecond();
            String nonce = randomStr(32);
            String payload = body == null ? "" : body;
            String message = method + "\n" + pathAndQuery + "\n" + ts + "\n" + nonce + "\n" + payload + "\n";
            String signature = rsaSign(message);
            String authorization = "WECHATPAY2-SHA256-RSA2048 mchid=\"" + mchid
                    + "\",nonce_str=\"" + nonce
                    + "\",signature=\"" + signature
                    + "\",timestamp=\"" + ts
                    + "\",serial_no=\"" + serialNo() + "\"";
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(trimSlash(payApiBase) + pathAndQuery))
                    .timeout(Duration.ofSeconds(5))
                    .header("Authorization", authorization)
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json");
            if ("GET".equals(method)) builder.GET();
            else builder.POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8));
            HttpResponse<String> resp = http.send(builder.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            Map<String, Object> map = new LinkedHashMap<>();
            String respBody = resp.body();
            if (respBody != null && !respBody.isBlank()) {
                try {
                    map = JSON.readValue(respBody, new TypeReference<LinkedHashMap<String, Object>>() {
                    });
                } catch (Exception ignored) {
                }
            }
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                String msg = map.get("message") != null ? String.valueOf(map.get("message")) : ("HTTP " + resp.statusCode());
                throw new IllegalStateException(msg);
            }
            return map;
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    private String rsaSign(String message) throws Exception {
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(loadPrivateKey());
        signer.update(message.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(signer.sign());
    }

    private PrivateKey loadPrivateKey() throws Exception {
        Path file = Paths.get(certDir).toAbsolutePath().normalize().resolve("apiclient_key.pem");
        if (!Files.exists(file)) throw new IllegalStateException("商户API私钥文件不存在（apiclient_key.pem）");
        String pem = Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("-----BEGIN [^-]+-----", "")
                .replaceAll("-----END [^-]+-----", "")
                .replaceAll("\\s", "");
        byte[] der = Base64.getDecoder().decode(pem);
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
    }

    /** 优先读商户证书序列号（easywechat Merchant::getSerialNo），缺失时回退配置 wechatPaySerialNo */
    private String serialNo() {
        Path file = Paths.get(certDir).toAbsolutePath().normalize().resolve("apiclient_cert.pem");
        if (Files.exists(file)) {
            try {
                CertificateFactory cf = CertificateFactory.getInstance("X.509");
                X509Certificate cert = (X509Certificate) cf.generateCertificate(
                        new ByteArrayInputStream(Files.readAllBytes(file)));
                return cert.getSerialNumber().toString(16).toUpperCase();
            } catch (Exception ignored) {
            }
        }
        String cfg = configStore.raw("wechatPaySerialNo");
        if (isBlank(cfg)) throw new IllegalStateException("商户证书序列号未配置");
        return cfg.trim();
    }

    public static String randomStr(int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) sb.append(CHARS.charAt(RANDOM.nextInt(CHARS.length())));
        return sb.toString();
    }

    private static String enc(String v) {
        return URLEncoder.encode(v == null ? "" : v, StandardCharsets.UTF_8);
    }

    private static String trimSlash(String v) {
        if (v == null) return "";
        return v.endsWith("/") ? v.substring(0, v.length() - 1) : v;
    }

    private static boolean isBlank(String v) {
        return v == null || v.trim().isEmpty();
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    @SuppressWarnings("unused")
    private static List<String> unused() {
        return new ArrayList<>();
    }
}
