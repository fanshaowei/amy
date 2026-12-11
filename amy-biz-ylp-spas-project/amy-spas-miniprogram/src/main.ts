import { createSSRApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import { useThemeStore } from './stores/theme'
import { gradientTextOn } from './utils/theme'

export function createApp() {
  const app = createSSRApp(App)
  app.use(createPinia())

  // 全局注入主题 CSS 变量：各页面根节点绑定 :style="themeStyle" 后，
  // 页面内所有组件（按钮、渐变）即可通过 var(--spas-primary*) 读取配置色。
  app.mixin({
    /**
     * 原生导航栏 / tabBar 只作用于「当前页」，而 pages.json 里写的是浅色静态值。
     * 切换页面后必须重新下发一次，否则深色主题（靛蓝·描金 / 夜蓝 / 墨绿 / 黛紫）
     * 跳到新页面时导航栏会闪回浅色。值未变时重复设置无副作用。
     */
    onShow() {
      useThemeStore().applyNative()
    },
    computed: {
      themeStyle() {
        return useThemeStore().cssVars
      },
      /**
       * 主按钮 inline style 兜底：部分小程序基础库不解析 inline 的 CSS 自定义属性，
       * 这里直接把渐变色写进 style，确保后台改色后按钮一定会变；
       * 文字色按渐变明暗自适应，深色主题（水墨绿/蓝紫）下自动切白字。
       */
      goldButtonStyle() {
        const theme = useThemeStore()
        return {
          background: `linear-gradient(100deg, ${theme.primary} 0%, ${theme.primaryLight} 100%)`,
          color: gradientTextOn(theme.primary, theme.primaryLight),
        }
      },
    },
  })

  return {
    app,
  }
}
