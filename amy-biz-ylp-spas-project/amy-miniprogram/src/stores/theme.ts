/**
 * 小程序主题状态
 *
 * 启动时先用本地缓存恢复（避免首屏白屏/闪色），再拉取一次后台配置；
 * 从后台切回前台时按 MIN_REFRESH_INTERVAL_MS 节流拉取。
 * **不做定时轮询**：主题是低频配置，没必要为了「后台改色即时生效」让每个用户
 * 每分钟发 3 个请求；用户下次进入小程序时自然会拿到最新值。
 *
 * 每个页面根节点通过全局混入的 themeStyle 绑定 CSS 变量，组件里的
 * 主按钮/渐变会随之变化；原生导航栏与 tabBar 走微信原生 API 同步。
 */

import { defineStore } from 'pinia'
import { DEFAULT_MINI_THEME, getMiniAppTheme, normalizeTheme, type MiniAppTheme } from '@/api/theme'
import { cardCssVars, nativeTheme, toNativeHex } from '@/utils/theme'

const STORAGE_KEY = 'spas_mini_theme'
/**
 * 两次「主动拉取」之间的最小间隔（仅防抖，不是轮询周期）。
 * 用户快速切出再切回小程序时不必重复请求；超过这个间隔回到前台则拉取最新配置。
 */
export const MIN_REFRESH_INTERVAL_MS = 5 * 60_000

export const useThemeStore = defineStore('theme', {
    state: () => ({
        ...DEFAULT_MINI_THEME,
        /** 上次发起拉取的时间（节流用，不持久化） */
        lastFetchAt: 0,
        /** 防止 onLaunch 与 onShow 并发重复请求 */
        fetching: false,
    }),

    getters: {
        /** 绑定到页面根节点的 CSS 变量；未绑定时各 CSS 内有同值 fallback。
         *  主色供按钮/渐变，卡片系列由 cardBackground 派生；导航栏/tabBar 走原生 API。 */
        cssVars: (state) => ({
            '--spas-primary': state.primary,
            '--spas-primary-light': state.primaryLight,
            ...cardCssVars(state.cardBackground),
        }),
    },

    actions: {
        /** 从本地缓存恢复，立即生效，不等待网络 */
        restore() {
            try {
                const cached = uni.getStorageSync(STORAGE_KEY)
                if (cached) this.apply(normalizeTheme(cached))
                this.applyNative()
            } catch (e) {
                console.error('restore theme failed', e)
            }
        },

        /** 启动入口：缓存兜底 + 立即拉取最新配置 */
        async load() {
            this.restore()
            await this.refresh(true)
        },

        /**
         * 拉取最新配置并在变化时应用。
         * @param force true=忽略节流（启动时必拉一次）
         */
        async refresh(force = false) {
            if (this.fetching) return
            if (!force && Date.now() - this.lastFetchAt < MIN_REFRESH_INTERVAL_MS) return
            this.fetching = true
            this.lastFetchAt = Date.now()
            try {
                const theme = await getMiniAppTheme()
                if (this.changed(theme)) {
                    this.apply(theme)
                    this.persist()
                    this.applyNative()
                }
            } catch (e) {
                // 接口不可用时继续使用缓存/默认值，不打扰用户
            } finally {
                this.fetching = false
            }
        },

        /** 与当前值比较，避免无变化时反复 setData + 写 storage */
        changed(theme: MiniAppTheme): boolean {
            return theme.primary !== this.primary
                || theme.primaryLight !== this.primaryLight
                || theme.navBackground !== this.navBackground
                || theme.tabSelectedColor !== this.tabSelectedColor
                || theme.cardBackground !== this.cardBackground
                || theme.emblemSrc !== this.emblemSrc
        },

        apply(theme: MiniAppTheme) {
            this.primary = theme.primary
            this.primaryLight = theme.primaryLight
            this.navBackground = theme.navBackground
            this.tabSelectedColor = theme.tabSelectedColor
            this.cardBackground = theme.cardBackground
            this.emblemSrc = theme.emblemSrc
        },

        persist() {
            try {
                uni.setStorageSync(STORAGE_KEY, {
                    primary: this.primary,
                    primaryLight: this.primaryLight,
                    navBackground: this.navBackground,
                    tabSelectedColor: this.tabSelectedColor,
                    cardBackground: this.cardBackground,
                    emblemSrc: this.emblemSrc,
                })
            } catch (e) {
                console.error('persist theme failed', e)
            }
        },

        /** 原生导航栏 / tabBar 不受 CSS 变量控制，必须单独设置 */
        applyNative() {
            try {
                const navBg = toNativeHex(this.navBackground)
                const chrome = nativeTheme(navBg)
                uni.setNavigationBarColor({
                    frontColor: chrome.navFront,
                    backgroundColor: navBg,
                })
                // 顶部导航栏与底部 tabBar 共用 navBackground，保持整体一致
                uni.setTabBarStyle({
                    color: chrome.tabInactive,
                    selectedColor: toNativeHex(this.tabSelectedColor),
                    backgroundColor: navBg,
                    borderStyle: chrome.tabBorder,
                })
            } catch (e) {
                console.error('apply native theme failed', e)
            }
        },
    },
})
