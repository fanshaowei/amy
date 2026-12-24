import {BgColorsOutlined, ReloadOutlined} from '@ant-design/icons';
import {App, Button, Card, Spin, Typography} from 'antd';
import {useEffect, useState} from 'react';
import {PermissionButton} from '@/components/PermissionButton';
import {ShopPage} from '../../ShopPage';
import {getThemeStyle, saveThemeStyle} from '@/services/shop/decorate';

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

/** 对齐原版 ThemeStyle/Info.vue 的 13 套主题配色 */
const PALETTES: ThemePalette[] = [
    {
        themeId: 1,
        '--general': '#4a90e2',
        '--main-bg': '#4a90e2',
        '--main-bg-gradient': '#4a90e2',
        '--main-text': '#ffffff',
        '--vice-bg': '#D6E9FC',
        '--vice-text': '#0080FF',
        '--icon': '#0080FF',
        '--price': '#0080FF',
        '--tag-text': '#0080FF',
        '--tag-bg': '#E5F2FF',
        '--primary-light-3': '#4a90e2db',
        '--primary-light-5': '#a5c8f1',
        '--primary-light-7': '#c9def6',
        '--primary-light-8': '#dbe9f9',
        '--primary-light-9': '#edf4fc',
        '--primary-dark-2': '#3b73b5',
        '--ump-main-bg': '#4a90e2',
        '--ump-main-text': '#ffffff',
        '--ump-vice-bg': '#D6E9FC',
        '--ump-vice-text': '#0080FF',
        '--ump-icon': '#0080FF',
        '--ump-price': '#0080FF',
        '--ump-tag-text': '#0080FF',
        '--ump-tag-bg': '#E5F2FF',
        '--ump-coupon-bg': '#F2F8FF',
        '--ump-border': '#CCE4FF',
        '--ump-start-bg': '#00B8FF',
        '--ump-end-bg': '#0078EF',
    },
    {
        themeId: 2,
        '--general': '#ff4444',
        '--main-bg': '#ff4444',
        '--main-bg-gradient': '#ff4444',
        '--main-text': '#ffffff',
        '--vice-bg': '#ff8855',
        '--vice-text': '#fff',
        '--icon': '#FC0000',
        '--price': '#FC0000',
        '--tag-text': '#CF0000',
        '--tag-bg': '#FFF2F2',
        '--primary-light-3': '#ff7c7c',
        '--primary-light-5': '#ffa2a2',
        '--primary-light-7': '#ffc7c7',
        '--primary-light-8': '#ffdada',
        '--primary-light-9': '#ffecec',
        '--primary-dark-2': '#cc3636',
        '--ump-main-bg': '#ff4444',
        '--ump-main-text': '#ffffff',
        '--ump-vice-bg': '#ff8855',
        '--ump-vice-text': '#fff',
        '--ump-icon': '#FC0000',
        '--ump-price': '#FC0000',
        '--ump-tag-text': '#CF0000',
        '--ump-tag-bg': '#FFF2F2',
        '--ump-coupon-bg': '#FFF2F2',
        '--ump-border': '#FFCCCC',
        '--ump-start-bg': '#F86F30',
        '--ump-end-bg': '#E91717',
    },
    {
        themeId: 3,
        '--general': '#ff5e15',
        '--main-bg': '#ff5e15',
        '--main-bg-gradient': '#ff5e15',
        '--main-text': '#ffffff',
        '--vice-bg': '#FF9300',
        '--vice-text': '#ffffff',
        '--icon': '#ff5e15',
        '--price': '#ff5e15',
        '--tag-text': '#ff5e15',
        '--tag-bg': '#FFEDE6',
        '--primary-light-3': '#ff8e5b',
        '--primary-light-5': '#ffaf8a',
        '--primary-light-7': '#ffcfb9',
        '--primary-light-8': '#ffdfd0',
        '--primary-light-9': '#ffefe8',
        '--primary-dark-2': '#cc4b11',
        '--ump-main-bg': '#ff5e15',
        '--ump-main-text': '#ffffff',
        '--ump-vice-bg': '#FF9300',
        '--ump-vice-text': '#ffffff',
        '--ump-icon': '#ff5e15',
        '--ump-price': '#ff5e15',
        '--ump-tag-text': '#ff5e15',
        '--ump-tag-bg': '#FFEDE6',
        '--ump-coupon-bg': '#FFF6F2',
        '--ump-border': '#FFDCCC',
        '--ump-start-bg': '#FF8C20',
        '--ump-end-bg': '#FF4300',
    },
    {
        themeId: 4,
        '--general': '#ff547b',
        '--main-bg': '#ff547b',
        '--main-bg-gradient': '#ff547b',
        '--main-text': '#ffffff',
        '--vice-bg': '#FFE6E8',
        '--vice-text': '#ff547b',
        '--icon': '#ff547b',
        '--price': '#ff547b',
        '--tag-text': '#ff547b',
        '--tag-bg': '#FFF2F5',
        '--primary-light-3': '#ff87a3',
        '--primary-light-5': '#ffaabd',
        '--primary-light-7': '#ffccd7',
        '--primary-light-8': '#ffdde5',
        '--primary-light-9': '#ffeef2',
        '--primary-dark-2': '#cc4362',
        '--ump-main-bg': '#ff547b',
        '--ump-main-text': '#ffffff',
        '--ump-vice-bg': '#FFE6E8',
        '--ump-vice-text': '#ff547b',
        '--ump-icon': '#ff547b',
        '--ump-price': '#ff547b',
        '--ump-tag-text': '#ff547b',
        '--ump-tag-bg': '#FFF2F5',
        '--ump-coupon-bg': '#FFF2F5',
        '--ump-border': '#FFCCD8',
        '--ump-start-bg': '#FF44A3',
        '--ump-end-bg': '#FF4063',
    },
    {
        themeId: 5,
        '--general': '#FF4444',
        '--main-bg': '#FF4444',
        '--main-bg-gradient': '#FF4444',
        '--main-text': '#ffffff',
        '--vice-bg': '#555555',
        '--vice-text': '#ffffff',
        '--icon': '#FC0000',
        '--price': '#FC0000',
        '--tag-text': '#CF0000',
        '--tag-bg': '#FFF2F2',
        '--primary-light-3': '#ff7c7c',
        '--primary-light-5': '#ffa2a2',
        '--primary-light-7': '#ffc7c7',
        '--primary-light-8': '#ffdada',
        '--primary-light-9': '#ffecec',
        '--primary-dark-2': '#cc3636',
        '--ump-main-bg': '#FF4444',
        '--ump-main-text': '#ffffff',
        '--ump-vice-bg': '#555555',
        '--ump-vice-text': '#ffffff',
        '--ump-icon': '#FC0000',
        '--ump-price': '#FC0000',
        '--ump-tag-text': '#CF0000',
        '--ump-tag-bg': '#FFF2F2',
        '--ump-coupon-bg': '#FFF2F2',
        '--ump-border': '#FFCCCC',
        '--ump-start-bg': '#FF8544',
        '--ump-end-bg': '#FF2E2E',
    },
    {
        themeId: 6,
        '--general': '#FCC600',
        '--main-bg': '#FCC600',
        '--main-bg-gradient': '#FCC600',
        '--main-text': '#ffffff',
        '--vice-bg': '#1D262E',
        '--vice-text': '#ffffff',
        '--icon': '#FCC600',
        '--price': '#FCC600',
        '--tag-text': '#FCC600',
        '--tag-bg': '#FFF4CD',
        '--primary-light-3': '#fdd74d',
        '--primary-light-5': '#fee380',
        '--primary-light-7': '#feeeb3',
        '--primary-light-8': '#fef4cc',
        '--primary-light-9': '#fff9e6',
        '--primary-dark-2': '#ca9e00',
        '--ump-main-bg': '#FCC600',
        '--ump-main-text': '#ffffff',
        '--ump-vice-bg': '#1D262E',
        '--ump-vice-text': '#ffffff',
        '--ump-icon': '#FCC600',
        '--ump-price': '#FCC600',
        '--ump-tag-text': '#FCC600',
        '--ump-tag-bg': '#FFF4CD',
        '--ump-coupon-bg': '#FFFCF2',
        '--ump-border': '#FFF3CC',
        '--ump-start-bg': '#FF5B00',
        '--ump-end-bg': '#FFBF25',
    },
    {
        themeId: 7,
        '--general': '#65c4aa',
        '--main-bg': '#65c4aa',
        '--main-bg-gradient': '#65c4aa',
        '--main-text': '#ffffff',
        '--vice-bg': '#D9F6EF',
        '--vice-text': '#65c4aa',
        '--icon': '#65c4aa',
        '--price': '#65c4aa',
        '--tag-text': '#65c4aa',
        '--tag-bg': '#F2FFFC',
        '--primary-light-3': '#93d6c4',
        '--primary-light-5': '#b2e2d5',
        '--primary-light-7': '#d1ede6',
        '--primary-light-8': '#e0f3ee',
        '--primary-light-9': '#f0f9f7',
        '--primary-dark-2': '#519d88',
        '--ump-main-bg': '#65c4aa',
        '--ump-main-text': '#ffffff',
        '--ump-vice-bg': '#D9F6EF',
        '--ump-vice-text': '#65c4aa',
        '--ump-icon': '#65c4aa',
        '--ump-price': '#65c4aa',
        '--ump-tag-text': '#65c4aa',
        '--ump-tag-bg': '#F2FFFC',
        '--ump-coupon-bg': '#FFFCF2',
        '--ump-border': '#CCFFF3',
        '--ump-start-bg': '#00D1C9',
        '--ump-end-bg': '#00BB87',
    },
    {
        themeId: 8,
        '--general': '#09bb07',
        '--main-bg': '#09bb07',
        '--main-bg-gradient': '#09bb07',
        '--main-text': '#ffffff',
        '--vice-bg': '#383838',
        '--vice-text': '#ffffff',
        '--icon': '#09BB07',
        '--price': '#09BB07',
        '--tag-text': '#09BB07',
        '--tag-bg': '#E6F8E6',
        '--primary-light-3': '#53cf51',
        '--primary-light-5': '#84dd83',
        '--primary-light-7': '#b5ebb5',
        '--primary-light-8': '#cef1cd',
        '--primary-light-9': '#e6f8e6',
        '--primary-dark-2': '#079606',
        '--ump-main-bg': '#09bb07',
        '--ump-main-text': '#ffffff',
        '--ump-vice-bg': '#383838',
        '--ump-vice-text': '#ffffff',
        '--ump-icon': '#09BB07',
        '--ump-price': '#09BB07',
        '--ump-tag-text': '#09BB07',
        '--ump-tag-bg': '#E6F8E6',
        '--ump-coupon-bg': '#F2FFF2',
        '--ump-border': '#CCFFCC',
        '--ump-start-bg': '#10C80E',
        '--ump-end-bg': '#00A630',
    },
    {
        themeId: 9,
        '--general': '#63be72',
        '--main-bg': '#63be72',
        '--main-bg-gradient': '#63be72',
        '--main-text': '#ffffff',
        '--vice-bg': '#E1F4E3',
        '--vice-text': '#6CBE72',
        '--icon': '#6CBE72',
        '--price': '#6CBE72',
        '--tag-text': '#6CBE72',
        '--tag-bg': '#F0F8F0',
        '--primary-light-3': '#92d29c',
        '--primary-light-5': '#b1dfb9',
        '--primary-light-7': '#d0ecd5',
        '--primary-light-8': '#e0f2e3',
        '--primary-light-9': '#eff9f1',
        '--primary-dark-2': '#4f985b',
        '--ump-main-bg': '#63be72',
        '--ump-main-text': '#ffffff',
        '--ump-vice-bg': '#E1F4E3',
        '--ump-vice-text': '#6CBE72',
        '--ump-icon': '#6CBE72',
        '--ump-price': '#6CBE72',
        '--ump-tag-text': '#6CBE72',
        '--ump-tag-bg': '#F0F8F0',
        '--ump-coupon-bg': '#F2FFF4',
        '--ump-border': '#CCFFD4',
        '--ump-start-bg': '#57D8AE',
        '--ump-end-bg': '#4CBA54',
    },
    {
        themeId: 10,
        '--general': '#c3a769',
        '--main-bg': '#c3a769',
        '--main-bg-gradient': '#c3a769',
        '--main-text': '#ffffff',
        '--vice-bg': '#F3EEE1',
        '--vice-text': '#C3A769',
        '--icon': '#C3A769',
        '--price': '#C3A769',
        '--tag-text': '#C3A769',
        '--tag-bg': '#F9F6F0',
        '--primary-light-3': '#d5c196',
        '--primary-light-5': '#e1d3b4',
        '--primary-light-7': '#ede5d2',
        '--primary-light-8': '#f3ede1',
        '--primary-light-9': '#f9f6f0',
        '--primary-dark-2': '#9c8654',
        '--ump-main-bg': '#c3a769',
        '--ump-main-text': '#ffffff',
        '--ump-vice-bg': '#F3EEE1',
        '--ump-vice-text': '#C3A769',
        '--ump-icon': '#C3A769',
        '--ump-price': '#C3A769',
        '--ump-tag-text': '#C3A769',
        '--ump-tag-bg': '#F9F6F0',
        '--ump-coupon-bg': '#FFFBF2',
        '--ump-border': '#FFEFCC',
        '--ump-start-bg': '#B18836',
        '--ump-end-bg': '#DEB155',
    },
    {
        themeId: 11,
        '--general': '#2f2f34',
        '--main-bg': '#2f2f34',
        '--main-bg-gradient': '#2f2f34',
        '--main-text': '#ffffff',
        '--vice-bg': '#EBECF2',
        '--vice-text': '#2F2F34',
        '--icon': '#2F2F34',
        '--price': '#2F2F34',
        '--tag-text': '#2F2F34',
        '--tag-bg': '#EAEAEA',
        '--primary-light-3': '#6d6d71',
        '--primary-light-5': '#97979a',
        '--primary-light-7': '#c1c1c2',
        '--primary-light-8': '#d5d5d6',
        '--primary-light-9': '#eaeaeb',
        '--primary-dark-2': '#26262a',
        '--ump-main-bg': '#2f2f34',
        '--ump-main-text': '#ffffff',
        '--ump-vice-bg': '#EBECF2',
        '--ump-vice-text': '#2F2F34',
        '--ump-icon': '#2F2F34',
        '--ump-price': '#2F2F34',
        '--ump-tag-text': '#2F2F34',
        '--ump-tag-bg': '#EAEAEA',
        '--ump-coupon-bg': '#F2F2FF',
        '--ump-border': '#CCCCFF',
        '--ump-start-bg': '#383D46',
        '--ump-end-bg': '#2E333D',
    },
    {
        themeId: 12,
        '--general': '#884cff',
        '--main-bg': '#884cff',
        '--main-bg-gradient': '#884cff',
        '--main-text': '#ffffff',
        '--vice-bg': '#EFE6FF',
        '--vice-text': '#884cff',
        '--icon': '#884cff',
        '--price': '#884cff',
        '--tag-text': '#884cff',
        '--tag-bg': '#F3EDFF',
        '--primary-light-3': '#ac82ff',
        '--primary-light-5': '#c4a6ff',
        '--primary-light-7': '#dbc9ff',
        '--primary-light-8': '#e7dbff',
        '--primary-light-9': '#f3edff',
        '--primary-dark-2': '#6d3dcc',
        '--ump-main-bg': '#884cff',
        '--ump-main-text': '#ffffff',
        '--ump-vice-bg': '#EFE6FF',
        '--ump-vice-text': '#884cff',
        '--ump-icon': '#884cff',
        '--ump-price': '#884cff',
        '--ump-tag-text': '#884cff',
        '--ump-tag-bg': '#F3EDFF',
        '--ump-coupon-bg': '#F7F2FF',
        '--ump-border': '#E0CCFF',
        '--ump-start-bg': '#CF4BF6',
        '--ump-end-bg': '#5F35EB',
    },
    {
        themeId: 13,
        '--general': '#EE0A24',
        '--main-bg': '#EE0A24',
        '--main-bg-gradient': '#EE0A24',
        '--main-text': '#ffffff',
        '--vice-bg': '#FF9518FF',
        '--vice-text': '#ffffff',
        '--icon': '#EE0A24',
        '--price': '#EE0A24',
        '--tag-text': '#EE0A24',
        '--tag-bg': '#FDE6E9',
        '--primary-light-3': '#f35466',
        '--primary-light-5': '#f78592',
        '--primary-light-7': '#fab6bd',
        '--primary-light-8': '#fcced3',
        '--primary-light-9': '#fde7e9',
        '--primary-dark-2': '#be081d',
        '--ump-main-bg': '#EE0A24',
        '--ump-main-text': '#ffffff',
        '--ump-vice-bg': 'linear-gradient(to right, #FFD01E, #FF8917)',
        '--ump-vice-text': '#ffffff',
        '--ump-icon': '#EE0A24',
        '--ump-price': '#EE0A24',
        '--ump-tag-text': '#EE0A24',
        '--ump-tag-bg': '#FDE6E9',
        '--ump-coupon-bg': '#FFF2F4',
        '--ump-border': '#FCCED3',
        '--ump-start-bg': '#FF6034',
        '--ump-end-bg': '#EE0A24',
    },
];

type ThemeFormState = Record<string, string | number | undefined>;

export default function ThemeStylePage() {
    const {message} = App.useApp();
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [themeState, setThemeState] = useState<ThemeFormState>({themeId: 1});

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
            const palette: ThemePalette = PALETTES.find((item) => item.themeId === themeId) ?? PALETTES[0]!;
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

    return (
        <ShopPage
            title="主题风格"
            description="选择商城主题配色，保存后立即同步到会员端主题样式"
            icon={<BgColorsOutlined/>}
        >
            <Spin spinning={loading}>
                <Card bodyStyle={{padding: 0}}>
                    <div className="theme-style-wrap">
                        <div className="theme-style-left">
                            <Typography.Title level={5} style={{marginTop: 0}}>主题配色</Typography.Title>
                            <div className="theme-color-list">
                                {PALETTES.map((palette) => {
                                    const active = palette.themeId === activeId;
                                    return (
                                        <div
                                            key={palette.themeId}
                                            className={`theme-color-card${active ? ' active' : ''}`}
                                            title={`主题 ${palette.themeId}`}
                                            onClick={() => selectPalette(palette)}
                                        >
                                            <div style={{background: palette['--main-bg']}}/>
                                            <div style={{background: palette['--vice-bg']}}/>
                                        </div>
                                    );
                                })}
                            </div>
                            <div style={{marginTop: 32, display: 'flex', gap: 10}}>
                                <PermissionButton
                                    permission="shop:themeStyle:edit"
                                    type="primary"
                                    loading={saving}
                                    onClick={() => void onSubmit()}
                                >
                                    保存
                                </PermissionButton>
                                <Button icon={<ReloadOutlined/>} onClick={() => void load()}>重新读取</Button>
                            </div>
                            <Typography.Text type="secondary" style={{display: 'block', marginTop: 10}}>
                                当前主题：主题 {activeId}
                            </Typography.Text>
                        </div>

                        <div className="theme-style-right">
                            <Typography.Title level={5} style={{marginTop: 0}}>预览效果</Typography.Title>
                            <div className="theme-preview-row">
                                <div className="theme-preview-card">
                                    <div className="theme-preview-price" style={{color: String(themeState['--price'] ?? '#333')}}>
                                        ¥395.00
                                    </div>
                                    <div className="theme-preview-tags">
                                        {['9折', '满100-10', '满300-40'].map((text) => (
                                            <span
                                                key={text}
                                                style={{
                                                    color: String(themeState['--vice-text'] ?? '#fff'),
                                                    background: String(themeState['--vice-bg'] ?? '#eee'),
                                                }}
                                            >
                                                {text}
                                            </span>
                                        ))}
                                    </div>
                                    <div className="theme-preview-btns">
                                        <span style={{
                                            color: String(themeState['--vice-text'] ?? '#fff'),
                                            background: String(themeState['--vice-bg'] ?? '#eee'),
                                        }}>加入购物车</span>
                                        <span style={{
                                            color: String(themeState['--main-text'] ?? '#fff'),
                                            background: String(themeState['--main-bg'] ?? '#333'),
                                        }}>立即购买</span>
                                    </div>
                                </div>
                                <div className="theme-preview-card">
                                    <div className="theme-preview-price" style={{color: String(themeState['--price'] ?? '#333')}}>
                                        ¥395.00
                                    </div>
                                    <div className="theme-preview-chips">
                                        <span style={{
                                            color: String(themeState['--general'] ?? '#333'),
                                            border: `1px solid ${String(themeState['--main-bg'] ?? '#ccc')}`,
                                        }}>金色</span>
                                        <span style={{
                                            color: String(themeState['--general'] ?? '#333'),
                                            border: `1px solid ${String(themeState['--main-bg'] ?? '#ccc')}`,
                                        }}>XS</span>
                                    </div>
                                    <div className="theme-preview-btns">
                                        <span style={{
                                            color: String(themeState['--vice-text'] ?? '#fff'),
                                            background: String(themeState['--vice-bg'] ?? '#eee'),
                                        }}>加入购物车</span>
                                        <span style={{
                                            color: String(themeState['--main-text'] ?? '#fff'),
                                            background: String(themeState['--main-bg'] ?? '#333'),
                                        }}>立即购买</span>
                                    </div>
                                </div>
                                <div className="theme-preview-card">
                                    <div className="theme-preview-price" style={{color: String(themeState['--price'] ?? '#333')}}>
                                        积分 6666 · 余额 29999.00
                                    </div>
                                    <div className="theme-preview-btns">
                                        <span style={{
                                            color: String(themeState['--main-text'] ?? '#fff'),
                                            background: String(themeState['--main-bg'] ?? '#333'),
                                        }}>提交订单</span>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                </Card>
            </Spin>

            <style>{`
                .theme-style-wrap { display: flex; gap: 24px; padding: 24px; flex-wrap: wrap; }
                .theme-style-left { width: 320px; box-sizing: border-box; padding-right: 24px; border-right: 1px solid #eee; }
                .theme-style-right { flex: 1; min-width: 320px; }
                .theme-color-list { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 12px; }
                .theme-color-card { display: flex; width: 54px; height: 28px; padding: 2px; box-sizing: border-box; border: 2px solid transparent; border-radius: 4px; cursor: pointer; background: #fff; }
                .theme-color-card.active { border-color: #1677ff; box-shadow: 0 0 0 2px rgba(22,119,255,.15); }
                .theme-color-card > div { flex: 1; height: 20px; }
                .theme-color-card > div:first-child { border-radius: 2px 0 0 2px; }
                .theme-color-card > div:last-child { border-radius: 0 2px 2px 0; }
                .theme-preview-row { display: flex; flex-wrap: wrap; gap: 16px; margin-top: 12px; }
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
