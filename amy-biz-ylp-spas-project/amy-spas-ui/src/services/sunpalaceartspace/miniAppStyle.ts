import {request} from '@umijs/max';
import type {RuoYiResponse} from '@/types/api';
import {resolveFileSrc, toStoredKey} from '@/utils/fileUrl';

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
    /**
     * 纹章图 / Logo（首页 Hero 与各子页 PageHero 共用同一张）。
     * 库里存资源 key，本文件负责「读转地址、写还原 key」，与项目封面上传同一套约定。
     * 空串 = 不显示纹章（客户当前要求留空）。
     */
    emblemSrc?: string;
}

/** 与后端 MinaAppStyleResp.defaults() 保持一致 */
export const DEFAULT_MINI_APP_STYLE: MiniAppStyle = {
    // 薄荷·晨雾浅色磨砂，与后端 MinaAppStyleResp.defaults() 一致
    primary: '#B8E6D5',
    primaryLight: '#5FB89A',
    navBackground: '#EAF3EE',
    tabSelectedColor: '#2E7D63',
    cardBackground: '#5FB89A',
    emblemSrc: '',
};

export const getMiniAppStyle = async () => {
    const res = await request<RuoYiResponse<MiniAppStyle>>('/spas/mina/app/style');
    if (!res?.data) return res;
    return {...res, data: {...res.data, emblemSrc: resolveFileSrc(res.data.emblemSrc)}};
};

/** 提交前把可预览地址还原成资源 key，保证库中不含域名或网关前缀 */
export const saveMiniAppStyle = (data: MiniAppStyle) =>
    request<RuoYiResponse<boolean>>('/spas/mini/style', {
        method: 'PUT',
        data: {...data, emblemSrc: toStoredKey(data.emblemSrc)},
    });
