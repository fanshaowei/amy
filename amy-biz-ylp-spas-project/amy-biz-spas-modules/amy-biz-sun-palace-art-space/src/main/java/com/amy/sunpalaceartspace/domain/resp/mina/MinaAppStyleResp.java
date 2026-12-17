package com.amy.sunpalaceartspace.domain.resp.mina;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 小程序主题配置（游客可读）
 *
 * <p>独立配置键 spas.mini.style，与后台 amy-ui 的 sys.style.settings 完全隔离。
 * 小程序启动时拉取一次，失败或配置缺失时使用 {@link #defaults()} 兜底，
 * 保证与改造前视觉一致。</p>
 *
 * @author amy
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MinaAppStyleResp {
    /** 主色：品牌按钮、渐变起点、强调文字 */
    private String primary;

    /** 浅主色：品牌渐变终点 */
    private String primaryLight;

    /** 原生导航栏背景色 */
    private String navBackground;

    /** tabBar 选中项颜色 */
    private String tabSelectedColor;

    /** 卡片基准色：小程序深色卡片/弹层由此派生底色与高光，默认与改造前的靛蓝一致 */
    private String cardBackground;

    /**
     * 纹章 / logo 图片地址（首页 Hero 与各子页 PageHero 共用）。
     * 空串表示不显示纹章。支持文件资源 key（前端拼访问 base）或完整 URL。
     */
    private String emblemSrc;

    /** 当前小程序内建默认色（配置缺失/解析失败时兜底），与「薄荷·晨雾」浅色磨砂预设一致 */
    public static MinaAppStyleResp defaults() {
        return MinaAppStyleResp.builder()
                .primary("#B8E6D5")
                .primaryLight("#5FB89A")
                .navBackground("#EAF3EE")
                .tabSelectedColor("#2E7D63")
                // 主题色源：卡片淡染/光晕/投影都由它保持色相地派生
                .cardBackground("#5FB89A")
                // 纹章默认留空：客户不喜欢原 CSS 纹章，等后台配置图片后自动全站出现
                .emblemSrc("")
                .build();
    }
}
