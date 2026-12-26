package com.amy.shopadmin.common;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 会员端二维码工具，对齐 Tigshop {@code app/api/controller/common/Util.php}
 * 与 {@code WechatOAuthService::getMiniCode}：
 * <ul>
 *     <li>{@code common/util/qrCode}：按 url 生成 PNG 二维码，返回 {@code data:image/png;base64,...}</li>
 *     <li>{@code common/util/miniCode}：调用微信 {@code wxa/getwxacodeunlimit} 生成小程序码，
 *     返回 {@code data:image/jpeg;base64,...}（与前端 {@code slice(22)} 约定一致）</li>
 * </ul>
 */
@RequiredArgsConstructor
@Component
public class ShopQrCodeService {

    private static final ObjectMapper JSON = new ObjectMapper();
    /** 小程序码 base64 前缀，长度固定 22，前端按 slice(22) 还原 base64 */
    private static final String MINI_CODE_PREFIX = "data:image/jpeg;base64,";
    private static final int QR_SIZE = 300;

    private final ShopConfigStore configStore;

    @Value("${shop.wechat-api-base:https://api.weixin.qq.com}")
    private String wechatApiBase;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private record CachedToken(String token, long expireAt) {
    }

    private final Map<String, CachedToken> tokenCache = new ConcurrentHashMap<>();

    /** 生成普通二维码（PNG data URI） */
    public String qrCode(String url) {
        if (url == null || url.trim().isEmpty()) {
            throw new IllegalArgumentException("url不能为空");
        }
        try {
            Map<EncodeHintType, Object> hints = new LinkedHashMap<>();
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.MARGIN, 1);
            BitMatrix matrix = new MultiFormatWriter().encode(url.trim(), BarcodeFormat.QR_CODE, QR_SIZE, QR_SIZE, hints);
            int width = matrix.getWidth();
            int height = matrix.getHeight();
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    image.setRGB(x, y, matrix.get(x, y) ? 0xFF000000 : 0xFFFFFFFF);
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("二维码生成失败：" + e.getMessage(), e);
        }
    }

    /**
     * 生成小程序码（对应 WechatOAuthService::getMiniCode）：
     * scene 固定 {@code id=<productId>}，page 为当前页面路由（去掉开头斜杠）。
     */
    public String miniCode(String path, int productId) {
        String appId = trim(configStore.raw("wechatMiniProgramAppId"));
        String secret = trim(configStore.raw("wechatMiniProgramSecret"));
        if (appId.isEmpty() || secret.isEmpty()) {
            throw new IllegalStateException("请先填写小程序appId和secret并保存");
        }
        String page = path == null ? "" : path.trim();
        while (page.startsWith("/")) page = page.substring(1);
        String token = miniProgramAccessToken(appId, secret);
        String url = trimSlash(wechatApiBase) + "/wxa/getwxacodeunlimit?access_token=" + enc(token);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("page", page);
        payload.put("scene", "id=" + productId);
        try {
            String body = JSON.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<byte[]> response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
            byte[] bytes = response.body();
            int status = response.statusCode();
            if (status / 100 != 2 || bytes == null || bytes.length == 0) {
                throw new IllegalStateException("生成小程序码失败");
            }
            int first = firstNonWhitespace(bytes);
            if (first >= 0 && bytes[first] == '{') {
                Map<String, Object> error = JSON.readValue(new String(bytes, StandardCharsets.UTF_8),
                        new TypeReference<LinkedHashMap<String, Object>>() {
                        });
                Object errmsg = error.get("errmsg");
                Object errcode = error.get("errcode");
                throw new IllegalStateException(errmsg == null ? "生成小程序码失败(" + errcode + ")" : String.valueOf(errmsg));
            }
            return MINI_CODE_PREFIX + Base64.getEncoder().encodeToString(bytes);
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e.getMessage() == null ? "生成小程序码失败" : e.getMessage(), e);
        }
    }

    private String miniProgramAccessToken(String appId, String secret) {
        String cacheKey = appId + ":" + secret.hashCode();
        long now = System.currentTimeMillis();
        CachedToken cached = tokenCache.get(cacheKey);
        if (cached != null && cached.expireAt() > now) {
            return cached.token();
        }
        String url = trimSlash(wechatApiBase) + "/cgi-bin/token?grant_type=client_credential"
                + "&appid=" + enc(appId) + "&secret=" + enc(secret);
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(6))
                    .GET().build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            Map<String, Object> map = JSON.readValue(response.body(),
                    new TypeReference<LinkedHashMap<String, Object>>() {
                    });
            Object token = map.get("access_token");
            if (token != null && !String.valueOf(token).isEmpty()) {
                long expiresIn = 7200;
                Object expires = map.get("expires_in");
                if (expires != null) {
                    try {
                        expiresIn = Long.parseLong(String.valueOf(expires));
                    } catch (NumberFormatException ignored) {
                        // 默认 7200 秒
                    }
                }
                long expireAt = now + Math.max(60, expiresIn - 300) * 1000L;
                tokenCache.put(cacheKey, new CachedToken(String.valueOf(token), expireAt));
                return String.valueOf(token);
            }
            Object errmsg = map.get("errmsg");
            throw new IllegalStateException(errmsg == null ? "获取微信access_token失败" : String.valueOf(errmsg));
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e.getMessage() == null ? "获取微信access_token失败" : e.getMessage(), e);
        }
    }

    private static int firstNonWhitespace(byte[] bytes) {
        for (int i = 0; i < bytes.length; i++) {
            byte b = bytes[i];
            if (b != ' ' && b != '\n' && b != '\r' && b != '\t') return i;
        }
        return -1;
    }

    private static String enc(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String trimSlash(String value) {
        String v = trim(value);
        while (v.endsWith("/")) v = v.substring(0, v.length() - 1);
        return v;
    }
}
