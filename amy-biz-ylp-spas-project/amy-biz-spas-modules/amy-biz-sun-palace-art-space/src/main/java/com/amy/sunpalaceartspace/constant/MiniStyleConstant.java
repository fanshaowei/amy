package com.amy.sunpalaceartspace.constant;

/**
 * 小程序主题样式配置常量
 *
 * <p>独立配置键 spas.mini.style，与后台 amy-ui 的 sys.style.settings 完全隔离。</p>
 *
 * @author amy
 */
public final class MiniStyleConstant {
    /** sys_config 中的配置键 */
    public static final String CONFIG_KEY = "spas.mini.style";

    /** 合法颜色：3 / 6 / 8 位 hex；8 位带 alpha，小程序原生 API 侧会截取为 6 位 */
    public static final String HEX_COLOR_PATTERN = "^#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$";

    private MiniStyleConstant() {
    }
}
