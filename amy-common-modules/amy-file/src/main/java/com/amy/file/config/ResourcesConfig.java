package com.amy.file.config;

import java.io.File;
import com.amy.common.core.utils.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 静态资源映射配置。
 *
 * <p>映射路径完全由 Nacos {@code file.prefix} 决定：改配置即可换前缀，
 * 没有第二处硬编码路径。上传接口返回的 key 也用同一个前缀，二者天然对齐。</p>
 *
 * @author amy
 */
@Configuration
public class ResourcesConfig implements WebMvcConfigurer
{
    /**
     * 上传文件存储在本地的根路径
     */
    @Value("${file.path}")
    private String localFilePath;

    /**
     * 资源映射路径前缀（配置 file.prefix）
     */
    @Value("${file.prefix}")
    public String localFilePrefix;

    /**
     * 历史文件 key 前缀（逗号分隔，如 /upload）。只用于只读静态映射，
     * 上传返回值与删除路径解析仍只认 file.prefix。留空即不启用兼容。
     */
    @Value("${file.legacy-prefixes:}")
    private String legacyPrefixes;

    /**
     * 历史文件所在目录（同一台服务器上的另一个存储目录）。留空即不启用兼容。
     */
    @Value("${file.legacy-path:}")
    private String legacyPath;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry)
    {
        /** 本地文件上传路径 */
        String location = "file:" + localFilePath + File.separator;
        registry.addResourceHandler(localFilePrefix + "/**").addResourceLocations(location);

        /** 历史文件只读映射：旧 key 前缀 -> 旧存储目录，不动库、不动前端 */
        if (StringUtils.hasText(legacyPrefixes) && StringUtils.hasText(legacyPath))
        {
            String legacyLocation = "file:" + legacyPath.trim() + File.separator;
            for (String item : legacyPrefixes.split(","))
            {
                String prefix = normalizePrefix(item);
                if (StringUtils.hasText(prefix))
                {
                    registry.addResourceHandler(prefix + "/**").addResourceLocations(legacyLocation);
                }
            }
        }
    }

    /** 规整前缀：保证以 / 开头、不以 / 结尾，和 LocalSysFileServiceImpl#keyPrefix 保持一致 */
    private String normalizePrefix(String raw)
    {
        String prefix = raw == null ? "" : raw.trim();
        if (StringUtils.isEmpty(prefix))
        {
            return "";
        }
        if (!prefix.startsWith("/"))
        {
            prefix = "/" + prefix;
        }
        while (prefix.endsWith("/") && prefix.length() > 1)
        {
            prefix = prefix.substring(0, prefix.length() - 1);
        }
        return prefix;
    }
    
    /**
     * 开启跨域
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping(localFilePrefix + "/**")
                // 设置允许跨域请求的域名
                .allowedOrigins("*")
                // 设置允许的方法
                .allowedMethods("GET");
    }
}
