export type RgbTuple = [number, number, number];

const clampChannel = (num: number) => Math.max(0, Math.min(255, num));

/** 把主题配置里的颜色（hex / rgb / rgba）解析成 RGB 三元组 */
export const parseColorToRgb = (input: string): RgbTuple | null => {
    const value = (input || "").trim();
    if (!value) return null;
    const hex = value.replace(/^#/, "");
    if (/^([0-9a-fA-F]{3}|[0-9a-fA-F]{4}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$/.test(hex)) {
        const normalized = hex.length <= 4 ? hex.split("").map((c) => c + c).join("") : hex;
        return [parseInt(normalized.slice(0, 2), 16), parseInt(normalized.slice(2, 4), 16), parseInt(normalized.slice(4, 6), 16)];
    }
    const rgbMatch = value.match(/^rgba?\(\s*([^)]+)\)$/i);
    if (rgbMatch) {
        const parts = rgbMatch[1].replace(/\//g, " ").replace(/,/g, " ").trim().split(/\s+/);
        if (parts.length < 3) return null;
        const toChannel = (part: string) => clampChannel(part.endsWith("%") ? (parseFloat(part) / 100) * 255 : parseFloat(part));
        const channels = [toChannel(parts[0]), toChannel(parts[1]), toChannel(parts[2])];
        if (channels.some((item) => isNaN(item))) return null;
        return [Math.round(channels[0]), Math.round(channels[1]), Math.round(channels[2])];
    }
    return null;
};

/** 把主题配置里的颜色转成带透明度的 rgba 字符串，解析失败返回空串 */
export const colorToRgba = (color: string, alpha: number): string => {
    const rgb = parseColorToRgb(color);
    return rgb ? `rgba(${rgb[0]}, ${rgb[1]}, ${rgb[2]}, ${alpha})` : "";
};

/** 按比例压暗颜色（0~1），用于生成强调色的深一档色 */
export const darkenColor = (color: string, amount: number): string => {
    const rgb = parseColorToRgb(color);
    if (!rgb) return "";
    const factor = Math.max(0, Math.min(1, 1 - amount));
    const hex = rgb.map((v) => Math.round(clampChannel(v * factor)).toString(16).padStart(2, "0")).join("");
    return `#${hex}`;
};

/**
 * 营销/秒杀/折扣渐变条配色：根据 --ump-start-bg / --ump-end-bg 的亮度自动选深色或白色前景，
 * 避免浅色主题（香槟金等）下白字白底看不清。
 */
export const buildPromoBarTheme = (themeStyle: Record<string, string> | undefined | null) => {
    const theme = (themeStyle || {}) as Record<string, string>;
    const start = theme["--ump-start-bg"] || "#F86F30";
    const end = theme["--ump-end-bg"] || "#E91717";
    const luminance = (input: string) => {
        const rgb = parseColorToRgb(input);
        return rgb ? 0.299 * rgb[0] + 0.587 * rgb[1] + 0.114 * rgb[2] : 0;
    };
    const isLight = (luminance(start) + luminance(end)) / 2 > 150;
    const fg = isLight ? "#1f2329" : "#ffffff";
    const fgSoft = isLight ? "rgba(31, 35, 41, 0.62)" : "rgba(255, 255, 255, 0.82)";
    const pillBg = isLight ? "rgba(255, 255, 255, 0.72)" : "rgba(255, 255, 255, 0.16)";
    const pillBorder = isLight ? "rgba(31, 35, 41, 0.18)" : "rgba(255, 255, 255, 0.55)";
    const track = isLight ? "rgba(31, 35, 41, 0.16)" : "rgba(0, 0, 0, 0.18)";
    const countdownBg = isLight ? "rgba(31, 35, 41, 0.78)" : "rgba(0, 0, 0, 0.22)";
    const style = [
        `--ump-grad-start:${start}`,
        `--ump-grad-end:${end}`,
        `--ump-fg:${fg}`,
        `--ump-fg-soft:${fgSoft}`,
        `--ump-pill-bg:${pillBg}`,
        `--ump-pill-border:${pillBorder}`,
        `--ump-track:${track}`
    ].join(";") + ";";
    return { isLight, fg, fgSoft, pillBg, pillBorder, countdownBg, style };
};

/**
 * 根据后台主题风格配置生成页面用的 CSS 变量串（inline style）：
 * 主背景渐变 start→end、主文字 ink、强调色 accent，以及由它们派生的淡底/阴影。
 */
export const buildThemeSurfaceStyle = (themeStyle: Record<string, string> | undefined | null, prefix = "theme"): string => {
    const theme = (themeStyle || {}) as Record<string, string>;
    const start = theme["--main-bg"] || theme["--general"] || "#D7C8AA";
    const end = theme["--primary-dark-2"] || theme["--general"] || "#ACA088";
    const ink = theme["--main-text"] || "#1f2329";
    const accent = theme["--price"] || theme["--icon"] || theme["--vice-text"] || "#816837";
    const parts = [`--${prefix}-start:${start}`, `--${prefix}-end:${end}`, `--${prefix}-ink:${ink}`, `--${prefix}-accent:${accent}`];
    const push = (name: string, value: string) => {
        if (value) parts.push(`--${prefix}-${name}:${value}`);
    };
    push("ink-soft", colorToRgba(ink, 0.74));
    push("ink-faint", colorToRgba(ink, 0.56));
    push("tint", colorToRgba(accent, 0.1));
    push("tint-strong", colorToRgba(accent, 0.18));
    push("shadow", colorToRgba(accent, 0.28));
    push("accent-deep", darkenColor(accent, 0.18));
    return parts.join(";") + ";";
};

