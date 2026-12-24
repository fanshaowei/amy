import type {DecorateModuleItem, DecoratePageData} from '@/services/shop/decorate';

/** 对齐原版 Tigshop-Admin views/decorate/decorate/src/modules/index.ts 默认值 */
export const defaultFrame = {
    textColor: '',
    itemBackgroundColor: '',
    backgroundColor: '#ffffff',
    innerPadding: 0,
    itemHeight: 35,
    itemRadius: 3,
    boxRadius: 0,
    boxPadding: 10,
    leftAndRightPadding: 0,
    boxPaddingTop: 5,
    boxPaddingBottom: 5,
};

export const defaultTitle = {
    showTitle: 0,
    titleStyle: 1,
    titleAlign: 1,
    titleBackground: '',
    titleBackground2: '',
    titleBackgroundPic: {picUrl: '', picThumb: ''},
    titleRadius: 0,
    titleText: '标题内容',
    titleColor: '',
    descText: '',
    descColor: '#aaaaaa',
    showMore: 0,
    moreLink: [],
    moreColor: '#aaaaaa',
    format: {titleBackground: '', titleRadius: ''},
};

export const defaultIcoPic = {
    picUrl: '',
    picThumb: '',
};

export const defaultBackgroundPic = {
    picUrl: '',
    picThumb: '',
};

export const defaultProducts = {
    productSelectType: 1,
    productIds: [],
    productCategoryId: [],
    productNumber: 0,
    productTag: '',
};

export interface ModuleDefinition {
    type: string;
    label: string;
    url: string;
    /** 原版左侧面板分组：基础模块 / 其它模块 */
    group: '基础模块' | '其它模块';
    /** 原版左侧面板默认不展示的类型（如文章） */
    hidden?: boolean;
    defaults: Record<string, any>;
}

const imageDefaults = {
    picType: 1,
    picList: [],
    swiperPreView: 1,
    swiperPageColor: '',
    imgPadding: 0,
    picPageType: 1,
    picRadioStyle: 1,
    isFluxWidth: 0,
    frame: defaultFrame,
    title: defaultTitle,
};

/** 与原版 ToolBar.vue 的顺序 / 名称 / 分组保持一致 */
export const MODULE_DEFINITIONS: ModuleDefinition[] = [
    {
        type: 'imageAd',
        label: '图片广告1',
        url: 'mobile',
        group: '基础模块',
        defaults: {...imageDefaults},
    },
    {
        type: 'imageSquareAd',
        label: '图片魔方',
        url: 'mobile',
        group: '基础模块',
        defaults: {...imageDefaults},
    },
    {
        type: 'imageHotarea',
        label: '热图绘制',
        url: 'mobile',
        group: '基础模块',
        defaults: {
            picList: [],
            imgPadding: 0,
            picRadioStyle: 1,
            frame: defaultFrame,
            title: defaultTitle,
        },
    },
    {
        type: 'product',
        label: '商品',
        url: 'mobile',
        group: '基础模块',
        defaults: {
            style: 1,
            goodsStyle: 1,
            goodsRadioStyle: 1,
            textAlign: 1,
            textWeight: 1,
            goodsNameRow: 2,
            goodsNamePadding: 1,
            showName: 1,
            showBrief: 1,
            showPrice: 1,
            goodsPadding: 5,
            buyBtnStyle: 1,
            backgroundColor: '',
            boxRadius: 0,
            innerPadding: 0,
            boxPadding: 10,
            boxPaddingTop: 5,
            boxPaddingBottom: 5,
            imgPadding: 1,
            waterfall: 0,
            swiperPageColor: '',
            frame: defaultFrame,
            title: defaultTitle,
            products: defaultProducts,
        },
    },
    {
        type: 'whiteLine',
        label: '分割线',
        url: 'mobile',
        group: '基础模块',
        defaults: {lineType: 1, lineStyle: 1, frame: defaultFrame},
    },
    {
        type: 'whiteBlank',
        label: '空白辅助',
        url: 'mobile',
        group: '基础模块',
        defaults: {backgroundColor: '', blankHeight: 30},
    },
    {
        type: 'imageNav',
        label: '图文导航',
        url: 'mobile',
        group: '基础模块',
        defaults: {
            navType: 1,
            navStyle: 1,
            rowNum: 4,
            colNum: 2,
            picList: [],
            imgPadding: 8,
            radioStyle: 1,
            picPageType: 1,
            swiperPageColor: '',
            frame: defaultFrame,
        },
    },
    {
        type: 'titleAd',
        label: '文本标题',
        url: 'mobile',
        group: '基础模块',
        defaults: {title: defaultTitle, frame: defaultFrame},
    },
    {
        type: 'notice',
        label: '公告',
        url: 'mobile',
        group: '基础模块',
        defaults: {
            text: '公告内容',
            icoPic: defaultIcoPic,
            frame: defaultFrame,
        },
    },
    {
        type: 'searchBar',
        label: '商品搜索',
        url: 'mobile',
        group: '基础模块',
        defaults: {text: '搜索商品', icoPic: defaultIcoPic, frame: defaultFrame},
    },
    {
        type: 'catNav',
        label: '分类导航',
        url: 'mobile',
        group: '基础模块',
        defaults: {
            navBackgroundPic: defaultBackgroundPic,
            logoPic: defaultIcoPic,
            itemWidth: 50,
            textColor: '',
            backgroundColor: '',
            itemBackgroundColor: '',
            searchTextColor: '',
            isGanged: 0,
            logoHeight: 0,
            searchText: '搜索商品',
            boxPadding: 10,
            itemRadius: 3,
            boxPaddingTop: 5,
            boxPaddingBottom: 5,
            frame: defaultFrame,
        },
    },
    {
        type: 'coupon',
        label: '优惠券',
        url: 'mobilePromotion',
        group: '其它模块',
        defaults: {
            showTitle: 0,
            title: '每日领券',
            desc: '天天优惠领不停',
            colorStyle: 0,
            itemBackgroundColor: '#ffffff',
            backgroundColor: '#ffffff',
            itemPadding: 10,
            boxRadius: 8,
            boxPadding: 10,
            boxPaddingTop: 5,
            boxPaddingBottom: 5,
            frame: defaultFrame,
        },
    },
    {
        type: 'seckill',
        label: '秒杀',
        url: 'mobilePromotion',
        group: '其它模块',
        defaults: {
            style: 1,
            goodsStyle: 1,
            goodsRadioStyle: 1,
            textAlign: 1,
            textWeight: 1,
            goodsNameRow: 2,
            goodsNamePadding: 1,
            showName: 1,
            showBrief: 1,
            showPrice: 1,
            goodsPadding: 5,
            buyBtnStyle: 1,
            backgroundColor: '',
            boxRadius: 0,
            innerPadding: 0,
            boxPadding: 10,
            boxPaddingTop: 5,
            boxPaddingBottom: 5,
            frame: defaultFrame,
            title: defaultTitle,
        },
    },
    {
        type: 'article',
        label: '文章',
        url: 'mobile',
        group: '其它模块',
        hidden: true,
        defaults: {title: defaultTitle, frame: defaultFrame, articleIds: [], showDesc: 1},
    },
];

export const MODULE_DEF_MAP: Record<string, ModuleDefinition> = MODULE_DEFINITIONS.reduce(
    (map, def) => {
        map[def.type] = def;
        return map;
    },
    {} as Record<string, ModuleDefinition>,
);

export function clone<T>(value: T): T {
    return JSON.parse(JSON.stringify(value)) as T;
}

export function createModule(def: ModuleDefinition): DecorateModuleItem {
    return {
        type: def.type,
        label: def.label,
        url: def.url,
        moduleIndex: Date.now(),
        isShow: true,
        module: clone(def.defaults),
    };
}

export function normalizePageModule(raw?: Record<string, any> | null): Record<string, any> {
    return {
        type: 'page',
        module: [],
        backgroundRepeat: 1,
        backgroundSize: 1,
        style: 0,
        title: '',
        titleColor: '',
        headerStyle: 1,
        titleBackgroundColor: '',
        backgroundImage: {picUrl: '', picThumb: ''},
        backgroundColor: '',
        active: true,
        ...(raw || {}),
    };
}

export function normalizeModuleList(raw?: DecorateModuleItem[] | null): DecorateModuleItem[] {
    const list = Array.isArray(raw) ? raw : [];
    const used = new Set<string>();
    return list
        .filter((item) => item && item.type)
        .map((item, index) => {
            const def = MODULE_DEF_MAP[item.type];
            const moduleIndex =
                item.moduleIndex != null
                    ? Number(item.moduleIndex)
                    : Number(`${Date.now()}${String(index).padStart(2, '0')}`);
            const uniqueKey = String(moduleIndex);
            const safeKey = used.has(uniqueKey) ? Number(`${moduleIndex}${index}`) : moduleIndex;
            used.add(String(safeKey));
            const rawModule = item.module && typeof item.module === 'object' ? item.module : {};
            const defaults = def ? clone(def.defaults) : {};
            const rawTitle =
                rawModule.title && typeof rawModule.title === 'object' && !Array.isArray(rawModule.title)
                    ? rawModule.title
                    : null;
            const defaultsTitle = defaults.title && typeof defaults.title === 'object' ? defaults.title : null;
            const merged: Record<string, any> = {
                ...defaults,
                ...rawModule,
                frame: {...defaultFrame, ...(rawModule.frame || {})},
                ...(defaultsTitle || rawTitle
                    ? {title: {...defaultTitle, ...(defaultsTitle || {}), ...(rawTitle || {})}}
                    : {}),
            };
            // 老数据兼容：图片类模块曾把标题字段平铺在 module 上
            if (
                rawTitle === null &&
                defaultsTitle &&
                rawModule.titleText !== undefined &&
                rawModule.showTitle !== undefined
            ) {
                merged.title = {
                    ...defaultTitle,
                    showTitle: rawModule.showTitle,
                    titleStyle: rawModule.titleStyle,
                    titleBackground: rawModule.titleBackground ?? '',
                    titleBackgroundPic: rawModule.titleBackgroundPic || defaultTitle.titleBackgroundPic,
                    titleRadius: rawModule.titleRadius ?? 0,
                    titleText: rawModule.titleText,
                    titleColor: rawModule.titleColor ?? '',
                    descText: rawModule.descText ?? '',
                    descColor: rawModule.descColor ?? '#aaaaaa',
                    showMore: rawModule.showMore ?? 0,
                    moreLink: rawModule.moreLink,
                    moreColor: rawModule.moreColor ?? '#aaaaaa',
                };
            }
            // 老数据兼容：公告曾使用 content / textColor / itemBackgroundColor
            if (item.type === 'notice') {
                if (!merged.text && rawModule.content) merged.text = rawModule.content;
                if (rawModule.textColor && !merged.frame.textColor) merged.frame.textColor = rawModule.textColor;
                if (rawModule.itemBackgroundColor && !merged.frame.itemBackgroundColor) {
                    merged.frame.itemBackgroundColor = rawModule.itemBackgroundColor;
                }
            }
            // 老数据兼容：商品搜索曾使用 placeholder
            if (item.type === 'searchBar' && !rawModule.text && rawModule.placeholder) {
                merged.text = rawModule.placeholder;
            }
            return {
                ...item,
                type: item.type,
                label: item.label || def?.label || item.type,
                url: item.url || def?.url || 'mobile',
                moduleIndex: safeKey,
                isShow: item.isShow !== false,
                module: merged,
            };
        });
}

export function fallbackPageData(): DecoratePageData {
    return {pageModule: normalizePageModule(), moduleList: []};
}
