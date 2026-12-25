package com.amy.shopadmin.service;

import com.amy.shopadmin.config.ShopConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.Random;

/**
 * 会员端图片上传：本地落盘，访问走 {@code /api/common/upload/**}。
 *
 * <p>对齐 Tigshop {@code app/service/admin/image/Image.php}：
 * 存储路径 {@code img/<node>/yyyyMM/<秒级时间戳+18位随机>.<ext>}，
 * 仅允许图片后缀（jpg/jpeg/png/gif/webp/tif），返回完整访问地址（域名取 {@code shop.file-server-domain}）。</p>
 */
@RequiredArgsConstructor
@Service
public class ShopUploadService {

    /** 对齐 PHP Image::$image_ext */
    private static final Set<String> IMAGE_EXT = Set.of("jpg", "jpeg", "png", "gif", "webp", "tif");
    private static final String URL_PATH_PREFIX = "/api/common/upload/";
    private static final String RANDOM_CHARS = "1234567890abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";

    private final ShopConfig shopConfig;

    /** 本地上传根目录，默认工作目录下 uploads，可通过 shop.upload-dir 覆盖 */
    @Value("${shop.upload-dir:uploads}")
    private String uploadDir;

    public record Uploaded(String key, String url, String name) {
    }

    /** 保存图片并返回访问地址；参数不合法抛出 IllegalArgumentException */
    public Uploaded upload(MultipartFile file, String node) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("图片上传错误！");
        }
        String ext = extension(file.getOriginalFilename());
        if (ext == null || !IMAGE_EXT.contains(ext)) {
            throw new IllegalArgumentException("上传文件类型错误");
        }
        String month = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        String fileName = System.currentTimeMillis() / 1000 + randomCode(18) + "." + ext;
        String key = "img/" + node + "/" + month + "/" + fileName;

        Path base = baseDir();
        Path target = base.resolve(key).normalize();
        if (!target.startsWith(base)) {
            throw new IllegalArgumentException("图片上传错误！");
        }
        try {
            Files.createDirectories(target.getParent());
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("图片保存失败：" + e.getMessage(), e);
        }
        String domain = shopConfig.getFileServerDomain() == null ? "" : shopConfig.getFileServerDomain().trim();
        if (domain.endsWith("/")) {
            domain = domain.substring(0, domain.length() - 1);
        }
        return new Uploaded(key, domain + URL_PATH_PREFIX + key, originName(file.getOriginalFilename()));
    }

    /** 解析相对 key 对应的本机文件，非法路径/越界返回 null */
    public Path resolve(String key) {
        if (key == null || key.isBlank() || key.contains("..") || key.startsWith("/")) {
            return null;
        }
        Path base = baseDir();
        Path target = base.resolve(key).normalize();
        return target.startsWith(base) ? target : null;
    }

    /** 对外存储根域名（对齐 uploadImg 返回的 storage_url） */
    public String storageUrl() {
        String domain = shopConfig.getFileServerDomain() == null ? "" : shopConfig.getFileServerDomain().trim();
        return domain.endsWith("/") ? domain : domain + "/";
    }

    private Path baseDir() {
        return Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    private static String extension(String filename) {
        if (filename == null) return null;
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) return null;
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String originName(String filename) {
        if (filename == null) return "";
        int slash = Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\'));
        String name = slash >= 0 ? filename.substring(slash + 1) : filename;
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static String randomCode(int len) {
        StringBuilder sb = new StringBuilder(len);
        Random random = new Random();
        for (int i = 0; i < len; i++) {
            sb.append(RANDOM_CHARS.charAt(random.nextInt(RANDOM_CHARS.length())));
        }
        return sb.toString();
    }
}
