import {Button, Input, InputNumber, Radio, Select, Slider, Space, Switch, Tooltip} from 'antd';
import {useState} from 'react';
import type {DecorateModuleItem} from '@/services/shop/decorate';
import {resolveNavImage} from '@/services/shop/decorate';
import {defaultBackgroundPic, defaultFrame, defaultIcoPic, defaultTitle} from './defaults';
import {HotareaEditor} from './HotareaEditor';
import {CategoryIdControl, ColorControl, LinkControl, PicControl, ProductIdsControl} from './Selectors';

/** 原版 notice/Edit.vue 公告图标默认值 */
/** 原版各模块 Edit.vue 的 h3 标题（左侧工具栏名称与面板标题在原版中并不相同） */
const PANEL_TITLES: Record<string, string> = {
    imageAd: '图片广告',
    imageSquareAd: '模块图片广告',
    imageHotarea: '绘制热区',
    imageNav: '图文导航',
    product: '商品',
    notice: '公告',
    titleAd: '文本标题',
    searchBar: '商品搜索',
    whiteLine: '空白分割',
    whiteBlank: '空白辅助',
    catNav: '分类导航',
    article: '文章列表',
    coupon: '优惠券',
    seckill: '秒杀',
};

const assetSrc = (raw?: string | null): string => {
    if (!raw) return '';
    let value = String(raw).trim();
    if (!value) return '';
    while (/^https?:\/\/oss\.tigshop\.com\/https?:\/\//i.test(value)) {
        value = value.replace(/^https?:\/\/oss\.tigshop\.com\//i, '');
    }
    if (/^(img|gallery)\//i.test(value)) return `https://oss.tigshop.com/${value}`;
    return resolveNavImage(value);
};

const defaultNoticeIcon = {
    picUrl: 'https://oss.tigshop.com/img/gallery/202508/1754895669bP3iJSUiXSBoRB1VQq.png',
    picThumb: 'https://oss.tigshop.com/img/gallery/202508/1754895669bP3iJSUiXSBoRB1VQq.png',
};

function Field({label, value, children}: {label: string; value?: React.ReactNode; children: React.ReactNode}) {
    return (
        <div className="dec-edit-group">
            <div className="dec-edit-group-title">
                <div className="label">{label}</div>
                {value !== undefined && value !== null && value !== '' ? <div className="value">{value}</div> : null}
            </div>
            <div className="dec-edit-group-con">
                <div className="dv-field-control">{children}</div>
            </div>
        </div>
    );
}

function NumberInput({value, onChange, min = 0, max}: {value?: number; onChange: (value: number) => void; min?: number; max?: number}) {
    return (
        <InputNumber
            value={value ?? 0}
            min={min}
            max={max}
            style={{width: '100%'}}
            onChange={(val) => onChange(Number(val ?? 0))}
        />
    );
}

/** 对齐原版 el-slider show-input（滑块 + 数字输入） */
function SliderInput({
    value,
    onChange,
    min = 0,
    max = 30,
}: {
    value?: number;
    onChange: (value: number) => void;
    min?: number;
    max?: number;
}) {
    const num = Number(value ?? 0);
    const current = Number.isFinite(num) ? num : 0;
    return (
        <div className="dec-range-group dv-range-group">
            <Slider min={min} max={max} value={current} onChange={(val) => onChange(Number(val ?? 0))}/>
            <InputNumber
                min={min}
                max={max}
                value={current}
                controls={false}
                style={{width: 64, flex: 'none'}}
                onChange={(val) => onChange(Number(val ?? 0))}
            />
        </div>
    );
}

/** 原版模板/样式图标（原版使用装饰图标字体，这里用等价线框小图替代） */
function TplIcon({kind}: {kind: string}) {
    const base = {
        width: 20,
        height: 20,
        viewBox: '0 0 20 20',
        fill: 'none',
        stroke: 'currentColor',
        strokeWidth: 1,
    };
    switch (kind) {
        case 'one':
            return (
                <svg {...base}>
                    <rect x="2" y="4" width="16" height="12" rx="1"/>
                </svg>
            );
        case 'carousel':
            return (
                <svg {...base}>
                    <rect x="2" y="3" width="16" height="11" rx="1"/>
                    <circle cx="7" cy="16.5" r="0.9" fill="currentColor" stroke="none"/>
                    <circle cx="10" cy="16.5" r="0.9" fill="currentColor" stroke="none"/>
                    <circle cx="13" cy="16.5" r="0.9" fill="currentColor" stroke="none"/>
                </svg>
            );
        case 'big':
            return (
                <svg {...base}>
                    <rect x="2" y="4" width="12" height="12" rx="1"/>
                    <path d="M16.5 5v10" strokeDasharray="2 1.5"/>
                </svg>
            );
        case 'small':
            return (
                <svg {...base}>
                    <rect x="2" y="4" width="7" height="12" rx="1"/>
                    <rect x="11" y="4" width="7" height="12" rx="1" strokeDasharray="2 1.5"/>
                </svg>
            );
        case 'row2':
            return (
                <svg {...base}>
                    <rect x="2" y="4" width="7.5" height="12" rx="1"/>
                    <rect x="10.5" y="4" width="7.5" height="12" rx="1"/>
                </svg>
            );
        case 'row3':
            return (
                <svg {...base}>
                    <rect x="2" y="4" width="4.4" height="12" rx="1"/>
                    <rect x="7.8" y="4" width="4.4" height="12" rx="1"/>
                    <rect x="13.6" y="4" width="4.4" height="12" rx="1"/>
                </svg>
            );
        case 'row4':
            return (
                <svg {...base}>
                    <rect x="2" y="4" width="3.2" height="12" rx="0.8"/>
                    <rect x="6.3" y="4" width="3.2" height="12" rx="0.8"/>
                    <rect x="10.6" y="4" width="3.2" height="12" rx="0.8"/>
                    <rect x="14.9" y="4" width="3.2" height="12" rx="0.8"/>
                </svg>
            );
        case 'grid4':
            return (
                <svg {...base}>
                    <rect x="2" y="4" width="7.5" height="5.5" rx="1"/>
                    <rect x="10.5" y="4" width="7.5" height="5.5" rx="1"/>
                    <rect x="2" y="10.5" width="7.5" height="5.5" rx="1"/>
                    <rect x="10.5" y="10.5" width="7.5" height="5.5" rx="1"/>
                </svg>
            );
        case 'left1right2':
            return (
                <svg {...base}>
                    <rect x="2" y="4" width="7.5" height="12" rx="1"/>
                    <rect x="10.5" y="4" width="7.5" height="5.5" rx="1"/>
                    <rect x="10.5" y="10.5" width="7.5" height="5.5" rx="1"/>
                </svg>
            );
        case 'left1right3':
            return (
                <svg {...base}>
                    <rect x="2" y="4" width="7.5" height="12" rx="1"/>
                    <rect x="10.5" y="4" width="7.5" height="5.5" rx="1"/>
                    <rect x="10.5" y="10.5" width="3.5" height="5.5" rx="1"/>
                    <rect x="14.5" y="10.5" width="3.5" height="5.5" rx="1"/>
                </svg>
            );
        case 'top1bottom2':
            return (
                <svg {...base}>
                    <rect x="2" y="4" width="16" height="5.5" rx="1"/>
                    <rect x="2" y="10.5" width="7.5" height="5.5" rx="1"/>
                    <rect x="10.5" y="10.5" width="7.5" height="5.5" rx="1"/>
                </svg>
            );
        case 'indicator1':
            return (
                <svg {...base}>
                    <rect x="2" y="4" width="16" height="11" rx="1"/>
                    <path d="M6 17h2M9 17h2M12 17h2" strokeWidth="1.4"/>
                </svg>
            );
        case 'indicator2':
            return (
                <svg {...base}>
                    <rect x="2" y="4" width="16" height="11" rx="1"/>
                    <circle cx="7" cy="17" r="0.9" fill="currentColor" stroke="none"/>
                    <circle cx="10" cy="17" r="0.9" fill="currentColor" stroke="none"/>
                    <circle cx="13" cy="17" r="0.9" fill="currentColor" stroke="none"/>
                </svg>
            );
        case 'hybrid':
            return (
                <svg {...base}>
                    <rect x="2" y="4" width="10" height="12" rx="1"/>
                    <rect x="13.5" y="4" width="4.5" height="5.5" rx="1"/>
                    <rect x="13.5" y="10.5" width="4.5" height="5.5" rx="1"/>
                </svg>
            );
        case 'list':
            return (
                <svg {...base}>
                    <rect x="2" y="4" width="16" height="12" rx="1"/>
                    <rect x="4" y="6" width="4.5" height="4.5" rx="0.6"/>
                    <path d="M10 7h6M10 9.5h5M4 13h12"/>
                </svg>
            );
        case 'swipe':
            return (
                <svg {...base}>
                    <rect x="2" y="4" width="9" height="12" rx="1"/>
                    <path d="M13 5v10" strokeDasharray="2 1.5"/>
                    <path d="M15.2 7.5l2.2 2.5-2.2 2.5"/>
                </svg>
            );
        default:
            return (
                <svg {...base}>
                    <rect x="2" y="4" width="16" height="11" rx="1"/>
                    <rect x="11" y="15" width="6" height="3" rx="1.5"/>
                </svg>
            );
    }
}

/** 原版图标单选（选择模板 / 指示器样式） */
function TemplateRadio({
    value,
    options,
    onChange,
}: {
    value: number;
    options: Array<{value: number; tip: string; kind: string}>;
    onChange: (value: number) => void;
}) {
    return (
        <Radio.Group
            className="dec-radio-group dv-tpl-group"
            value={value}
            optionType="button"
            onChange={(e) => onChange(Number(e.target.value))}
            options={options.map((opt) => ({
                value: opt.value,
                label: (
                    <Tooltip title={opt.tip} placement="bottom" mouseEnterDelay={0.1}>
                        <span className="dv-tpl-ico">
                            <TplIcon kind={opt.kind}/>
                        </span>
                    </Tooltip>
                ),
            }))}
        />
    );
}

/** 原版 CommonActivityFrameEdit.vue selectLabel（标题栏右侧 value 展示当前选项） */
const PRODUCT_FIELD_LABELS: Record<string, Record<number, string>> = {
    goodsStyle: {1: '标准', 2: '投影', 3: '描边', 4: '透明底'},
    waterfall: {1: '启用', 0: '否'},
    goodsRadioStyle: {1: '直角', 2: '圆角'},
    textAlign: {1: '左对齐', 2: '居中对齐'},
    textWeight: {1: '常规体', 2: '加粗体'},
    goodsNameRow: {1: '1行', 2: '2行'},
    goodsNamePadding: {1: '有边距', 0: '无边距'},
    showName: {1: '显示', 0: '不显示'},
    showPrice: {1: '显示', 0: '不显示'},
    buyBtnStyle: {
        0: '不显示',
        1: '样式一',
        2: '样式二',
        3: '样式三',
        4: '样式四',
        5: '样式五',
        6: '样式六',
        7: '样式七',
        8: '样式八',
    },
};

/** 原版 product/Edit.vue 商品模板名称（标题栏右侧 value 展示） */
const PRODUCT_STYLE_LABELS: Record<number, string> = {
    1: '一行一个',
    2: '一行两个',
    3: '一行三个',
    4: '一大两小',
    5: '详细列表',
    6: '横向滑动',
    7: '轮播滑动',
};

function patchObject(module: Record<string, any>, key: string, patch: Record<string, any>) {
    return {...module, [key]: {...(module[key] || {}), ...patch}};
}

function ImageListEditor({
    items,
    onChange,
    withTitle,
}: {
    items: Array<Record<string, any>>;
    onChange: (next: Array<Record<string, any>>) => void;
    withTitle?: boolean;
}) {
    const list = Array.isArray(items) ? items : [];
    const updateAt = (index: number, patch: Record<string, any>) => {
        const next = list.map((item, i) => (i === index ? {...item, ...patch} : item));
        onChange(next);
    };
    const move = (index: number, delta: number) => {
        const target = index + delta;
        if (target < 0 || target >= list.length) return;
        const next = [...list];
        const moved = next.splice(index, 1)[0];
        if (!moved) return;
        next.splice(target, 0, moved);
        onChange(next);
    };
    return (
        <div className="dv-image-list">
            {list.map((item, index) => (
                <div className="dv-image-item" key={index}>
                    <div className="dv-image-item-head">
                        <span>图 {index + 1}</span>
                        <Space size={4}>
                            <Button size="small" type="text" disabled={index === 0} onClick={() => move(index, -1)}>↑</Button>
                            <Button size="small" type="text" disabled={index === list.length - 1} onClick={() => move(index, 1)}>↓</Button>
                            <Button size="small" type="text" danger onClick={() => onChange(list.filter((_, i) => i !== index))}>删除</Button>
                        </Space>
                    </div>
                    <PicControl
                        value={{picUrl: item.picUrl, picThumb: item.picThumb}}
                        onChange={(next) => updateAt(index, {picUrl: next.picUrl, picThumb: next.picThumb})}
                    />
                    {withTitle ? (
                        <Input
                            style={{marginTop: 6}}
                            value={item.picTitle || ''}
                            placeholder="建议10个字以内，可不填"
                            onChange={(e) => updateAt(index, {picTitle: e.target.value})}
                        />
                    ) : null}
                    <div style={{marginTop: 6}}>
                        <LinkControl value={item.picLink} onChange={(next) => updateAt(index, {picLink: next})}/>
                    </div>
                </div>
            ))}
            <Button
                block
                type="dashed"
                onClick={() => onChange([...list, {picUrl: '', picThumb: '', ...(withTitle ? {picTitle: ''} : {})}])}
            >
                + 添加图片
            </Button>
        </div>
    );
}

const TITLE_MODULES = ['imageAd', 'imageSquareAd', 'imageHotarea', 'product', 'seckill', 'titleAd'];
const FRAME_MODULES = [
    'imageAd',
    'imageSquareAd',
    'imageHotarea',
    'imageNav',
    'notice',
    'searchBar',
    'titleAd',
    'whiteLine',
];

function RadioRow({
    value,
    options,
    onChange,
}: {
    value: number;
    options: Array<{label: string; value: number}>;
    onChange: (value: number) => void;
}) {
    return (
        <Radio.Group
            className="dec-radio-group"
            value={value}
            optionType="button"
            options={options}
            onChange={(e) => onChange(Number(e.target.value))}
        />
    );
}

function ModuleSettings({
    item,
    onChange,
}: {
    item: DecorateModuleItem;
    onChange: (next: DecorateModuleItem) => void;
}) {
    const module = item.module || {};
    const frame = {...defaultFrame, ...(module.frame || {})};
    const title =
        module.title && typeof module.title === 'object' && !Array.isArray(module.title)
            ? {...defaultTitle, ...module.title}
            : {...defaultTitle};
    const updateModule = (next: Record<string, any>) => onChange({...item, module: next});
    const setField = (key: string, value: any) => updateModule({...module, [key]: value});
    const setFrame = (patch: Record<string, any>) => updateModule(patchObject(module, 'frame', patch));
    const setTitle = (patch: Record<string, any>) => updateModule(patchObject(module, 'title', patch));
    const picList: Array<Record<string, any>> = Array.isArray(module.picList) ? module.picList : [];
    const [squareIndex, setSquareIndex] = useState(0);

    const renderImageAdFields = () => {
        const picType = Number(module.picType ?? 1);
        const picPageType = Number(module.picPageType ?? 1);
        const picTypeLabels: Record<number, string> = {
            1: '一行一个',
            2: '轮播',
            3: '横向滑动-大图',
            4: '横向滑动-小图',
            5: '一行两个',
            6: '一行三个',
            7: '一行四个',
        };
        const picPageTypeLabels: Record<number, string> = {1: '样式一', 2: '样式二', 3: '样式三'};
        const tipMap: Record<number, string> = {
            1: '提示：您可以通过拖拽进行图片排序，单图占屏幕宽为100%，建议宽750px，高度自适应',
            2: '提示：您可以通过拖拽进行图片排序，建议手机端尺寸750x350px，高度统一；PC端宽不小于1500px（PC端选择时轮播默认通宽）',
            3: '提示：您可以通过拖拽进行图片排序，单图占屏幕宽为80%，建议宽度600px，高度统一',
            4: '提示：您可以通过拖拽进行图片排序，单图占屏幕宽为40%，建议宽度300px，高度统一',
        };
        return (
            <>
                <Field label="选择模板" value={picTypeLabels[picType]}>
                    <TemplateRadio
                        value={picType}
                        options={[
                            {value: 1, tip: '一行一个', kind: 'one'},
                            {value: 2, tip: '轮播', kind: 'carousel'},
                            {value: 3, tip: '横向滑动-大图', kind: 'big'},
                            {value: 4, tip: '横向滑动-小图', kind: 'small'},
                            {value: 5, tip: '一行两个', kind: 'row2'},
                            {value: 6, tip: '一行三个', kind: 'row3'},
                            {value: 7, tip: '一行四个', kind: 'row4'},
                        ]}
                        onChange={(value) => setField('picType', value)}
                    />
                </Field>
                <div className="dec-divider-line"/>
                <div className="dec-edit-group dec-edit-group-block">
                    <div className="dec-edit-group-title">
                        <div className="title">添加图片</div>
                        <div className="value"></div>
                    </div>
                    {tipMap[picType] ? (
                        <div className="dec-edit-group-desc">
                            <div className="pic-change-desc">{tipMap[picType]}</div>
                        </div>
                    ) : null}
                    <div className="dec-edit-group-con">
                        <ImageListEditor
                            items={picList}
                            withTitle
                            onChange={(next) => setField('picList', next)}
                        />
                    </div>
                </div>
                <div className="dec-divider-line"/>
                {picType === 2 ? (
                    <>
                        <Field label="指示器样式" value={picPageTypeLabels[picPageType]}>
                            <TemplateRadio
                                value={picPageType}
                                options={[
                                    {value: 1, tip: '样式一', kind: 'indicator1'},
                                    {value: 2, tip: '样式二', kind: 'indicator2'},
                                    {value: 3, tip: '样式三', kind: 'indicator3'},
                                ]}
                                onChange={(value) => setField('picPageType', value)}
                            />
                        </Field>
                        <Field label="指示器颜色">
                            <ColorControl
                                value={module.swiperPageColor}
                                resetValue=""
                                onChange={(value) => setField('swiperPageColor', value)}
                            />
                        </Field>
                        <Field label="轮播一行显示">
                            <Select
                                style={{width: 80}}
                                value={Number(module.swiperPreView ?? 1)}
                                options={[
                                    {label: '1个', value: 1},
                                    {label: '2个', value: 2},
                                    {label: '3个', value: 3},
                                    {label: '4个', value: 4},
                                ]}
                                onChange={(value) => setField('swiperPreView', value)}
                            />
                        </Field>
                    </>
                ) : null}
                <Field label="图片边距">
                    <SliderInput
                        value={module.imgPadding}
                        min={0}
                        max={30}
                        onChange={(value) => setField('imgPadding', value)}
                    />
                </Field>
                <Field label="图片边角">
                    <RadioRow
                        value={Number(module.picRadioStyle ?? 1)}
                        options={[
                            {label: '直角', value: 1},
                            {label: '圆角', value: 2},
                        ]}
                        onChange={(value) => setField('picRadioStyle', value)}
                    />
                </Field>
                <Field label="是否通宽排版(仅PC端有效)">
                    <RadioRow
                        value={Number(module.isFluxWidth ?? 0)}
                        options={[
                            {label: '是', value: 1},
                            {label: '否', value: 0},
                        ]}
                        onChange={(value) => setField('isFluxWidth', value)}
                    />
                </Field>
            </>
        );
    };

    const renderImageSquareFields = () => {
        const picType = Number(module.picType ?? 1);
        const picTypeLabels: Record<number, string> = {
            1: '一行两个',
            2: '一行三个',
            3: '一行四个',
            4: '左二右二',
            5: '左一右二',
            6: '左一右三',
            7: '上一下二',
        };
        const lengthMap: Record<number, number> = {1: 2, 2: 3, 3: 4, 4: 4, 5: 3, 6: 4, 7: 3};
        const changePicType = (nextType: number) => {
            const length = lengthMap[nextType] || 2;
            const now = picList.length;
            let next = [...picList];
            if (length >= now) {
                next = next.concat(
                    Array.from({length: length - now}, () => ({picId: 0, picThumb: '', picUrl: '', picName: ''}))
                );
            } else {
                next = next.slice(0, length);
            }
            setSquareIndex(0);
            updateModule({...module, picType: nextType, picList: next});
        };
        const index = Math.min(Math.max(squareIndex, 0), Math.max(picList.length - 1, 0));
        const box = (i: number, extraClass?: string) => {
            const thumb = picList[i]?.picThumb || picList[i]?.picUrl;
            return (
                <div
                    key={i}
                    className={`square-item-box${extraClass ? ` ${extraClass}` : ''}${index === i ? ' selected' : ''}`}
                    onClick={() => setSquareIndex(i)}
                >
                    {thumb ? <img src={assetSrc(thumb)} alt=""/> : null}
                </div>
            );
        };
        let layout: React.ReactNode;
        if (picType === 4) {
            layout = (
                <div className="dec-square-item dec-square-item-4 dec-square-item-empty">
                    <div className="square-item-row">
                        <div className="square-item-col">{box(0)}{box(1)}</div>
                        <div className="square-item-col">{box(2)}{box(3)}</div>
                    </div>
                </div>
            );
        } else if (picType === 5) {
            layout = (
                <div className="dec-square-item dec-square-item-5 dec-square-item-empty">
                    <div className="square-item-row">
                        <div className="square-item-col">{box(0, 'square-item-box-col')}</div>
                        <div className="square-item-col">{box(1)}{box(2)}</div>
                    </div>
                </div>
            );
        } else if (picType === 7) {
            layout = (
                <div className="dec-square-item dec-square-item-empty">
                    <div className="square-item-col">
                        <div className="square-item-row">{box(0)}</div>
                        <div className="square-item-row">{box(1)}{box(2)}</div>
                    </div>
                </div>
            );
        } else if (picType === 6) {
            layout = (
                <div className="dec-square-item dec-square-item-7 dec-square-item-empty">
                    <div className="square-item-row">
                        <div className="square-item-col">{box(0, 'square-item-box-col')}</div>
                        <div className="square-item-col">
                            <div className="square-item-row">{box(1)}</div>
                            <div className="square-item-row">{box(2)}{box(3)}</div>
                        </div>
                    </div>
                </div>
            );
        } else {
            const count = lengthMap[picType] || 2;
            layout = (
                <div className="dec-square-item dec-square-item-empty">
                    <div className="square-item-row">
                        {Array.from({length: count}, (_, i) => box(i))}
                    </div>
                </div>
            );
        }
        const current = picList[index] || {};
        const updateCurrent = (patch: Record<string, any>) => {
            if (!picList.length) return;
            const next = picList.map((pic, i) => (i === index ? {...pic, ...patch} : pic));
            setField('picList', next);
        };
        return (
            <>
                <Field label="选择模板" value={picTypeLabels[picType]}>
                    <TemplateRadio
                        value={picType}
                        options={[
                            {value: 1, tip: '一行两个', kind: 'row2'},
                            {value: 2, tip: '一行三个', kind: 'row3'},
                            {value: 3, tip: '一行四个', kind: 'row4'},
                            {value: 4, tip: '左二右二', kind: 'grid4'},
                            {value: 5, tip: '左一右二', kind: 'left1right2'},
                            {value: 6, tip: '左一右三', kind: 'left1right3'},
                            {value: 7, tip: '上一下二', kind: 'top1bottom2'},
                        ]}
                        onChange={changePicType}
                    />
                </Field>
                <div className="dec-divider-line"/>
                <div className="dec-edit-group dec-edit-group-block">
                    <div className="dec-edit-group-title">
                        <div className="title">选择布局</div>
                        <div className="value"></div>
                    </div>
                    <div className="dec-edit-group-con">
                        <div className="dec-square-group">{layout}</div>
                    </div>
                </div>
                <div className="dec-divider-line"/>
                <div className="dec-edit-group dec-edit-group-block">
                    <div className="dec-edit-group-title">
                        <div className="title">添加图片</div>
                        <div className="value"></div>
                    </div>
                    {picList.length > 1 ? (
                        <div className="dec-edit-group-con">
                            <div className="dv-field-control">
                                <PicControl
                                    value={{picUrl: current.picUrl, picThumb: current.picThumb}}
                                    onChange={(next) => updateCurrent({picUrl: next.picUrl, picThumb: next.picThumb})}
                                />
                                <Input
                                    style={{marginTop: 6}}
                                    value={current.picTitle || ''}
                                    placeholder="建议10个字以内，可不填"
                                    onChange={(e) => updateCurrent({picTitle: e.target.value})}
                                />
                                <div style={{marginTop: 6}}>
                                    <LinkControl
                                        value={current.picLink}
                                        onChange={(next) => updateCurrent({picLink: next})}
                                    />
                                </div>
                            </div>
                        </div>
                    ) : null}
                </div>
                <div className="dec-divider-line"/>
                <Field label="图片边距">
                    <SliderInput
                        value={module.imgPadding}
                        min={0}
                        max={30}
                        onChange={(value) => setField('imgPadding', value)}
                    />
                </Field>
            </>
        );
    };

    const renderProductPool = () => {
        const products = module.products || {};
        const setProducts = (patch: Record<string, any>) => setField('products', {...products, ...patch});
        const selectType = Number(products.productSelectType ?? 1);
        return (
            <>
                <Field label="商品池选择">
                    <RadioRow
                        value={selectType}
                        options={[
                            {label: '选商品', value: 1},
                            {label: '按分类', value: 2},
                            {label: '按标签', value: 3},
                        ]}
                        onChange={(value) => setProducts({productSelectType: value})}
                    />
                </Field>
                {selectType === 1 ? (
                    <>
                        <Field label="添加商品">
                            <ProductIdsControl
                                value={products.productIds}
                                onChange={(ids) => setProducts({productIds: ids})}
                            />
                        </Field>
                        <div className="dec-edit-group">
                            <div className="dec-edit-group-desc">
                                <div>提示：您可以通过拖拽进行商品排序</div>
                            </div>
                        </div>
                    </>
                ) : null}
                {selectType === 2 ? (
                    <Field label="选择分类">
                        <CategoryIdControl
                            value={products.productCategoryId}
                            onChange={(ids) => setProducts({productCategoryId: ids})}
                        />
                    </Field>
                ) : null}
                {selectType === 3 ? (
                    <Field label="选择标签">
                        <Select
                            style={{width: 100}}
                            value={products.productTag ?? ''}
                            options={[
                                {label: '请选择', value: ''},
                                {label: '热销商品', value: 'hot'},
                                {label: '推荐商品', value: 'best'},
                                {label: '新品商品', value: 'new'},
                            ]}
                            onChange={(value) => setProducts({productTag: value})}
                        />
                    </Field>
                ) : null}
                {selectType === 2 || selectType === 3 ? (
                    <>
                        <Field label="商品数量">
                            <NumberInput
                                value={products.productNumber}
                                min={1}
                                onChange={(value) => setProducts({productNumber: value})}
                            />
                        </Field>
                        {Number(products.productNumber) > 20 ? (
                            <div className="dec-edit-group">
                                <div className="yellow" style={{textAlign: 'right', padding: '0 16px'}}>
                                    后台编辑时最多只显示20个商品
                                </div>
                            </div>
                        ) : null}
                    </>
                ) : null}
                <div className="dec-divider-line"/>
            </>
        );
    };

    let typeFields: React.ReactNode = null;
    switch (item.type) {
        case 'imageAd':
            typeFields = renderImageAdFields();
            break;
        case 'imageSquareAd':
            typeFields = renderImageSquareFields();
            break;
        case 'imageNav':
            typeFields = (
                <>
                    <Field label="显示模式">
                        <RadioRow
                            value={Number(module.navType ?? 1)}
                            options={[
                                {label: '固定显示', value: 1},
                                {label: '滑动分页', value: 2},
                            ]}
                            onChange={(value) => setField('navType', value)}
                        />
                    </Field>
                    <Field label="样式">
                        <RadioRow
                            value={Number(module.navStyle ?? 1)}
                            options={[
                                {label: '图片文字', value: 1},
                                {label: '仅图片', value: 2},
                                {label: '仅文字', value: 3},
                            ]}
                            onChange={(value) => setField('navStyle', value)}
                        />
                    </Field>
                    <Field label="一行显示">
                        <Select
                            style={{width: 80}}
                            value={Number(module.rowNum ?? 4)}
                            options={[
                                {label: '3个', value: 3},
                                {label: '4个', value: 4},
                                {label: '5个', value: 5},
                                {label: '6个', value: 6},
                            ]}
                            onChange={(value) => setField('rowNum', value)}
                        />
                    </Field>
                    <Field label="显示行数">
                        <Select
                            style={{width: 80}}
                            value={Number(module.colNum ?? 1)}
                            options={[
                                {label: '1行', value: 1},
                                {label: '2行', value: 2},
                                {label: '3行', value: 3},
                            ]}
                            onChange={(value) => setField('colNum', value)}
                        />
                    </Field>
                    <div className="dec-divider-line"/>
                    <Field label="添加图片">
                        <ImageListEditor items={picList} withTitle onChange={(next) => setField('picList', next)}/>
                    </Field>
                    <div className="dec-edit-group">
                        <div className="dec-edit-group-desc">
                            <div className="pic-change-desc">提示：您可以通过拖拽进行图片排序</div>
                        </div>
                    </div>
                    <div className="dec-divider-line"/>
                    <Field label="元素边距">
                        <NumberInput
                            value={module.imgPadding}
                            min={0}
                            max={30}
                            onChange={(value) => setField('imgPadding', value)}
                        />
                    </Field>
                    <Field label="图片边角">
                        <RadioRow
                            value={Number(module.radioStyle ?? 1)}
                            options={[
                                {label: '直角', value: 1},
                                {label: '圆角', value: 2},
                            ]}
                            onChange={(value) => setField('radioStyle', value)}
                        />
                    </Field>
                    <Field label="指示器样式">
                        <RadioRow
                            value={Number(module.picPageType ?? 1)}
                            options={[
                                {label: '样式一', value: 1},
                                {label: '样式二', value: 2},
                            ]}
                            onChange={(value) => setField('picPageType', value)}
                        />
                    </Field>
                    <Field label="指示器颜色">
                        <ColorControl
                            value={module.swiperPageColor}
                            resetValue=""
                            onChange={(value) => setField('swiperPageColor', value)}
                        />
                    </Field>
                </>
            );
            break;
        case 'imageHotarea':
            typeFields = <HotareaEditor items={picList} onChange={(next) => setField('picList', next)}/>;
            break;
        case 'product':
        case 'seckill':
            typeFields = (
                <>
                    {item.type === 'seckill' ? (
                        <>
                            <Field label="选择模板">
                                <RadioRow
                                    value={Number(module.style ?? 1)}
                                    options={[
                                        {label: '一行一个', value: 1},
                                        {label: '一行两个', value: 2},
                                        {label: '详细列表', value: 5},
                                        {label: '横向滑动', value: 6},
                                    ]}
                                    onChange={(value) => setField('style', value)}
                                />
                            </Field>
                            <div className="dec-divider-line"/>
                        </>
                    ) : (
                        <>
                            <div className="dec-edit-group">
                                <div className="dec-edit-group-desc">
                                    <div>
                                        提示：仅“一行两个”模板类型支持<b style={{color: '#333'}}>瀑布流</b>
                                        展示，为了展示效果，请尽量将瀑布流组件置于底部，一个页面不要超过一个
                                    </div>
                                </div>
                            </div>
                            <Field label="选择模板" value={PRODUCT_STYLE_LABELS[Number(module.style ?? 1)]}>
                                <TemplateRadio
                                    value={Number(module.style ?? 1)}
                                    options={[
                                        {value: 1, tip: '一行一个', kind: 'one'},
                                        {value: 2, tip: '一行两个', kind: 'row2'},
                                        {value: 3, tip: '一行三个', kind: 'row3'},
                                        {value: 4, tip: '一大两小', kind: 'hybrid'},
                                        {value: 5, tip: '详细列表', kind: 'list'},
                                        {value: 6, tip: '横向滑动', kind: 'swipe'},
                                        {value: 7, tip: '轮播滑动', kind: 'indicator1'},
                                    ]}
                                    onChange={(value) => setField('style', value)}
                                />
                            </Field>
                            <div className="dec-divider-line"/>
                            {renderProductPool()}
                        </>
                    )}
                    <Field label="商品卡样式" value={PRODUCT_FIELD_LABELS.goodsStyle?.[Number(module.goodsStyle ?? 1)]}>
                        <RadioRow
                            value={Number(module.goodsStyle ?? 1)}
                            options={[
                                {label: '标准', value: 1},
                                {label: '投影', value: 2},
                                {label: '描边', value: 3},
                                {label: '透明底', value: 4},
                            ]}
                            onChange={(value) => setField('goodsStyle', value)}
                        />
                    </Field>
                    {Number(module.style ?? 1) === 2 ? (
                        <Field label="瀑布流" value={PRODUCT_FIELD_LABELS.waterfall?.[Number(module.waterfall ?? 0)]}>
                            <RadioRow
                                value={Number(module.waterfall ?? 0)}
                                options={[
                                    {label: '启用', value: 1},
                                    {label: '否', value: 0},
                                ]}
                                onChange={(value) => setField('waterfall', value)}
                            />
                        </Field>
                    ) : null}
                    <Field label="商品卡边角" value={PRODUCT_FIELD_LABELS.goodsRadioStyle?.[Number(module.goodsRadioStyle ?? 1)]}>
                        <RadioRow
                            value={Number(module.goodsRadioStyle ?? 1)}
                            options={[
                                {label: '直角', value: 1},
                                {label: '圆角', value: 2},
                            ]}
                            onChange={(value) => setField('goodsRadioStyle', value)}
                        />
                    </Field>
                    <Field label="文本对齐" value={PRODUCT_FIELD_LABELS.textAlign?.[Number(module.textAlign ?? 1)]}>
                        <RadioRow
                            value={Number(module.textAlign ?? 1)}
                            options={[
                                {label: '左对齐', value: 1},
                                {label: '居中对齐', value: 2},
                            ]}
                            onChange={(value) => setField('textAlign', value)}
                        />
                    </Field>
                    <Field label="文字粗细" value={PRODUCT_FIELD_LABELS.textWeight?.[Number(module.textWeight ?? 1)]}>
                        <RadioRow
                            value={Number(module.textWeight ?? 1)}
                            options={[
                                {label: '常规体', value: 1},
                                {label: '加粗体', value: 2},
                            ]}
                            onChange={(value) => setField('textWeight', value)}
                        />
                    </Field>
                    <Field label="商品名称行数" value={PRODUCT_FIELD_LABELS.goodsNameRow?.[Number(module.goodsNameRow ?? 2)]}>
                        <RadioRow
                            value={Number(module.goodsNameRow ?? 2)}
                            options={[
                                {label: '1行', value: 1},
                                {label: '2行', value: 2},
                            ]}
                            onChange={(value) => setField('goodsNameRow', value)}
                        />
                    </Field>
                    <Field label="商品信息边距" value={PRODUCT_FIELD_LABELS.goodsNamePadding?.[Number(module.goodsNamePadding ?? 1)]}>
                        <RadioRow
                            value={Number(module.goodsNamePadding ?? 1)}
                            options={[
                                {label: '有边距', value: 1},
                                {label: '无边距', value: 0},
                            ]}
                            onChange={(value) => setField('goodsNamePadding', value)}
                        />
                    </Field>
                    <Field label="显示商品名称" value={PRODUCT_FIELD_LABELS.showName?.[Number(module.showName ?? 1)]}>
                        <RadioRow
                            value={Number(module.showName ?? 1)}
                            options={[
                                {label: '显示', value: 1},
                                {label: '不显示', value: 0},
                            ]}
                            onChange={(value) => setField('showName', value)}
                        />
                    </Field>
                    <Field label="显示商品价格" value={PRODUCT_FIELD_LABELS.showPrice?.[Number(module.showPrice ?? 1)]}>
                        <RadioRow
                            value={Number(module.showPrice ?? 1)}
                            options={[
                                {label: '显示', value: 1},
                                {label: '不显示', value: 0},
                            ]}
                            onChange={(value) => setField('showPrice', value)}
                        />
                    </Field>
                    <Field label="商品边距">
                        <SliderInput
                            value={module.goodsPadding}
                            min={0}
                            max={50}
                            onChange={(value) => setField('goodsPadding', value)}
                        />
                    </Field>
                    <Field label="购买按钮样式" value={PRODUCT_FIELD_LABELS.buyBtnStyle?.[Number(module.buyBtnStyle ?? 1)]}>
                        <RadioRow
                            value={Number(module.buyBtnStyle ?? 1)}
                            options={[
                                {label: '不显示', value: 0},
                                {label: '样式一', value: 1},
                                {label: '样式二', value: 2},
                                {label: '样式三', value: 3},
                                {label: '样式四', value: 4},
                                {label: '样式五', value: 5},
                                {label: '样式六', value: 6},
                                {label: '样式七', value: 7},
                                {label: '样式八', value: 8},
                            ]}
                            onChange={(value) => setField('buyBtnStyle', value)}
                        />
                    </Field>
                    <Field label="背景颜色">
                        <ColorControl
                            value={module.backgroundColor}
                            resetValue={defaultFrame.backgroundColor}
                            onChange={(value) => setField('backgroundColor', value)}
                        />
                    </Field>
                    <Field label="圆角">
                        <SliderInput
                            value={module.boxRadius}
                            min={0}
                            max={30}
                            onChange={(value) => setField('boxRadius', value)}
                        />
                    </Field>
                    <Field label="内边距">
                        <SliderInput
                            value={module.innerPadding}
                            min={0}
                            max={30}
                            onChange={(value) => setField('innerPadding', value)}
                        />
                    </Field>
                    <Field label="左右边距">
                        <SliderInput
                            value={module.boxPadding}
                            min={0}
                            max={30}
                            onChange={(value) => setField('boxPadding', value)}
                        />
                    </Field>
                    <Field label="上边距">
                        <SliderInput
                            value={module.boxPaddingTop}
                            min={0}
                            max={30}
                            onChange={(value) => setField('boxPaddingTop', value)}
                        />
                    </Field>
                    <Field label="下边距">
                        <SliderInput
                            value={module.boxPaddingBottom}
                            min={0}
                            max={30}
                            onChange={(value) => setField('boxPaddingBottom', value)}
                        />
                    </Field>
                    {item.type === 'product' && Number(module.style ?? 1) === 7 ? (
                        <Field label="指示器颜色">
                            <ColorControl
                                value={module.swiperPageColor}
                                resetValue=""
                                onChange={(value) => setField('swiperPageColor', value)}
                            />
                        </Field>
                    ) : null}
                </>
            );
            break;
        case 'catNav':
            typeFields = (
                <>
                    <Field label="分类名宽度(%)">
                        <NumberInput
                            value={module.itemWidth}
                            min={0}
                            max={50}
                            onChange={(value) => setField('itemWidth', value)}
                        />
                    </Field>
                    <Field label="文字颜色">
                        <ColorControl
                            value={module.textColor}
                            resetValue={defaultFrame.textColor}
                            onChange={(value) => setField('textColor', value)}
                        />
                    </Field>
                    <Field label="背景颜色">
                        <ColorControl
                            value={module.backgroundColor}
                            resetValue={defaultFrame.backgroundColor}
                            onChange={(value) => setField('backgroundColor', value)}
                        />
                    </Field>
                    <Field label="背景图">
                        <PicControl
                            value={module.navBackgroundPic}
                            defaultValue={defaultBackgroundPic}
                            onChange={(next) => setField('navBackgroundPic', {...next})}
                        />
                    </Field>
                    <Field label="设置分类">
                        <a
                            className="btn-link"
                            onClick={() => window.open('#/shop/decorate/mobileCatNav', '_blank')}
                        >
                            前往设置
                        </a>
                    </Field>
                    <div className="dec-divider-line"/>
                    <Field label="搜索联动">
                        <RadioRow
                            value={Number(module.isGanged ?? 0)}
                            options={[
                                {label: '联动', value: 1},
                                {label: '不联动', value: 0},
                            ]}
                            onChange={(value) => setField('isGanged', value)}
                        />
                    </Field>
                    <div className="dec-edit-group">
                        <div className="dec-edit-group-desc">
                            <div className="pic-change-desc">
                                设置为联动时，顶部会替换为LOGO栏+搜索栏+分类导航。 屏幕下滑时LOGO栏会消失，搜索栏会替换至LOGO栏位置（请不要在该组件前再添加其它组件）。
                            </div>
                        </div>
                    </div>
                    <div className="dec-divider-line"/>
                    <Field label="LOGO图">
                        <PicControl
                            value={module.logoPic}
                            defaultValue={defaultIcoPic}
                            onChange={(next) => setField('logoPic', {...next})}
                        />
                    </Field>
                    <div className="dec-edit-group">
                        <div className="dec-edit-group-desc">
                            <div className="pic-change-desc">
                                提示：LOGO图建议尺寸为 1374px*324px，否则可能显示异常。
                            </div>
                        </div>
                    </div>
                    <Field label="LOGO高度">
                        <NumberInput
                            value={module.logoHeight}
                            min={0}
                            max={200}
                            onChange={(value) => setField('logoHeight', value)}
                        />
                    </Field>
                    <div className="dec-divider-line"/>
                    <Field label="搜索框文字">
                        <Input
                            value={module.searchText || ''}
                            placeholder="请输入搜索框文字"
                            onChange={(e) => setField('searchText', e.target.value)}
                        />
                    </Field>
                    <Field label="搜索框边距">
                        <NumberInput
                            value={module.boxPadding}
                            min={0}
                            max={30}
                            onChange={(value) => setField('boxPadding', value)}
                        />
                    </Field>
                    <Field label="搜索文字颜色">
                        <ColorControl
                            value={module.searchTextColor}
                            resetValue={defaultFrame.textColor}
                            onChange={(value) => setField('searchTextColor', value)}
                        />
                    </Field>
                    <Field label="搜索组件背景">
                        <ColorControl
                            value={module.itemBackgroundColor}
                            resetValue={defaultFrame.itemBackgroundColor}
                            onChange={(value) => setField('itemBackgroundColor', value)}
                        />
                    </Field>
                    <Field label="搜索组件圆角">
                        <NumberInput
                            value={module.itemRadius}
                            min={0}
                            max={50}
                            onChange={(value) => setField('itemRadius', value)}
                        />
                    </Field>
                    <div className="dec-divider-line"/>
                    <Field label="上边距">
                        <NumberInput
                            value={module.boxPaddingTop}
                            min={0}
                            max={30}
                            onChange={(value) => setField('boxPaddingTop', value)}
                        />
                    </Field>
                    <Field label="下边距">
                        <NumberInput
                            value={module.boxPaddingBottom}
                            min={0}
                            max={30}
                            onChange={(value) => setField('boxPaddingBottom', value)}
                        />
                    </Field>
                </>
            );
            break;
        case 'coupon':
            typeFields = (
                <>
                    <Field label="显示标题栏">
                        <RadioRow
                            value={Number(module.showTitle ?? 0)}
                            options={[
                                {label: '显示', value: 1},
                                {label: '不显示', value: 0},
                            ]}
                            onChange={(value) => setField('showTitle', value)}
                        />
                    </Field>
                    {Number(module.showTitle ?? 0) === 1 ? (
                        <>
                            <Field label="标题内容">
                                <Input
                                    value={module.title || ''}
                                    placeholder="请输入标题内容"
                                    onChange={(e) => setField('title', e.target.value)}
                                />
                            </Field>
                            <Field label="描述内容">
                                <Input.TextArea
                                    rows={3}
                                    maxLength={500}
                                    value={module.desc || ''}
                                    placeholder="请输入描述内容, 字数不超过500"
                                    onChange={(e) => setField('desc', e.target.value)}
                                />
                            </Field>
                        </>
                    ) : null}
                    <Field label="配色样式">
                        <RadioRow
                            value={Number(module.colorStyle ?? 0)}
                            options={[
                                {label: '红色', value: 1},
                                {label: '黄色', value: 2},
                                {label: '黑色', value: 3},
                                {label: '绿色', value: 4},
                            ]}
                            onChange={(value) => setField('colorStyle', value)}
                        />
                    </Field>
                    <Field label="组件背景">
                        <ColorControl
                            value={module.itemBackgroundColor}
                            resetValue={defaultFrame.itemBackgroundColor}
                            onChange={(value) => setField('itemBackgroundColor', value)}
                        />
                    </Field>
                    <Field label="背景颜色">
                        <ColorControl
                            value={module.backgroundColor}
                            resetValue={defaultFrame.backgroundColor}
                            onChange={(value) => setField('backgroundColor', value)}
                        />
                    </Field>
                    <Field label="组件边距">
                        <NumberInput
                            value={module.itemPadding}
                            min={0}
                            max={30}
                            onChange={(value) => setField('itemPadding', value)}
                        />
                    </Field>
                    <Field label="圆角">
                        <NumberInput
                            value={module.boxRadius}
                            min={0}
                            max={30}
                            onChange={(value) => setField('boxRadius', value)}
                        />
                    </Field>
                    <Field label="左右边距">
                        <NumberInput
                            value={module.boxPadding}
                            min={0}
                            max={30}
                            onChange={(value) => setField('boxPadding', value)}
                        />
                    </Field>
                    <Field label="上边距">
                        <NumberInput
                            value={module.boxPaddingTop}
                            min={0}
                            max={30}
                            onChange={(value) => setField('boxPaddingTop', value)}
                        />
                    </Field>
                    <Field label="下边距">
                        <NumberInput
                            value={module.boxPaddingBottom}
                            min={0}
                            max={30}
                            onChange={(value) => setField('boxPaddingBottom', value)}
                        />
                    </Field>
                </>
            );
            break;
        case 'searchBar':
            typeFields = (
                <>
                    <Field label="搜索框文字">
                        <Input value={module.text || ''} onChange={(e) => setField('text', e.target.value)}/>
                    </Field>
                    <Field label="文字颜色">
                        <ColorControl
                            value={frame.textColor}
                            resetValue={defaultFrame.textColor}
                            onChange={(value) => setFrame({textColor: value})}
                        />
                    </Field>
                    <Field label="组件背景">
                        <ColorControl
                            value={frame.itemBackgroundColor}
                            resetValue={defaultFrame.itemBackgroundColor}
                            onChange={(value) => setFrame({itemBackgroundColor: value})}
                        />
                    </Field>
                    <Field label="组件圆角">
                        <NumberInput value={frame.itemRadius} onChange={(value) => setFrame({itemRadius: value})}/>
                    </Field>
                    <Field label="组件高度">
                        <NumberInput value={frame.itemHeight} onChange={(value) => setFrame({itemHeight: value})}/>
                    </Field>
                </>
            );
            break;
        case 'notice':
            typeFields = (
                <>
                    <Field label="公告内容">
                        <Input.TextArea rows={3} value={module.text || ''} onChange={(e) => setField('text', e.target.value)}/>
                    </Field>
                    <Field label="公告图标">
                        <PicControl
                            value={module.icoPic}
                            defaultValue={defaultNoticeIcon}
                            onChange={(next) => setField('icoPic', {...(module.icoPic || {}), ...next})}
                        />
                    </Field>
                    <Field label="文字颜色">
                        <ColorControl
                            value={frame.textColor}
                            resetValue={defaultFrame.textColor}
                            onChange={(value) => setFrame({textColor: value})}
                        />
                    </Field>
                    <Field label="组件背景">
                        <ColorControl
                            value={frame.itemBackgroundColor}
                            resetValue={defaultFrame.itemBackgroundColor}
                            onChange={(value) => setFrame({itemBackgroundColor: value})}
                        />
                    </Field>
                    <Field label="组件圆角">
                        <NumberInput value={frame.itemRadius} onChange={(value) => setFrame({itemRadius: value})}/>
                    </Field>
                    <Field label="组件高度">
                        <NumberInput value={frame.itemHeight} onChange={(value) => setFrame({itemHeight: value})}/>
                    </Field>
                </>
            );
            break;
        case 'whiteLine':
            typeFields = (
                <>
                    <Field label="分割类型">
                        <RadioRow
                            value={Number(module.lineType ?? 1)}
                            options={[
                                {label: '空白', value: 1},
                                {label: '分割线', value: 2},
                            ]}
                            onChange={(value) => setField('lineType', value)}
                        />
                    </Field>
                    <Field label="选择样式">
                        <RadioRow
                            value={Number(module.lineStyle ?? 1)}
                            options={[
                                {label: '实线', value: 1},
                                {label: '虚线', value: 2},
                                {label: '点状线', value: 3},
                            ]}
                            onChange={(value) => setField('lineStyle', value)}
                        />
                    </Field>
                </>
            );
            break;
        case 'whiteBlank':
            typeFields = (
                <>
                    <Field label="背景颜色">
                        <ColorControl
                            value={module.backgroundColor}
                            resetValue={defaultFrame.backgroundColor}
                            onChange={(value) => setField('backgroundColor', value)}
                        />
                    </Field>
                    <Field label="高度">
                        <NumberInput
                            value={module.blankHeight}
                            min={0}
                            max={100}
                            onChange={(value) => setField('blankHeight', value)}
                        />
                    </Field>
                </>
            );
            break;
        case 'article':
            typeFields = (
                <>
                    <Field label="显示摘要">
                        <Switch checked={Number(module.showDesc) === 1} onChange={(checked) => setField('showDesc', checked ? 1 : 0)}/>
                    </Field>
                    <Field label="文章 ID（逗号分隔）">
                        <Input
                            value={Array.isArray(module.articleIds) ? module.articleIds.join(',') : String(module.articleIds || '')}
                            onChange={(e) =>
                                setField(
                                    'articleIds',
                                    e.target.value
                                        .split(/[,，\s]+/)
                                        .map((token) => Number(token.trim()))
                                        .filter((n) => Number.isFinite(n) && n > 0),
                                )
                            }
                        />
                    </Field>
                </>
            );
            break;
        default:
            typeFields = null;
    }

    const titleSection = TITLE_MODULES.includes(item.type) ? (
        <>
            {item.type !== 'titleAd' ? <div className="dec-divider-line"/> : null}
            <div className="dec-spread-title">
                <div className="title">标题设置</div>
            </div>
            {item.type !== 'titleAd' ? (
                <Field label="显示标题栏">
                    <RadioRow
                        value={Number(title.showTitle ?? defaultTitle.showTitle)}
                        options={[
                            {label: '显示', value: 1},
                            {label: '不显示', value: 0},
                        ]}
                        onChange={(value) => setTitle({showTitle: value})}
                    />
                </Field>
            ) : null}
            <Field label="标题栏风格">
                <RadioRow
                    value={Number(title.titleStyle ?? defaultTitle.titleStyle)}
                    options={[
                        {label: '风格一', value: 1},
                        {label: '风格二', value: 2},
                        ...(item.type === 'product' ? [{label: '风格三', value: 3}] : []),
                    ]}
                    onChange={(value) => setTitle({titleStyle: value})}
                />
            </Field>
            {item.type === 'titleAd' ? (
                <Field label="标题位置">
                    <RadioRow
                        value={Number(title.titleAlign ?? defaultTitle.titleAlign)}
                        options={[
                            {label: '居左', value: 1},
                            {label: '居中', value: 2},
                        ]}
                        onChange={(value) => setTitle({titleAlign: value})}
                    />
                </Field>
            ) : null}
            {item.type !== 'titleAd' ? (
                <Field label="标题背景色">
                    <ColorControl
                        value={title.titleBackground}
                        resetValue={defaultTitle.titleBackground}
                        onChange={(value) => setTitle({titleBackground: value})}
                    />
                </Field>
            ) : null}
            {item.type === 'product' ? (
                <Field label="背景渐变色">
                    <ColorControl
                        value={title.titleBackground2}
                        resetValue={defaultTitle.titleBackground2}
                        onChange={(value) => setTitle({titleBackground2: value})}
                    />
                </Field>
            ) : null}
            {item.type !== 'titleAd' ? (
                <Field label="标题图片">
                    <PicControl
                        value={title.titleBackgroundPic}
                        defaultValue={defaultTitle.titleBackgroundPic}
                        onChange={(next) => setTitle({titleBackgroundPic: {...next}})}
                    />
                </Field>
            ) : null}
            <Field label="标题圆角">
                <SliderInput
                    value={title.titleRadius}
                    min={0}
                    max={30}
                    onChange={(value) => setTitle({titleRadius: value})}
                />
            </Field>
            <Field label="标题内容">
                <Input
                    value={title.titleText || ''}
                    placeholder="请输入标题内容"
                    onChange={(e) => setTitle({titleText: e.target.value})}
                />
            </Field>
            <Field label="标题颜色">
                <ColorControl
                    value={title.titleColor}
                    resetValue={defaultTitle.titleColor}
                    onChange={(value) => setTitle({titleColor: value})}
                />
            </Field>
            <Field label="描述内容">
                <Input
                    value={title.descText || ''}
                    placeholder="请输入标题内容"
                    onChange={(e) => setTitle({descText: e.target.value})}
                />
            </Field>
            <Field label="描述颜色">
                <ColorControl
                    value={title.descColor}
                    resetValue={defaultTitle.descColor}
                    onChange={(value) => setTitle({descColor: value})}
                />
            </Field>
            <Field label="显示查看更多">
                <RadioRow
                    value={Number(title.showMore ?? defaultTitle.showMore)}
                    options={[
                        {label: '显示', value: 1},
                        {label: '不显示', value: 0},
                    ]}
                    onChange={(value) => setTitle({showMore: value})}
                />
            </Field>
            <Field label="更多文字颜色">
                <ColorControl
                    value={title.moreColor}
                    resetValue={defaultTitle.moreColor}
                    onChange={(value) => setTitle({moreColor: value})}
                />
            </Field>
            <Field label="更多链接">
                <LinkControl value={title.moreLink} onChange={(next) => setTitle({moreLink: next})}/>
            </Field>
        </>
    ) : null;

    const frameType =
        item.type === 'notice'
            ? 'notice'
            : item.type === 'searchBar' || item.type === 'searchBar2'
              ? 'searchBar'
              : item.type === 'whiteLine'
                ? 'line'
                : item.type === 'titleAd'
                  ? 'titleAd'
                  : '';
    const showBoxRadius = frameType !== 'line' && frameType !== 'notice' && frameType !== 'searchBar';
    const frameSection = FRAME_MODULES.includes(item.type) ? (
        <>
            <div className="dec-divider-line"/>
            {frameType !== 'notice' && frameType !== 'searchBar' ? (
                <div className="dec-spread-title">
                    <div className="title">模块设置</div>
                </div>
            ) : null}
            <Field label="背景颜色">
                <ColorControl
                    value={frame.backgroundColor}
                    resetValue={defaultFrame.backgroundColor}
                    onChange={(value) => setFrame({backgroundColor: value})}
                />
            </Field>
            {showBoxRadius ? (
                <Field label="圆角">
                    <NumberInput value={frame.boxRadius} min={0} max={30} onChange={(value) => setFrame({boxRadius: value})}/>
                </Field>
            ) : null}
            {showBoxRadius ? (
                <Field label="内边距">
                    <NumberInput
                        value={frame.innerPadding}
                        min={0}
                        max={30}
                        onChange={(value) => setFrame({innerPadding: value})}
                    />
                </Field>
            ) : null}
            {frameType === 'titleAd' ? (
                <Field label="左右内边距">
                    <NumberInput
                        value={frame.leftAndRightPadding}
                        min={0}
                        max={30}
                        onChange={(value) => setFrame({leftAndRightPadding: value})}
                    />
                </Field>
            ) : null}
            <Field label="左右边距">
                <NumberInput value={frame.boxPadding} min={0} max={30} onChange={(value) => setFrame({boxPadding: value})}/>
            </Field>
            <Field label="上边距">
                <NumberInput
                    value={frame.boxPaddingTop}
                    min={0}
                    max={30}
                    onChange={(value) => setFrame({boxPaddingTop: value})}
                />
            </Field>
            <Field label="下边距">
                <NumberInput
                    value={frame.boxPaddingBottom}
                    min={0}
                    max={30}
                    onChange={(value) => setFrame({boxPaddingBottom: value})}
                />
            </Field>
        </>
    ) : null;

    return (
        <div className="decorate-edit-con">
            <div className="dec-edit-title">
                <h3>{PANEL_TITLES[item.type] || item.label || item.type}</h3>
            </div>
            <div className="dv-props-scroll">
                {typeFields}
                {item.type === 'titleAd' ? (
                    <>
                        {titleSection}
                        {frameSection}
                    </>
                ) : (
                    <>
                        {frameSection}
                        {titleSection}
                    </>
                )}
            </div>
        </div>
    );
}

function PageSettings({
    pageModule,
    onChange,
}: {
    pageModule: Record<string, any>;
    onChange: (next: Record<string, any>) => void;
}) {
    const setField = (key: string, value: any) => onChange({...pageModule, [key]: value});
    const backgroundImage = pageModule.backgroundImage || {};
    return (
        <div className="decorate-edit-con">
            <div className="dec-edit-title">
                <h3>页面设置</h3>
            </div>
            <div className="dv-props-scroll">
                <Field label="页面标题">
                    <Input
                        value={pageModule.title || ''}
                        placeholder="请输入页面标题，可不填，默认为页面名称"
                        onChange={(e) => setField('title', e.target.value)}
                    />
                </Field>
                <Field label="头部风格">
                    <RadioRow
                        value={Number(pageModule.headerStyle ?? 1)}
                        options={[
                            {label: '默认风格', value: 1},
                            {label: '简约风格', value: 2},
                        ]}
                        onChange={(value) => setField('headerStyle', value)}
                    />
                </Field>
                <Field label="标题栏背景颜色">
                    <ColorControl
                        value={pageModule.titleBackgroundColor}
                        resetValue=""
                        onChange={(value) => setField('titleBackgroundColor', value)}
                    />
                </Field>
                <Field label="标题栏文字颜色">
                    <ColorControl
                        value={pageModule.titleColor}
                        resetValue=""
                        onChange={(value) => setField('titleColor', value)}
                    />
                </Field>
                <div className="dec-edit-group">
                    <div className="dec-edit-group-desc">
                        <div>提示：标题背景颜色和文字修改仅适用于微信小程序和原生/半原生APP。</div>
                    </div>
                </div>
                <div className="dec-divider-line"/>
                <Field label="页面背景颜色">
                    <ColorControl
                        value={pageModule.backgroundColor}
                        resetValue=""
                        onChange={(value) => setField('backgroundColor', value)}
                    />
                </Field>
                <Field label="背景图">
                    <PicControl
                        value={backgroundImage}
                        defaultValue={defaultBackgroundPic}
                        onChange={(next) => setField('backgroundImage', {...backgroundImage, ...next})}
                    />
                </Field>
                <Field label="背景图显示">
                    <RadioRow
                        value={Number(pageModule.backgroundRepeat ?? 1)}
                        options={[
                            {label: '不平铺', value: 1},
                            {label: '平铺', value: 2},
                            {label: '纵向平铺', value: 3},
                            {label: '横向平铺', value: 4},
                        ]}
                        onChange={(value) => setField('backgroundRepeat', value)}
                    />
                </Field>
                <Field label="背景图填充大小">
                    <RadioRow
                        value={Number(pageModule.backgroundSize ?? 1)}
                        options={[
                            {label: '横向100%', value: 1},
                            {label: '纵向100%', value: 2},
                            {label: '100%填充', value: 3},
                        ]}
                        onChange={(value) => setField('backgroundSize', value)}
                    />
                </Field>
            </div>
        </div>
    );
}

export {ModuleSettings, PageSettings};
