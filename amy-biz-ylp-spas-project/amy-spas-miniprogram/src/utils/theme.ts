/**
 * 主题色纯函数：hex 规范化、明暗判断、原生导航栏 / tabBar 参数组装。
 * 不依赖 Pinia / uni API，store 与全局 mixin 共用同一套规则。
 */

/** 暖金按钮上的墨色文字，与 uni.scss 的 $art-on-gold 一致 */
const INK = '#1b2c52'

const HEX3 = /^#[0-9a-fA-F]{3}$/
const HEX6 = /^#([0-9a-fA-F]{6})$/
const HEX8 = /^#[0-9a-fA-F]{8}$/

/** 原生 API 只接受 6 位 hex：3 位扩展、8 位去掉 alpha */
export function toNativeHex(color: string): string {
  const value = (color || '').trim()
  if (HEX3.test(value)) {
    return '#' + value.slice(1).split('').map((c) => c + c).join('')
  }
  if (HEX8.test(value)) {
    return value.slice(0, 7)
  }
  return value
}

/** 返回 0~1 的感知亮度；非法 hex 返回 -1 */
export function luminance(hex: string): number {
  const m = HEX6.exec(toNativeHex(hex))
  if (!m) return -1
  const n = parseInt(m[1], 16)
  const r = (n >> 16) & 255
  const g = (n >> 8) & 255
  const b = n & 255
  return (0.299 * r + 0.587 * g + 0.114 * b) / 255
}

/** 浅色背景用墨字，深色背景用白字（按钮文字、导航文字共用） */
export function textOn(hex: string): string {
  return luminance(hex) > 0.65 ? INK : '#ffffff'
}

/**
 * 渐变按钮文字色：按两端亮度的平均值判断。
 * 只看单端会在「起点浅、终点深」的渐变上出现文字与另一端糊在一起的情况。
 */
export function gradientTextOn(from: string, to: string): string {
  const a = luminance(from)
  const b = luminance(to)
  if (a < 0 || b < 0) return INK
  return (a + b) / 2 > 0.65 ? INK : '#ffffff'
}

/** hex -> HSL，h/s/l 均为 0~1；用于保持色相地提亮/压暗 */
function hexToHsl(hex: string): [number, number, number] {
  const m = HEX6.exec(toNativeHex(hex))
  if (!m) return [0, 0, 0]
  const n = parseInt(m[1], 16)
  const r = ((n >> 16) & 255) / 255
  const g = ((n >> 8) & 255) / 255
  const b = (n & 255) / 255
  const max = Math.max(r, g, b)
  const min = Math.min(r, g, b)
  const l = (max + min) / 2
  const d = max - min
  if (d === 0) return [0, 0, l]
  const s = l > 0.5 ? d / (2 - max - min) : d / (max + min)
  let h = 0
  if (max === r) h = ((g - b) / d + (g < b ? 6 : 0)) / 6
  else if (max === g) h = ((b - r) / d + 2) / 6
  else h = ((r - g) / d + 4) / 6
  return [h, s, l]
}

/** HSL -> rgb 三元组 */
function hslToRgb(h: number, s: number, l: number): [number, number, number] {
  const hue = (t: number) => {
    const k = (t + h * 12) % 12
    return l - s * Math.min(l, 1 - l) * Math.max(-1, Math.min(k - 3, 9 - k, 1))
  }
  return [Math.round(hue(0) * 255), Math.round(hue(8) * 255), Math.round(hue(4) * 255)]
}

const rgba = (rgb: [number, number, number], a: number) =>
  `rgba(${rgb[0]}, ${rgb[1]}, ${rgb[2]}, ${a})`

/**
 * 由主题色源派生「浅色磨砂玻璃」卡片体系的 CSS 变量。
 *
 * 浅色磨砂的关键：底色必须是高亮低饱和的半透明色（不是深色不透明块），
 * 这样页面底层 App.vue 的弥散光晕才能透出来，backdrop-filter 的模糊才看得见。
 * cardBackground 在这里的语义从「深色卡片底」变成「主题色源」：
 * 保留色相、提亮到接近白做淡染，原色做强调与投影，整体随主题色变。
 */
export function cardCssVars(cardBackground: string): Record<string, string> {
  // 兼容手填的 8 位 rgba hex：派生只用 RGB，去掉 alpha 通道
  const base6 = /^#[0-9a-fA-F]{8}$/.test(cardBackground)
    ? cardBackground.slice(0, 7)
    : cardBackground
  const [h, s, l] = hexToHsl(base6)
  // 淡染：极高亮度、压低饱和，保留色相 → 接近白但带主题色倾向
  const tint = hslToRgb(h, Math.min(s, 0.45), 0.94)
  const tintSoft = hslToRgb(h, Math.min(s, 0.4), 0.88)
  // 强调色：主题色压到中明度，保证浅底上可读
  const accent = hslToRgb(h, s, Math.max(0.3, Math.min(l, 0.52)))
  // 状态色（待核销 / 预约中 / 结果页大字）：沿用主题色相、压到低明度。
  // accent 的 0.52 上界在浅底上只有 2.3~3.5:1，做胶囊文字不够；这里压到 0.30，
  // 五套常见主题实测均 ≥4.8:1，且色相与卡片一致，不会像固定琥珀/深绿那样跳色。
  const status = hslToRgb(h, Math.max(0.34, Math.min(s, 0.6)), 0.3)
  // 投影：主题色压暗，淡 alpha
  const deep = hslToRgb(h, s, Math.max(0.18, l - 0.16))
  const WHITE: [number, number, number] = [255, 255, 255]
  return {
    // 半透明但要"立得住"：0.6 左右会让卡片和浅色页面糊成一片，抬到 0.78 仍有磨砂感
    '--spas-card-bg': rgba(tint, 0.78),
    '--spas-card-fade': rgba(tint, 0),
    '--spas-card-glow': rgba(tintSoft, 0.6),
    '--spas-card-glass': rgba(tint, 0.88),
    '--spas-card-glass-glow': rgba(tintSoft, 0.45),
    '--spas-card-solid': rgba(WHITE, 0.94),
    '--spas-card-solid-glow': rgba(tintSoft, 0.5),
    '--spas-card-solid-fade': rgba(WHITE, 0),
    '--spas-card-shadow': rgba(deep, 0.16),
    // 主题强调色（描金/编号/图标）与内嵌控件淡底，浅底上必须够深才可读
    '--spas-card-accent': rgba(accent, 1),
    '--spas-accent-soft': rgba(accent, 0.14),
    // 状态胶囊 / 结果态文字：与主题同色相的深色（不是固定语义色），
    // 换任何预设都跟着走，避免浅绿卡上冒出一个棕色「待核销」。
    '--spas-status-text': rgba(status, 1),
    '--spas-status-soft': rgba(status, 0.14),
    // 比 status-soft 再淡一档：同一张卡里出现两个同色块时（如首字头像 + 时间胶囊），
    // 用 0.14 / 0.07 的明度差分层，避免两团同色并排显得闷。
    '--spas-status-soft-weak': rgba(status, 0.07),
    '--spas-status-line': rgba(status, 0.42),
  }
}

/** setNavigationBarColor / setTabBarStyle 的配色参数 */
export interface NativeTheme {
  navFront: string
  tabInactive: string
  tabBorder: 'black' | 'white'
}

/**
 * 由导航栏背景色推导原生区域的前景色。
 * 浅色导航底（大多数预设）走黑字；深色导航底（靛蓝·描金 / 夜蓝 / 墨绿 / 黛紫）
 * 自动转白字并把 Tab 未选中色提亮，避免深底深字。
 */
export function nativeTheme(navBackground: string): NativeTheme {
  const light = luminance(navBackground) > 0.65
  // 注意：setNavigationBarColor 的 frontColor 微信只认 #ffffff / #000000，
  // 传任何带色调的深色（如 #1b2340）会被忽略甚至打断后续 setTabBarStyle。
  return light
    ? { navFront: '#000000', tabInactive: '#8a93b2', tabBorder: 'white' }
    : { navFront: '#ffffff', tabInactive: '#9AA8C8', tabBorder: 'black' }
}
