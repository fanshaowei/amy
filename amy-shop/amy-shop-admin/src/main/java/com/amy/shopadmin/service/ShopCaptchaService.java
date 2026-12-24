package com.amy.shopadmin.service;

import com.amy.common.redis.service.RedisService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 行为验证码（滑块拼图 blockPuzzle），对齐 Tigshop 原版 Fastknife\Service\BlockPuzzleCaptchaService。
 *
 * <p>流程与 PHP 一致：
 * <ol>
 *   <li>{@link #create()}：从底图随机切出滑块模板，返回 originalImageBase64 / jigsawImageBase64 /
 *       secretKey / token（token 与正确坐标缓存 5 分钟）；</li>
 *   <li>{@link #check(String, String)}：前端 pointJson = AES(JSON({x,y}), secretKey)，校验通过后
 *       缓存 encryptCode = AES(token + "---" + pointJson明文, secretKey)；</li>
 *   <li>{@link #verifyToken(String)}：发短信/登录前用 encryptCode 二次校验并销毁缓存。</li>
 * </ol>
 * 素材与 PHP 原版一致：310x155 底图 + 47x155 滑块模板（resources/captcha）。
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class ShopCaptchaService {

    private final RedisService redisService;

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String ORIGIN_KEY = "shop:captcha:origin:";
    private static final String VERIFIED_KEY = "shop:captcha:verified:";
    private static final int DEFAULT_OFFSET = 10;
    private static final int WHITE = 0xFFFFFFFF;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Value("${shop.captcha.ttl-seconds:300}")
    private long ttlSeconds;

    @Value("${shop.captcha.offset:" + DEFAULT_OFFSET + "}")
    private int faultOffset;

    private volatile List<BufferedImage> backgrounds;
    private volatile List<BufferedImage> templates;

    /**
     * 生成一张滑块验证码，返回字段对齐 PHP：originalImageBase64 / jigsawImageBase64 / secretKey / token。
     * 返回的 Map key 直接用下划线命名，由 ApiResponseAdvice 统一转 camelCase。
     */
    public Map<String, Object> create() {
        ensureAssets();
        BufferedImage background = backgrounds.get(RANDOM.nextInt(backgrounds.size()));
        BufferedImage template = templates.get(RANDOM.nextInt(templates.size()));

        BufferedImage outBg = copyOf(background, BufferedImage.TYPE_INT_ARGB);
        BufferedImage outTpl = new BufferedImage(template.getWidth(), template.getHeight(), BufferedImage.TYPE_INT_ARGB);

        int bgWidth = outBg.getWidth();
        int tplWidth = template.getWidth();
        int tplHeight = template.getHeight();
        // 原版：偏移量 = 底图右半区随机 + 模板宽度范围（初始偏移让模板位于背景右半部分）
        int half = bgWidth / 2;
        int offsetX = half + RANDOM.nextInt(Math.max(1, bgWidth - half - tplWidth));

        int pointX = -1;
        for (int x = 0; x < tplWidth; x++) {
            for (int y = 0; y < tplHeight; y++) {
                boolean opacity = alpha(template.getRGB(x, y)) > 127;
                int bgX = x + offsetX;
                int bgY = y;
                if (opacity) {
                    if (pointX < 0) {
                        pointX = bgX;
                    }
                    int blur = blurColor(outBg, bgX, bgY);
                    outBg.setRGB(bgX, bgY, blur);
                    // 抠出的滑块像素 = 背景（模糊后）对应点，PNG 输出不透明
                    outTpl.setRGB(x, y, 0xFF000000 | (blur & 0x00FFFFFF));
                }
                if (isBoundary(template, opacity, x, y)) {
                    outBg.setRGB(bgX, bgY, WHITE);
                    outTpl.setRGB(x, y, WHITE);
                }
            }
        }
        if (pointX < 0) {
            pointX = offsetX;
        }

        String secretKey = randomKey(16);
        String token = UUID.randomUUID().toString().replace("-", "");
        Map<String, Object> cache = new LinkedHashMap<>();
        cache.put("secretKey", secretKey);
        cache.put("x", pointX);
        cache.put("y", 5);
        cacheJson(ORIGIN_KEY + token, cache, ttlSeconds);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("original_image_base64", encodePng(outBg));
        data.put("jigsaw_image_base64", encodePng(outTpl));
        data.put("secret_key", secretKey);
        data.put("token", token);
        return data;
    }

    /**
     * 一次验证：校验坐标并在缓存中登记 encryptCode（供后续 verifyToken 二次验证）。
     * 失败会删除 token 缓存（与 PHP check() 抛异常时 delete 一致）。
     */
    public boolean check(String token, String pointJson) {
        if (token == null || token.isEmpty() || pointJson == null || pointJson.isEmpty()) {
            return false;
        }
        String cached = redisService.getCacheObject(ORIGIN_KEY + token);
        if (cached == null) {
            return false;
        }
        try {
            JsonNode origin = JSON.readTree(cached);
            String secretKey = origin.path("secretKey").asText();
            String plain = aesDecrypt(pointJson, secretKey);
            JsonNode point = JSON.readTree(plain);
            double targetX = point.path("x").asDouble(Double.NaN);
            double targetY = point.path("y").asDouble(Double.NaN);
            if (Double.isNaN(targetX) || Double.isNaN(targetY)
                    || Math.abs(origin.path("x").asDouble() - targetX) > faultOffset
                    || Math.abs(origin.path("y").asDouble() - targetY) > 0.001) {
                redisService.deleteObject(ORIGIN_KEY + token);
                return false;
            }
            String encryptCode = aesEncrypt(token + "---" + plain, secretKey);
            Map<String, Object> verified = new LinkedHashMap<>();
            verified.put("token", token);
            verified.put("point", pointJson);
            cacheJson(VERIFIED_KEY + encryptCode, verified, ttlSeconds);
            return true;
        } catch (Exception e) {
            redisService.deleteObject(ORIGIN_KEY + token);
            return false;
        }
    }

    /**
     * 二次验证（对齐 verificationByEncryptCode）：校验并销毁 encryptCode / token 缓存。
     * encryptCode 即前端提交的 verifyToken。
     */
    public boolean verifyToken(String encryptCode) {
        if (encryptCode == null || encryptCode.isEmpty()) {
            return false;
        }
        String cached = redisService.getCacheObject(VERIFIED_KEY + encryptCode);
        if (cached == null) {
            return false;
        }
        String token = null;
        try {
            JsonNode verified = JSON.readTree(cached);
            token = verified.path("token").asText(null);
            if (token == null || token.isEmpty()) {
                return false;
            }
            return check(token, verified.path("point").asText());
        } catch (Exception e) {
            log.debug("captcha verify error", e);
            return false;
        } finally {
            redisService.deleteObject(VERIFIED_KEY + encryptCode);
            if (token != null) {
                redisService.deleteObject(ORIGIN_KEY + token);
            }
        }
    }

    private void cacheJson(String key, Object value, long ttl) {
        try {
            redisService.setCacheObject(key, JSON.writeValueAsString(value), ttl, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException("captcha cache error", e);
        }
    }

    private synchronized void ensureAssets() {
        if (backgrounds != null && templates != null) {
            return;
        }
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        List<BufferedImage> bg = loadImages(resolver, "classpath*:captcha/original/*.png");
        List<BufferedImage> tpl = loadImages(resolver, "classpath*:captcha/slidingBlock/*.png");
        if (bg.isEmpty() || tpl.isEmpty()) {
            throw new IllegalStateException("captcha image resources missing");
        }
        backgrounds = bg;
        templates = tpl;
    }

    private List<BufferedImage> loadImages(PathMatchingResourcePatternResolver resolver, String pattern) {
        List<BufferedImage> list = new ArrayList<>();
        try {
            Resource[] resources = resolver.getResources(pattern);
            List<Resource> sorted = new ArrayList<>(List.of(resources));
            sorted.sort(Comparator.comparing(r -> String.valueOf(r.getFilename())));
            for (Resource r : sorted) {
                try (InputStream in = r.getInputStream()) {
                    BufferedImage img = ImageIO.read(in);
                    if (img != null) {
                        list.add(img);
                    }
                }
            }
        } catch (Exception e) {
            log.error("load captcha images failed: {}", pattern, e);
        }
        return list;
    }

    private static BufferedImage copyOf(BufferedImage src, int type) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), type);
        Graphics2D g = out.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    private static int alpha(int argb) {
        return (argb >>> 24) & 0xFF;
    }

    /** 与 PHP ImageVo::getBlurValue 一致：取周围 8 邻域像素均值（越界跳过） */
    private static int blurColor(BufferedImage img, int x, int y) {
        int[][] offsets = {{0, 1}, {0, -1}, {1, 0}, {-1, 0}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        long r = 0, g = 0, b = 0, a = 0;
        int n = 0;
        int w = img.getWidth();
        int h = img.getHeight();
        for (int[] o : offsets) {
            int px = x + o[0];
            int py = y + o[1];
            if (px < 0 || px >= w || py < 0 || py >= h) {
                continue;
            }
            int c = img.getRGB(px, py);
            r += (c >> 16) & 0xFF;
            g += (c >> 8) & 0xFF;
            b += c & 0xFF;
            a += (c >>> 24) & 0xFF;
            n++;
        }
        if (n == 0) {
            return img.getRGB(x, y);
        }
        return (int) ((a / n) << 24 | (r / n) << 16 | (g / n) << 8 | (b / n));
    }

    /** 与 PHP TemplateVo::isBoundary 一致：与右/下像素透明度不同即边界 */
    private static boolean isBoundary(BufferedImage tpl, boolean opacity, int x, int y) {
        int w = tpl.getWidth();
        int h = tpl.getHeight();
        if (x >= w - 1 || y >= h - 1) {
            return false;
        }
        boolean right = alpha(tpl.getRGB(x + 1, y)) > 127;
        boolean down = alpha(tpl.getRGB(x, y + 1)) > 127;
        return opacity && !right || !opacity && right || opacity && !down || !opacity && down;
    }

    private static String encodePng(BufferedImage img) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(img, "png", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception e) {
            throw new IllegalStateException("encode captcha image failed", e);
        }
    }

    private static String randomKey(int len) {
        String chars = "ABCDEFGHJKMNPQRSTWXYZabcdefhijkmnprstwxyz2345678";
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            sb.append(chars.charAt(RANDOM.nextInt(chars.length())));
        }
        return sb.toString();
    }

    /** AES-128-ECB / PKCS5Padding + Base64，与 uniapp utils/crypto.ts aesEncrypt 一致 */
    public static String aesEncrypt(String data, String key) {
        try {
            Cipher cipher = Cipher.getInstance("AES/ECB/PKCS5Padding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "AES"));
            return Base64.getEncoder().encodeToString(cipher.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("aes encrypt failed", e);
        }
    }

    public static String aesDecrypt(String base64, String key) {
        try {
            Cipher cipher = Cipher.getInstance("AES/ECB/PKCS5Padding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "AES"));
            return new String(cipher.doFinal(Base64.getDecoder().decode(base64.trim())), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("aes decrypt failed", e);
        }
    }
}
