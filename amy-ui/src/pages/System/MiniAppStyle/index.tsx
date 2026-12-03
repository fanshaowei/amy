import {PageContainer, ProCard} from '@ant-design/pro-components';
import {App, Button, ColorPicker, Form, Space, Tag, Typography, Upload} from 'antd';
import {useEffect, useState, type CSSProperties} from 'react';
import {ImageUpload} from '@/components/ImageUpload';
import {
    DEFAULT_MINI_APP_STYLE,
    getMiniAppStyle,
    saveMiniAppStyle,
    type MiniAppStyle,
} from '@/services/sunpalaceartspace/miniAppStyle';
import styles from './index.less';

const HEX_RE = /^#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$/;

/** antd ColorPicker 的 onChange 返回 Color 对象，Form 需要存字符串 */
function colorToString(value: unknown): string {
    if (typeof value === 'string') return value;
    const color = value as { toHexString?: () => string } | null | undefined;
    return typeof color?.toHexString === 'function' ? color.toHexString() : '';
}

/**
 * 成套快捷预设：每个色相族内部自洽（按钮渐变 / 导航 / 卡片 / Tab 同族派生），
 * 底色用中明度雾色替代近黑靛蓝，整体更清爽通透。点击后仍可用取色器微调。
 * 排列按「冷调 → 中性 → 暖调 → 紫调」过渡，方便按气质快速挑选。
 */
const PRESET_GROUPS: { name: string; desc: string; style: MiniAppStyle }[] = [
    // ———— 冷调清爽 ————
    {
        name: '天青 · 月白',
        desc: '清爽首选',
        style: {
            primary: '#A8D8F0',
            primaryLight: '#5B9BD5',
            navBackground: '#EAF3F9',
            cardBackground: '#5B9BD5',
            tabSelectedColor: '#2E6FA8',
        },
    },
    {
        name: '海盐 · 晴空',
        desc: '干净通透',
        style: {
            primary: '#A8E0DE',
            primaryLight: '#4FA8A8',
            navBackground: '#EAF4F4',
            cardBackground: '#4FA8A8',
            tabSelectedColor: '#2A7575',
        },
    },
    {
        name: '薄荷 · 晨雾',
        desc: '轻盈自然',
        style: {
            primary: '#B8E6D5',
            primaryLight: '#5FB89A',
            navBackground: '#EAF3EE',
            cardBackground: '#5FB89A',
            tabSelectedColor: '#2E7D63',
        },
    },
    {
        name: '青瓷 · 茶烟',
        desc: '东方清雅',
        style: {
            primary: '#BEDBBD',
            primaryLight: '#74B372',
            navBackground: '#F1F7F1',
            cardBackground: '#74B372',
            tabSelectedColor: '#457C43',
        },
    },
    // ———— 中性高级 ————
    {
        name: '雾霾 · 远山',
        desc: '冷静克制',
        style: {
            primary: '#BBCADD',
            primaryLight: '#6E8EB7',
            navBackground: '#F0F3F7',
            cardBackground: '#6E8EB7',
            tabSelectedColor: '#3F5B80',
        },
    },
    {
        name: '石墨 · 雾灰',
        desc: '极简高级',
        style: {
            primary: '#C6CAD2',
            primaryLight: '#868EA0',
            navBackground: '#F3F3F5',
            cardBackground: '#868EA0',
            tabSelectedColor: '#545C6B',
        },
    },
    // ———— 温柔暖调 ————
    {
        name: '奶油 · 象牙',
        desc: '温润奶油',
        style: {
            primary: '#F0EADD',
            primaryLight: '#D7C8AA',
            navBackground: '#F9F6F2',
            cardBackground: '#D7C8AA',
            tabSelectedColor: '#816837',
        },
    },
    {
        name: '米白 · 燕麦',
        desc: '素净低饱',
        style: {
            primary: '#EBE8E3',
            primaryLight: '#CAC2B8',
            navBackground: '#F7F6F4',
            cardBackground: '#CAC2B8',
            tabSelectedColor: '#706451',
        },
    },
    {
        name: '珊瑚 · 蜜桃',
        desc: '温暖明媚',
        style: {
            primary: '#ECB9AC',
            primaryLight: '#D66A4F',
            navBackground: '#FAF0ED',
            cardBackground: '#D66A4F',
            tabSelectedColor: '#9B3C24',
        },
    },
    {
        name: '香槟 · 云雾',
        desc: '轻奢不腻',
        style: {
            primary: '#F7E3B8',
            primaryLight: '#D9B871',
            navBackground: '#F6F2E9',
            cardBackground: '#D9B871',
            tabSelectedColor: '#96702C',
        },
    },
    {
        name: '奶咖 · 焦糖',
        desc: '醇厚柔和',
        style: {
            primary: '#E1CCB7',
            primaryLight: '#C09365',
            navBackground: '#F8F4EF',
            cardBackground: '#C09365',
            tabSelectedColor: '#886037',
        },
    },
    // ———— 梦幻紫调 ————
    {
        name: '紫罗兰 · 丁香',
        desc: '温柔梦幻',
        style: {
            primary: '#D6C8F0',
            primaryLight: '#9A82D4',
            navBackground: '#F2EEF8',
            cardBackground: '#9A82D4',
            tabSelectedColor: '#6A52A8',
        },
    },
    {
        name: '暮山 · 雾紫',
        desc: '含蓄浪漫',
        style: {
            primary: '#CBBDDB',
            primaryLight: '#9072B3',
            navBackground: '#F4F1F7',
            cardBackground: '#9072B3',
            tabSelectedColor: '#5E437C',
        },
    },
];

/** 预览色卡：按「渐变起 → 渐变止 → 导航底 → 卡片底 → Tab 选中」展示整套配色 */
const SWATCH_KEYS: (keyof MiniAppStyle)[] = [
    'primary',
    'primaryLight',
    'navBackground',
    'cardBackground',
    'tabSelectedColor',
];

/** 卡片色派生：与小程序 utils/theme.ts#cardCssVars 完全一致，保持预览所见即所得 */
function cardCssVars(cardBackground: string): Record<string, string> {
    // 兼容手填的 8 位 rgba hex：派生只用 RGB，去掉 alpha 通道
    const base6 = /^#[0-9a-fA-F]{8}$/.test(cardBackground)
        ? cardBackground.slice(0, 7)
        : cardBackground;
    const m = /^#([0-9a-fA-F]{6})$/.exec(base6);
    if (!m) return {};
    const n = parseInt(m[1]!, 16);
    const r = ((n >> 16) & 255) / 255;
    const g = ((n >> 8) & 255) / 255;
    const b = (n & 255) / 255;
    const max = Math.max(r, g, b);
    const min = Math.min(r, g, b);
    const l = (max + min) / 2;
    const d = max - min;
    let h = 0;
    let s = 0;
    if (d !== 0) {
        s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
        if (max === r) h = ((g - b) / d + (g < b ? 6 : 0)) / 6;
        else if (max === g) h = ((b - r) / d + 2) / 6;
        else h = ((r - g) / d + 4) / 6;
    }
    // HSL -> rgb：与小程序 utils/theme.ts#hslToRgb 一致
    const toRgb = (hh: number, ss: number, ll: number) => {
        const k = (t: number) => {
            const kk = (t + hh * 12) % 12;
            return ll - ss * Math.min(ll, 1 - ll) * Math.max(-1, Math.min(kk - 3, 9 - kk, 1));
        };
        return [Math.round(k(0) * 255), Math.round(k(8) * 255), Math.round(k(4) * 255)];
    };
    // 浅色磨砂：淡染(高亮低饱和) / 强调(中明度) / 投影(压暗)
    const tint = toRgb(h, Math.min(s, 0.45), 0.94);
    const tintSoft = toRgb(h, Math.min(s, 0.4), 0.88);
    const accent = toRgb(h, s, Math.max(0.3, Math.min(l, 0.52)));
    const deep = toRgb(h, s, Math.max(0.18, l - 0.16));
    const rgba = (rgb: number[], a: number) => `rgba(${rgb[0]}, ${rgb[1]}, ${rgb[2]}, ${a})`;
    return {
        '--mini-card-bg': rgba(tint, 0.78),
        '--mini-card-fade': rgba(tint, 0),
        '--mini-card-glow': rgba(tintSoft, 0.6),
        '--mini-card-glass': rgba(tint, 0.88),
        '--mini-card-glass-glow': rgba(tintSoft, 0.45),
        '--mini-card-solid': rgba([255, 255, 255], 0.94),
        '--mini-card-solid-glow': rgba(tintSoft, 0.5),
        '--mini-card-shadow': rgba(deep, 0.16),
        '--mini-card-accent': rgba(accent, 1),
        '--mini-accent-soft': rgba(accent, 0.16),
    };
}

/** 渐变按钮文字色：与小程序 utils/theme.ts#gradientTextOn 保持一致 */
function gradientTextOn(from: string, to: string): string {
    const lum = (hex: string) => {
        const m = /^#([0-9a-fA-F]{6})$/.exec(hex)
        if (!m) return -1
        const n = parseInt(m[1]!, 16)
        return (0.299 * ((n >> 16) & 255) + 0.587 * ((n >> 8) & 255) + 0.114 * (n & 255)) / 255
    }
    const a = lum(from)
    const b = lum(to)
    if (a < 0 || b < 0) return '#1b2c52'
    return (a + b) / 2 > 0.65 ? '#1b2c52' : '#ffffff'
}

/** 后端返回值逐字段校验：单个字段非法只回退该字段，不污染整套预览 */
function normalizeStyle(raw: unknown): MiniAppStyle {
    if (!raw || typeof raw !== 'object') return DEFAULT_MINI_APP_STYLE;
    const value = raw as Partial<MiniAppStyle>;
    const pick = (key: keyof MiniAppStyle): string => {
        const candidate = value[key];
        return typeof candidate === 'string' && HEX_RE.test(candidate)
            ? candidate
            // emblemSrc 可选后 keyof 的取值类型带上 undefined，默认值表里其实全都有值
            : (DEFAULT_MINI_APP_STYLE[key] as string);
    };
    return {
        primary: pick('primary'),
        primaryLight: pick('primaryLight'),
        navBackground: pick('navBackground'),
        tabSelectedColor: pick('tabSelectedColor'),
        cardBackground: pick('cardBackground'),
        // emblemSrc 是地址不是色值，不能走 hex 校验；空串表示「不显示纹章」
        emblemSrc: typeof value.emblemSrc === 'string' ? value.emblemSrc.trim() : '',
    };
}

/**
 * 导航栏 / 状态栏 / TabBar 前景色：与小程序 utils/theme.ts#nativeTheme 保持一致。
 * 深色导航底必须转白字，否则预览里会出现深底深字（真机同理）。
 */
function navChrome(navBackground: string): { front: string; tabIdle: string } {
    const m = /^#([0-9a-fA-F]{6})$/.exec(navBackground);
    const n = m ? parseInt(m[1]!, 16) : 0xffffff;
    const luminance =
        (0.299 * ((n >> 16) & 255) + 0.587 * ((n >> 8) & 255) + 0.114 * (n & 255)) / 255;
    return luminance > 0.65
        ? {front: '#1b2340', tabIdle: '#8a93b2'}
        : {front: '#ffffff', tabIdle: '#9AA8C8'};
}

/** 手机效果预览：颜色全部走 CSS 变量，表单改动即时可见 */
function PhonePreview({style}: { style: MiniAppStyle }) {
    const chrome = navChrome(style.navBackground);
    const cssVars = {
        '--mini-primary': style.primary,
        '--mini-primary-light': style.primaryLight,
        '--mini-nav-bg': style.navBackground,
        '--mini-nav-front': chrome.front,
        '--mini-tab-idle': chrome.tabIdle,
        '--mini-tab-active': style.tabSelectedColor,
        '--mini-btn-text': gradientTextOn(style.primary, style.primaryLight),
        ...cardCssVars(style.cardBackground),
    } as CSSProperties;

    return (
        <div className={styles.phone} style={cssVars}>
            <div className={styles.statusBar}>
                <span>9:41</span>
                <span>●●● ▰</span>
            </div>
            <div className={styles.navBar}>太阳宫艺术空间</div>
            <div className={styles.screen}>
                <div className={styles.hero}>
                    {style.emblemSrc
                        ? <img className={styles.heroEmblem} src={style.emblemSrc} alt=""/>
                        : null}
                    <div className={styles.heroTag}>今日可预约</div>
                    <div className={styles.heroTitle}>大理 · 太阳宫</div>
                    <div className={styles.heroDesc}>洱海边的艺术空间</div>
                    <div className={styles.heroBtn}>立即预约</div>
                </div>
                <div className={styles.card}>
                    <div className={styles.cardTitle}>预约项目</div>
                    <div className={styles.chipRow}>
                        <span className={styles.chipActive}>艺术展览</span>
                        <span className={styles.chip}>空间参观</span>
                    </div>
                    <div className={styles.progress}>
                        <span className={styles.progressFill}/>
                    </div>
                    <div className={styles.cardMeta}>已预约 18 / 30 人</div>
                </div>
                <div className={styles.card}>
                    <div className={styles.cardTitle}>选择时段</div>
                    <div className={styles.chipRow}>
                        <span className={styles.chipActive}>10:00 - 11:00</span>
                        <span className={styles.chip}>14:00 - 15:00</span>
                    </div>
                </div>
                <div className={styles.primaryBtn}>提交预约</div>
            </div>
            <div className={styles.tabBar}>
                <div className={styles.tabItem + ' ' + styles.tabActive}>
                    <span className={styles.tabIcon}>⌂</span>
                    <span>首页</span>
                </div>
                <div className={styles.tabItem}>
                    <span className={styles.tabIcon}>▤</span>
                    <span>预约记录</span>
                </div>
                <div className={styles.tabItem}>
                    <span className={styles.tabIcon}>◉</span>
                    <span>我的</span>
                </div>
            </div>
        </div>
    );
}

const COLOR_FIELDS: {
    name: keyof MiniAppStyle;
    label: string;
    hint: string;
}[] = [
    {name: 'primary', label: '主题主色', hint: '按钮、渐变起点、强调文字'},
    {name: 'primaryLight', label: '浅主色', hint: '品牌渐变终点，与主题主色组成渐变'},
    {name: 'navBackground', label: '导航栏背景色', hint: '同时作用于顶部原生导航栏与底部 TabBar；文字颜色按背景明暗自动切换'},
    {name: 'tabSelectedColor', label: '底部 Tab 选中色', hint: '底部导航当前项的文字与图标颜色'},
    {name: 'cardBackground', label: '卡片底色', hint: '深色卡片、弹层、Hero 的基准色；高光与投影自动派生，建议用深色'},
];

export default function MiniAppStylePage() {
    const {message} = App.useApp();
    const [form] = Form.useForm<MiniAppStyle>();
    const [preview, setPreview] = useState<MiniAppStyle>(DEFAULT_MINI_APP_STYLE);
    const [loading, setLoading] = useState(false);
    const [saving, setSaving] = useState(false);

    useEffect(() => {
        let alive = true;
        getMiniAppStyle()
            .then((res) => {
                if (!alive) return;
                const style = normalizeStyle(res?.data);
                setPreview(style);
                form.setFieldsValue(style);
            })
            .catch(() => {
                // 读取失败时用内建默认值，不打扰用户
            })
            .finally(() => {
                if (alive) setLoading(false);
            });
        setLoading(true);
        return () => {
            alive = false;
        };
    }, [form]);

    const applyPreset = (style: MiniAppStyle) => {
        // 预设只含配色：纹章是独立素材，套用预设时保留当前已上传的图
        const next: MiniAppStyle = {
            ...style,
            emblemSrc: (form.getFieldValue('emblemSrc') as string | undefined) ?? '',
        };
        setPreview(next);
        form.setFieldsValue(next);
    };

    const handleSave = async () => {
        const values = await form.validateFields();
        const payload: MiniAppStyle = {
            primary: colorToString(values.primary),
            primaryLight: colorToString(values.primaryLight),
            navBackground: colorToString(values.navBackground),
            tabSelectedColor: colorToString(values.tabSelectedColor),
            cardBackground: colorToString(values.cardBackground),
            // 不传这一项，保存配色就会把已配置的纹章地址清空
            emblemSrc: (values.emblemSrc ?? '').trim(),
        };
        if (!HEX_RE.test(payload.primary) || !HEX_RE.test(payload.primaryLight)
            || !HEX_RE.test(payload.navBackground) || !HEX_RE.test(payload.tabSelectedColor)
            || !HEX_RE.test(payload.cardBackground)) {
            message.error('颜色格式不正确，请使用 #RGB / #RRGGBB / #RRGGBBAA 格式');
            return;
        }
        setSaving(true);
        try {
            await saveMiniAppStyle(payload);
            setPreview(payload);
            message.success('小程序主题已保存，最多 20 秒后自动生效');
        } finally {
            setSaving(false);
        }
    };

    return (
        <PageContainer
            header={{title: false}}
            content="独立配置小程序主题配色，保存后写入参数设置（config_key = spas.mini.style），不影响系统样式 sys.style.settings。左侧预览会随颜色选择实时变化。"
        >
            <ProCard split="vertical" wrap gutter={16}>
                <ProCard colSpan={{xs: 24, md: 10}} title="效果预览" headerBordered loading={loading}>
                    <div className={styles.previewWrap}>
                        <PhonePreview style={preview}/>
                        <Typography.Text type="secondary">
                            预览仅示意布局与配色，实际效果以小程序为准
                        </Typography.Text>
                    </div>
                </ProCard>
                <ProCard colSpan={{xs: 24, md: 14}} title="主题配色" headerBordered>
                    <div className={styles.presetArea}>
                        <div className={styles.presetHeader}>
                            <Typography.Text type="secondary">成套快捷配色 · 点击整套套用，仍可微调</Typography.Text>
                            <Button type="link" size="small" onClick={() => applyPreset(DEFAULT_MINI_APP_STYLE)}>
                                恢复默认
                            </Button>
                        </div>
                        <div className={styles.presetGrid}>
                            {PRESET_GROUPS.map((group) => (
                                <button
                                    type="button"
                                    key={group.name}
                                    className={styles.presetCard}
                                    onClick={() => applyPreset(group.style)}
                                    title={SWATCH_KEYS.map((k) => `${k}: ${group.style[k]}`).join('\n')}
                                >
                                    <span className={styles.presetSwatches}>
                                        {SWATCH_KEYS.map((key) => (
                                            <span key={key} style={{background: group.style[key]}}/>
                                        ))}
                                    </span>
                                    <span className={styles.presetName}>{group.name}</span>
                                    <span className={styles.presetDesc}>{group.desc}</span>
                                </button>
                            ))}
                        </div>
                    </div>
                    <Form
                        form={form}
                        layout="vertical"
                        initialValues={DEFAULT_MINI_APP_STYLE}
                        onValuesChange={(_, all) => setPreview(normalizeStyle(all))}
                    >
                        {COLOR_FIELDS.map((field) => (
                            <Form.Item
                                key={field.name}
                                name={field.name}
                                label={field.label}
                                extra={field.hint}
                                rules={[{required: true, message: `请选择${field.label}`}]}
                                normalize={colorToString}
                            >
                                <ColorPicker showText format="hex"/>
                            </Form.Item>
                        ))}
                        <Form.Item name="emblemSrc" label="纹章 / Logo">
                            <ImageUpload
                                size={88}
                                fit="contain"
                                emptyText="未配置"
                                clearable
                                maxSizeMB={5}
                                hint="建议 384×384 PNG 透明底，主体占中间约 304×304；首页 Hero 与所有子页面顶部共用这一张，留空则不显示"
                            />
                        </Form.Item>
                        <Form.Item>
                            <Space>
                                <Button type="primary" loading={saving} onClick={handleSave}>
                                    保存配置
                                </Button>
                                <Button onClick={() => applyPreset(DEFAULT_MINI_APP_STYLE)}>
                                    重置
                                </Button>
                            </Space>
                        </Form.Item>
                    </Form>
                    <div className={styles.configNote}>
                        <Tag color="blue">独立配置</Tag>
                        <span>配置键 spas.mini.style · 后台「参数设置」中也可直接修改</span>
                    </div>
                </ProCard>
            </ProCard>
        </PageContainer>
    );
}
