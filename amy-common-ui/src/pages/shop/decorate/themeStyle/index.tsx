import {BgColorsOutlined, CheckOutlined, ReloadOutlined} from '@ant-design/icons';
import {App, Button, Card, Space, Spin, Tag, Typography} from 'antd';
import {useEffect, useState} from 'react';
import {PermissionButton} from '@/components/PermissionButton';
import {ShopPage} from '../../ShopPage';
import {getThemeStyle, saveThemeStyle} from '@/services/shop/decorate';

/** 商城会员端主题变量，与 Tigshop 小程序 theme.ts 消费的 themeStyle JSON 完全一致 */
type ThemePalette = {
    themeId: number;
    '--general': string;
    '--main-bg': string;
    '--main-bg-gradient': string;
    '--main-text': string;
    '--vice-bg': string;
    '--vice-text': string;
    '--icon': string;
    '--price': string;
    '--tag-text': string;
    '--tag-bg': string;
    '--primary-light-3': string;
    '--primary-light-5': string;
    '--primary-light-7': string;
    '--primary-light-8': string;
    '--primary-light-9': string;
    '--primary-dark-2': string;
    '--ump-main-bg': string;
    '--ump-main-text': string;
    '--ump-vice-bg': string;
    '--ump-vice-text': string;
    '--ump-icon': string;
    '--ump-price': string;
    '--ump-tag-text': string;
    '--ump-tag-bg': string;
    '--ump-coupon-bg': string;
    '--ump-border': string;
    '--ump-start-bg': string;
    '--ump-end-bg': string;
};

/**
 * 成套配色基调，取自 amy-spas-ui「系统管理 → 小程序样式」的 PRESET_GROUPS：
 * 每个色相族内部自洽（渐变两端 / 雾底 / 深强调同族派生），整体低饱和通透，
 * 避免原版 13 个高饱和纯色主题彼此冲突、按钮与标签对比失衡。
 * 排列按「冷调 → 中性 → 暖调 → 紫调」过渡，方便按气质快速挑选。
 */
type PresetGroup = {
    themeId: number;
    name: string;
    desc: string;
    /** 渐变起点（浅） */
    primary: string;
    /** 商城主色 --general（中明度） */
    primaryLight: string;
    /** 极浅雾底：导航、副色底 */
    navBackground: string;
    /** 卡片基准色（与 primaryLight 同族） */
    cardBackground: string;
    /** 同族深强调色：价格、图标、选中文字 */
    tabSelectedColor: string;
};

const PRESET_GROUPS: PresetGroup[] = [
    // ———— 冷调清爽 ————
    {
        themeId: 1,
        name: '天青 · 月白',
        desc: '清爽首选',
        primary: '#A8D8F0',
        primaryLight: '#5B9BD5',
        navBackground: '#EAF3F9',
        cardBackground: '#5B9BD5',
        tabSelectedColor: '#2E6FA8',
    },
    {
        themeId: 2,
        name: '海盐 · 晴空',
        desc: '干净通透',
        primary: '#A8E0DE',
        primaryLight: '#4FA8A8',
        navBackground: '#EAF4F4',
        cardBackground: '#4FA8A8',
        tabSelectedColor: '#2A7575',
    },
    {
        themeId: 3,
        name: '薄荷 · 晨雾',
        desc: '轻盈自然',
        primary: '#B8E6D5',
        primaryLight: '#5FB89A',
        navBackground: '#EAF3EE',
        cardBackground: '#5FB89A',
        tabSelectedColor: '#2E7D63',
    },
    {
        themeId: 4,
        name: '青瓷 · 茶烟',
        desc: '东方清雅',
        primary: '#BEDBBD',
        primaryLight: '#74B372',
        navBackground: '#F1F7F1',
        cardBackground: '#74B372',
        tabSelectedColor: '#457C43',
    },
    {
        themeId: 5,
        name: '雾霾 · 远山',
        desc: '冷静克制',
        primary: '#BBCADD',
        primaryLight: '#6E8EB7',
        navBackground: '#F0F3F7',
        cardBackground: '#6E8EB7',
        tabSelectedColor: '#3F5B80',
    },
    // ———— 中性高级 ————
    {
        themeId: 6,
        name: '石墨 · 雾灰',
        desc: '极简高级',
        primary: '#C6CAD2',
        primaryLight: '#868EA0',
        navBackground: '#F3F3F5',
        cardBackground: '#868EA0',
        tabSelectedColor: '#545C6B',
    },
    // ———— 温柔暖调 ————
    {
        themeId: 7,
        name: '奶油 · 象牙',
        desc: '温润奶油',
        primary: '#F0EADD',
        primaryLight: '#D7C8AA',
        navBackground: '#F9F6F2',
        cardBackground: '#D7C8AA',
        tabSelectedColor: '#816837',
    },
    {
        themeId: 8,
        name: '米白 · 燕麦',
        desc: '素净低饱',
        primary: '#EBE8E3',
        primaryLight: '#CAC2B8',
        navBackground: '#F7F6F4',
        cardBackground: '#CAC2B8',
        tabSelectedColor: '#706451',
    },
    {
        themeId: 9,
        name: '珊瑚 · 蜜桃',
        desc: '温暖明媚',
        primary: '#ECB9AC',
        primaryLight: '#D66A4F',
        navBackground: '#FAF0ED',
        cardBackground: '#D66A4F',
        tabSelectedColor: '#9B3C24',
    },
    {
        themeId: 10,
        name: '香槟 · 云雾',
        desc: '轻奢不腻',
        primary: '#F7E3B8',
        primaryLight: '#D9B871',
        navBackground: '#F6F2E9',
        cardBackground: '#D9B871',
        tabSelectedColor: '#96702C',
    },
    {
        themeId: 11,
        name: '奶咖 · 焦糖',
        desc: '醇厚柔和',
        primary: '#E1CCB7',
        primaryLight: '#C09365',
        navBackground: '#F8F4EF',
        cardBackground: '#C09365',
        tabSelectedColor: '#886037',
    },
    // ———— 梦幻紫调 ————
    {
        themeId: 12,
        name: '紫罗兰 · 丁香',
        desc: '温柔梦幻',
        primary: '#D6C8F0',
        primaryLight: '#9A82D4',
        navBackground: '#F2EEF8',
        cardBackground: '#9A82D4',
        tabSelectedColor: '#6A52A8',
    },
    {
        themeId: 13,
        name: '暮山 · 雾紫',
        desc: '含蓄浪漫',
        primary: '#CBBDDB',
        primaryLight: '#9072B3',
        navBackground: '#F4F1F7',
        cardBackground: '#9072B3',
        tabSelectedColor: '#5E437C',
    },
];

/* ===== 同色族派生：只给 5 个基色，整套 33 个变量自动算出，保证内部协调 ===== */

const clamp = (v: number) => Math.max(0, Math.min(255, Math.round(v)));

function hexToRgb(hex: string): [number, number, number] {
    const h = hex.replace('#', '');
    const full = h.length === 3 ? h.split('').map((c) => c + c).join('') : h;
    const n = parseInt(full.slice(0, 6), 16);
    return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
}

const toHex = (rgb: [number, number, number]) =>
    `#${rgb.map((v) => clamp(v).toString(16).padStart(2, '0')).join('')}`;

/** 与白/黑按比例混合，得到同色相的浅色阶与深色阶 */
function mix(from: string, to: string, ratio: number): string {
    const a = hexToRgb(from);
    const b = hexToRgb(to);
    return toHex([
        a[0] + (b[0] - a[0]) * ratio,
        a[1] + (b[1] - a[1]) * ratio,
        a[2] + (b[2] - a[2]) * ratio,
    ]);
}

/** 感知亮度，决定主色底上用白字还是深字（雾色偏亮时白字会糊） */
function luminance(hex: string): number {
    const [r, g, b] = hexToRgb(hex);
    return (0.299 * r + 0.587 * g + 0.114 * b) / 255;
}

function derivePalette(group: PresetGroup): ThemePalette {
    const main = group.primaryLight;
    const deep = group.tabSelectedColor;
    const fog = group.navBackground;
    const soft = group.primary;
    const mainText = luminance(main) > 0.65 ? '#1f2329' : '#ffffff';
    const light3 = mix(main, '#ffffff', 0.3);
    const light5 = mix(main, '#ffffff', 0.5);
    const light7 = mix(main, '#ffffff', 0.7);
    const light8 = mix(main, '#ffffff', 0.8);
    const light9 = mix(main, '#ffffff', 0.9);
    const tagBg = mix(fog, '#ffffff', 0.35);
    return {
        themeId: group.themeId,
        '--general': main,
        '--main-bg': main,
        '--main-bg-gradient': main,
        '--main-text': mainText,
        '--vice-bg': fog,
        '--vice-text': deep,
        '--icon': deep,
        '--price': deep,
        '--tag-text': deep,
        '--tag-bg': tagBg,
        '--primary-light-3': light3,
        '--primary-light-5': light5,
        '--primary-light-7': light7,
        '--primary-light-8': light8,
        '--primary-light-9': light9,
        '--primary-dark-2': mix(main, '#000000', 0.2),
        '--ump-main-bg': main,
        '--ump-main-text': mainText,
        '--ump-vice-bg': fog,
        '--ump-vice-text': deep,
        '--ump-icon': deep,
        '--ump-price': deep,
        '--ump-tag-text': deep,
        '--ump-tag-bg': tagBg,
        '--ump-coupon-bg': light9,
        '--ump-border': light7,
        '--ump-start-bg': soft,
        '--ump-end-bg': main,
    };
}

const PALETTES: ThemePalette[] = PRESET_GROUPS.map(derivePalette);

/** 预览色卡顺序与 amy-spas-ui 一致：渐变起 → 渐变止 → 雾底 → 卡片底 → 深强调 */
const SWATCH_KEYS: (keyof PresetGroup)[] = [
    'primary',
    'primaryLight',
    'navBackground',
    'cardBackground',
    'tabSelectedColor',
];

type ThemeFormState = Record<string, string | number | undefined>;

export default function ThemeStylePage() {
    const {message} = App.useApp();
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [themeState, setThemeState] = useState<ThemeFormState>({themeId: 1});
    /** 会员端仍在用旧版高饱和主题时给一次明确提示，避免「后台显示新色、小程序仍旧色」 */
    const [legacy, setLegacy] = useState(false);

    const mergePalette = (base: ThemeFormState, palette: ThemePalette): ThemeFormState => {
        const {themeId, ...vars} = palette;
        return {...base, ...vars, themeId};
    };

    const load = async () => {
        setLoading(true);
        try {
            const result = await getThemeStyle();
            let current: ThemeFormState = {};
            if (result?.themeStyle) {
                try {
                    const parsed = JSON.parse(result.themeStyle) as ThemeFormState;
                    if (parsed && typeof parsed === 'object') current = parsed;
                } catch {
                    current = {};
                }
            }
            const themeId = Number(current.themeId) || 1;
            const palette = PALETTES.find((item) => item.themeId === themeId) ?? PALETTES[0]!;
            const stored = String(current['--general'] ?? '').toLowerCase();
            setLegacy(!!stored && stored !== palette['--general'].toLowerCase());
            setThemeState(mergePalette(current, palette));
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        void load();
    }, []);

    const selectPalette = (palette: ThemePalette) => {
        setThemeState((prev) => mergePalette(prev, palette));
    };

    const onSubmit = async () => {
        setSaving(true);
        try {
            const payload: ThemeFormState = {...themeState};
            delete payload.check;
            await saveThemeStyle(JSON.stringify(payload));
            message.success('保存成功');
            await load();
        } finally {
            setSaving(false);
        }
    };

    const activeId = Number(themeState.themeId) || 0;
    const activeGroup = PRESET_GROUPS.find((item) => item.themeId === activeId);
    const activePalette = PALETTES.find((item) => item.themeId === activeId) ?? PALETTES[0]!;
    const cssVar = (key: keyof ThemePalette, fallback = '#333') =>
        String(themeState[key] ?? activePalette[key] ?? fallback);

    return (
        <ShopPage
            title="主题风格"
            description="选择商城主题配色，保存后立即同步到会员端主题样式"
            icon={<BgColorsOutlined/>}
        >
            <Spin spinning={loading}>
                <Card bodyStyle={{padding: 0}}>
                    <div className="theme-style-wrap">
                        <div className="theme-style-head">
                            <Typography.Title level={5} style={{margin: 0}}>主题配色</Typography.Title>
                            <Typography.Text type="secondary">
                                成套快捷配色 · 同色族派生（主色 / 渐变 / 雾底 / 强调），点击整套套用
                            </Typography.Text>
                        </div>
                        <div className="theme-preset-grid">
                            {PRESET_GROUPS.map((group, index) => {
                                const active = group.themeId === activeId;
                                return (
                                    <button
                                        type="button"
                                        key={group.themeId}
                                        className={`theme-preset-card${active ? ' active' : ''}`}
                                        style={active ? {
                                            borderColor: PALETTES[index]!['--general'],
                                            boxShadow: `0 4px 14px ${PALETTES[index]!['--general']}33`,
                                        } : undefined}
                                        onClick={() => selectPalette(PALETTES[index]!)}
                                        title={SWATCH_KEYS.map((k) => `${k}: ${group[k]}`).join('\n')}
                                    >
                                        <span className="theme-preset-swatches">
                                            {SWATCH_KEYS.map((key) => (
                                                <span key={key} style={{background: String(group[key])}}/>
                                            ))}
                                        </span>
                                        <span className="theme-preset-name">
                                            {group.name}
                                            {active ? <CheckOutlined className="theme-preset-check"/> : null}
                                        </span>
                                        <span className="theme-preset-desc">{group.desc}</span>
                                    </button>
                                );
                            })}
                        </div>

                        <div className="theme-style-toolbar">
                            <Space size={10} wrap>
                                <Tag color={undefined} style={{
                                    color: cssVar('--price'),
                                    background: cssVar('--tag-bg'),
                                    borderColor: cssVar('--ump-border'),
                                }}>
                                    当前主题：{activeGroup?.name ?? '自定义配色'}
                                </Tag>
                                {legacy ? (
                                    <Typography.Text type="warning" style={{fontSize: 12}}>
                                        会员端仍是旧版高饱和配色，选择上方预设并保存后同步
                                    </Typography.Text>
                                ) : null}
                            </Space>
                            <Space size={10}>
                                <PermissionButton
                                    permission="shop:themeStyle:edit"
                                    type="primary"
                                    loading={saving}
                                    onClick={() => void onSubmit()}
                                >
                                    保存
                                </PermissionButton>
                                <Button icon={<ReloadOutlined/>} onClick={() => void load()}>重新读取</Button>
                            </Space>
                        </div>

                        <div className="theme-style-preview">
                            <Typography.Title level={5} style={{margin: '0 0 10px'}}>预览效果</Typography.Title>
                            <div className="theme-preview-row">
                                <div className="theme-preview-card">
                                    <div className="theme-preview-price" style={{color: cssVar('--price')}}>
                                        ¥395.00
                                    </div>
                                    <div className="theme-preview-tags">
                                        {['9折', '满100-10', '满300-40'].map((text) => (
                                            <span key={text} style={{
                                                color: cssVar('--vice-text'),
                                                background: cssVar('--vice-bg'),
                                            }}>{text}</span>
                                        ))}
                                    </div>
                                    <div className="theme-preview-btns">
                                        <span style={{color: cssVar('--vice-text'), background: cssVar('--vice-bg')}}>加入购物车</span>
                                        <span style={{color: cssVar('--main-text'), background: cssVar('--main-bg')}}>立即购买</span>
                                    </div>
                                </div>
                                <div className="theme-preview-card">
                                    <div className="theme-preview-price" style={{color: cssVar('--price')}}>
                                        ¥395.00
                                    </div>
                                    <div className="theme-preview-chips">
                                        <span style={{
                                            color: cssVar('--general'),
                                            border: `1px solid ${cssVar('--main-bg')}`,
                                        }}>金色</span>
                                        <span style={{
                                            color: cssVar('--general'),
                                            border: `1px solid ${cssVar('--main-bg')}`,
                                        }}>XS</span>
                                    </div>
                                    <div className="theme-preview-btns">
                                        <span style={{color: cssVar('--vice-text'), background: cssVar('--vice-bg')}}>加入购物车</span>
                                        <span style={{color: cssVar('--main-text'), background: cssVar('--main-bg')}}>立即购买</span>
                                    </div>
                                </div>
                                <div className="theme-preview-card">
                                    <div className="theme-preview-price" style={{color: cssVar('--price')}}>
                                        积分 6666 · 余额 29999.00
                                    </div>
                                    <div className="theme-preview-btns">
                                        <span style={{color: cssVar('--main-text'), background: cssVar('--main-bg')}}>提交订单</span>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                </Card>
            </Spin>

            <style>{`
                .theme-style-wrap { padding: 24px; }
                .theme-style-head { display: flex; align-items: baseline; gap: 12px; flex-wrap: wrap; }
                .theme-preset-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(150px, 1fr)); gap: 12px; margin-top: 14px; }
                .theme-preset-card { display: flex; flex-direction: column; gap: 6px; padding: 10px; border: 1px solid rgba(0,0,0,.08); border-radius: 12px; background: #fff; cursor: pointer; text-align: left; transition: border-color .2s, box-shadow .2s, transform .2s; }
                .theme-preset-card:hover { transform: translateY(-2px); box-shadow: 0 6px 16px rgba(17,24,39,.10); }
                .theme-preset-swatches { display: flex; height: 30px; border-radius: 7px; overflow: hidden; }
                .theme-preset-swatches > span { flex: 1; }
                .theme-preset-name { display: flex; align-items: center; justify-content: space-between; font-size: 13px; font-weight: 600; color: rgba(0,0,0,.85); }
                .theme-preset-check { font-size: 12px; }
                .theme-preset-desc { font-size: 11px; color: rgba(0,0,0,.45); }
                .theme-style-toolbar { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; margin: 22px 0 8px; padding-top: 18px; border-top: 1px solid rgba(0,0,0,.06); }
                .theme-style-preview { margin-top: 8px; }
                .theme-preview-row { display: flex; flex-wrap: wrap; gap: 16px; }
                .theme-preview-card { width: 230px; min-height: 180px; border: 1px solid #eee; border-radius: 10px; padding: 14px; box-sizing: border-box; display: flex; flex-direction: column; justify-content: space-between; background: #fff; }
                .theme-preview-price { font-size: 18px; font-weight: 600; }
                .theme-preview-tags { display: flex; gap: 6px; flex-wrap: wrap; }
                .theme-preview-tags span { padding: 2px 8px; border-radius: 4px; font-size: 12px; }
                .theme-preview-chips { display: flex; gap: 8px; }
                .theme-preview-chips span { padding: 2px 10px; border-radius: 12px; font-size: 12px; }
                .theme-preview-btns { display: flex; gap: 8px; }
                .theme-preview-btns span { flex: 1; text-align: center; padding: 6px 0; border-radius: 14px; font-size: 12px; }
            `}</style>
        </ShopPage>
    );
}
