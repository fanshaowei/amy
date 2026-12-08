package com.amy.sunpalaceartspace.domain.req;

import com.amy.sunpalaceartspace.constant.MiniStyleConstant;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 小程序主题配置保存参数
 *
 * <p>四个字段均为 hex 颜色，非法值由 Bean Validation 拦截，不会写库。
 * 正则统一在 {@link MiniStyleConstant} 维护，避免与读取端校验漂移。</p>
 *
 * @author amy
 */
@Data
public class MinaAppStyleReq {
    /** 主色 */
    @NotBlank(message = "主色不能为空")
    @Pattern(regexp = MiniStyleConstant.HEX_COLOR_PATTERN, message = "主色必须为 #RGB / #RRGGBB / #RRGGBBAA 格式")
    private String primary;

    /** 浅主色（渐变终点） */
    @NotBlank(message = "浅主色不能为空")
    @Pattern(regexp = MiniStyleConstant.HEX_COLOR_PATTERN, message = "浅主色必须为 #RGB / #RRGGBB / #RRGGBBAA 格式")
    private String primaryLight;

    /** 原生导航栏背景色（同时作用于底部 tabBar） */
    @NotBlank(message = "导航栏背景色不能为空")
    @Pattern(regexp = MiniStyleConstant.HEX_COLOR_PATTERN, message = "导航栏背景色必须为 #RGB / #RRGGBB / #RRGGBBAA 格式")
    private String navBackground;

    /** tabBar 选中色 */
    @NotBlank(message = "tabBar 选中色不能为空")
    @Pattern(regexp = MiniStyleConstant.HEX_COLOR_PATTERN, message = "tabBar 选中色必须为 #RGB / #RRGGBB / #RRGGBBAA 格式")
    private String tabSelectedColor;

    /** 卡片基准色（深色卡片/弹层由此派生） */
    @NotBlank(message = "卡片底色不能为空")
    @Pattern(regexp = MiniStyleConstant.HEX_COLOR_PATTERN, message = "卡片底色必须为 #RGB / #RRGGBB / #RRGGBBAA 格式")
    private String cardBackground;

    /**
     * 纹章 / logo 图片地址；留空表示不显示纹章。
     * 不校验格式：既可能是文件资源 key（如 file/2026/12/03/logo.png），也可能是完整 URL。
     */
    @Size(max = 512, message = "纹章图片地址不能超过 512 字符")
    private String emblemSrc;
}
