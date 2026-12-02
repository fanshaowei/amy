import {request} from '@umijs/max';
import type {RuoYiResponse} from '@/types/api';

/**
 * 小程序主题配置（独立参数 spas.mini.style）
 *
 * 与后台整体样式 sys.style.settings 完全隔离：
 * - 读：/spas/mina/app/style（游客可读，网关白名单已放行）
 * - 写：/spas/mini/style（需登录 + system:miniappstyle:edit 权限）
 */
export interface MiniAppStyle {
    /** 主色：按钮/渐变起点/强调色 */
    primary: string;
    /** 浅主色：渐变终点 */
    primaryLight: string;
    /** 原生导航栏背景色 */
    navBackground: string;
    /** tabBar 选中色 */
    tabSelectedColor: string;
    /** 卡片基准色：深色卡片/弹层由此提亮/压暗派生 */
    cardBackground: string;
}

/** 与后端 MinaAppStyleResp.defaults() 保持一致 */
export const DEFAULT_MINI_APP_STYLE: MiniAppStyle = {
    // 薄荷·晨雾浅色磨砂，与后端 MinaAppStyleResp.defaults() 一致
    primary: '#B8E6D5',
    primaryLight: '#5FB89A',
    navBackground: '#EAF3EE',
    tabSelectedColor: '#2E7D63',
    cardBackground: '#5FB89A',
};

export const getMiniAppStyle = () =>
    request<RuoYiResponse<MiniAppStyle>>('/spas/mina/app/style');

export const saveMiniAppStyle = (data: MiniAppStyle) =>
    request<RuoYiResponse<boolean>>('/spas/mini/style', {method: 'PUT', data});
