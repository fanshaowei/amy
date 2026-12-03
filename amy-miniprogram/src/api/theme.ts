/**
 * 小程序主题配置接口（游客可读）
 *
 * 后端：GET /spas/mina/app/style，配置来自 sys_config 的 spas.mini.style，
 * 与后台 amy-ui 的 sys.style.settings 完全隔离。
 */

import { request } from '@/utils/request'

export interface MiniAppTheme {
    /** 主按钮/强调色（渐变起点） */
    primary: string
    /** 渐变终点色 */
    primaryLight: string
    /** 原生导航栏背景色 */
    navBackground: string
    /** 底部 tabBar 选中色 */
    tabSelectedColor: string
    /** 卡片基准色：深色卡片/弹层由此提亮/压暗派生 */
    cardBackground: string
    /**
     * 纹章 / logo 图片地址（首页 Hero 与各子页 PageHero 共用）。
     * 空字符串 = 不显示纹章（当前状态：客户不喜欢原有 CSS 纹章）。
     * 后端可在 spas.mini.style 里下发；支持 http(s) 绝对地址或 / 开头的站内路径。
     */
    emblemSrc: string
}

/** 与后端 MinaAppStyleResp.defaults() 保持一致：暖金主按钮，保证默认视觉不突变 */
export const DEFAULT_MINI_THEME: MiniAppTheme = {
    primary: '#B8E6D5',
    primaryLight: '#5FB89A',
    navBackground: '#EAF3EE',
    tabSelectedColor: '#2E7D63',
    cardBackground: '#5FB89A',
    /** 默认为空：不渲染纹章，等后台配置图片后全站自动出现 */
    emblemSrc: '',
}

const HEX_RE = /^#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$/

/** 逐字段校验，非法字段单独回退，不污染整套主题 */
export function normalizeTheme(raw: unknown): MiniAppTheme {
    if (!raw || typeof raw !== 'object') return { ...DEFAULT_MINI_THEME }
    const value = raw as Partial<MiniAppTheme>
    const pick = (key: keyof MiniAppTheme): string => {
        const candidate = value[key]
        return typeof candidate === 'string' && HEX_RE.test(candidate)
            ? candidate
            : DEFAULT_MINI_THEME[key]
    }
    // 图片地址不是色值，单独校验：只要求是字符串，空白串归一成「不显示」
    const src = typeof value.emblemSrc === 'string' ? value.emblemSrc.trim() : ''
    return {
        primary: pick('primary'),
        primaryLight: pick('primaryLight'),
        navBackground: pick('navBackground'),
        tabSelectedColor: pick('tabSelectedColor'),
        cardBackground: pick('cardBackground'),
        emblemSrc: src,
    }
}

/** 拉取主题（公开接口，无 token 也能读；失败静默回退默认值） */
export async function getMiniAppTheme(): Promise<MiniAppTheme> {
    const data = await request<MiniAppTheme>({
        url: '/spas/mina/app/style',
        auth: false,
        silent: true,
        skipAuthRedirect: true,
    })
    return normalizeTheme(data)
}
