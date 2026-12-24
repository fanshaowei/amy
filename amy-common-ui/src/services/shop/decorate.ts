import {resolveFileSrc, toStoredKey} from '@/utils/fileUrl';
import {fetchData, fetchPage, joinIds, postBody, postQuery} from './common';
import type {PageResult} from './common';

/** 主题风格配置（config.themeStyle 为 JSON 字符串） */
export interface ThemeStyleConfig {
    themeStyle?: string;
}

export const getThemeStyle = () => fetchData<ThemeStyleConfig>('/shop/setting/config/themeStyleSettings');
export const saveThemeStyle = (themeStyle: string) =>
    postBody<boolean>('/shop/setting/config/saveThemeStyle', {themeStyle});

/** 分类页装修配置：1/2/3 三种样式 */
export interface CategoryDecorateConfig {
    productCategoryDecorateType?: number;
}

export const getCategoryDecorateSettings = () =>
    fetchData<CategoryDecorateConfig>('/shop/setting/config/categoryDecorateSettings');
export const saveCategoryDecorateSettings = (productCategoryDecorateType: number) =>
    postBody<boolean>('/shop/setting/config/saveCategoryDecorate', {productCategoryDecorateType});

/** 首页分类导航 banner 项（与原版 FormAddGallery 结构一致） */
export interface CatNavBanner {
    picId?: number;
    picName?: string;
    picThumb?: string;
    picUrl?: string;
}

export interface MobileCatNavRecord {
    mobileCatNavId?: number;
    categoryId?: number;
    categoryName?: string;
    catColor?: string;
    imgUrl?: CatNavBanner[];
    childCatIds?: number[];
    brandIds?: number[];
    isShow?: number;
    sortOrder?: number;
    catNameAlias?: string;
}

export interface MobileCatNavForm {
    id?: number;
    categoryId?: number;
    catColor?: string;
    imgUrl: CatNavBanner[];
    childCatIds: number[];
    brandIds: number[];
    isShow: number;
    sortOrder: number;
}

type RawBanner = CatNavBanner & {
    pic_id?: number;
    pic_name?: string;
    pic_thumb?: string;
    pic_url?: string;
};

/** 兼容历史数据中的 snake_case 图片项及无前导斜杠的旧资源路径（如 img/gallery/...） */
export const resolveNavImage = (raw?: string | null): string => {
    const value = (raw ?? '').trim();
    if (!value) return '';
    if (/^(https?:)?\/\//i.test(value) || value.startsWith('/')) return resolveFileSrc(value);
    return resolveFileSrc(`/${value}`);
};

const withBannerUrls = (item: RawBanner): CatNavBanner => {
    const picUrl = item.picUrl ?? item.pic_url;
    const picThumb = item.picThumb ?? item.pic_thumb;
    return {
        picId: item.picId ?? item.pic_id,
        picName: item.picName ?? item.pic_name,
        picUrl: resolveNavImage(picUrl),
        picThumb: resolveNavImage(picThumb || picUrl),
    };
};

/** 表单只维护 picUrl，提交时统一把 picThumb 同步为同一张图，保持相册项结构完整 */
const toBannerStored = (item: CatNavBanner): CatNavBanner => {
    const key = toStoredKey(item.picUrl || item.picThumb);
    return {
        ...(item.picId !== undefined ? {picId: item.picId} : {}),
        ...(item.picName !== undefined ? {picName: item.picName} : {}),
        picUrl: key,
        picThumb: key,
    };
};

const withUrls = (row: MobileCatNavRecord): MobileCatNavRecord => ({
    ...row,
    imgUrl: (row.imgUrl ?? []).map(withBannerUrls),
});

export async function listMobileCatNav(params?: Record<string, unknown>): Promise<PageResult<MobileCatNavRecord>> {
    const page = await fetchPage<MobileCatNavRecord>('/shop/decorate/mobileCatNav/list', params);
    return {...page, rows: page.rows.map(withUrls)};
}

export async function getMobileCatNav(id: number): Promise<MobileCatNavRecord | null> {
    const row = await fetchData<MobileCatNavRecord | null>('/shop/decorate/mobileCatNav/detail', {id});
    return row ? withUrls(row) : null;
}

const toPayload = (form: MobileCatNavForm) => ({
    ...form,
    imgUrl: form.imgUrl.map(toBannerStored),
});

export const createMobileCatNav = (form: MobileCatNavForm) =>
    postBody<boolean>('/shop/decorate/mobileCatNav/create', toPayload(form));

export const updateMobileCatNav = (form: MobileCatNavForm) =>
    postBody<boolean>('/shop/decorate/mobileCatNav/update', toPayload(form));

export const updateMobileCatNavField = (id: number, field: string, val: string | number) =>
    postQuery<boolean>('/shop/decorate/mobileCatNav/updateField', {id, field, val: String(val)});

export const deleteMobileCatNav = (id: number) =>
    postQuery<boolean>('/shop/decorate/mobileCatNav/del', {id});

export const batchDeleteMobileCatNav = (ids: ReadonlyArray<string | number | bigint>) =>
    postQuery<boolean>('/shop/decorate/mobileCatNav/batch', {ids: joinIds(ids), type: 'del'});

/** ===== 页面管理（对齐原版 mobileDecorate） ===== */
export interface MobileDecoratePage {
    decorateId: number;
    decorateTitle: string;
    updateTime: number;
    status: number;
    isHome: number;
    decorateType: number;
    typeName?: string;
}

export interface MobileDecorateDetail extends MobileDecoratePage {
    data?: string | null;
    draftData?: string | null;
}

export interface MobileDecorateForm {
    id?: number;
    decorateTitle: string;
    decorateType?: number;
}

export interface DecorateShareResult {
    sn: string;
    token: string;
    apiUrl: string;
}

export async function listMobileDecoratePages(params?: Record<string, unknown>): Promise<PageResult<MobileDecoratePage>> {
    return fetchPage<MobileDecoratePage>('/shop/decorate/mobileDecorate/list', params);
}

export const getMobileDecorateDetail = (id: number) =>
    fetchData<MobileDecorateDetail>('/shop/decorate/mobileDecorate/detail', {id});

export const createMobileDecoratePage = (form: MobileDecorateForm) =>
    postBody<boolean>('/shop/decorate/mobileDecorate/create', form);

export const updateMobileDecoratePage = (form: MobileDecorateForm) =>
    postBody<boolean>('/shop/decorate/mobileDecorate/update', form);

export const setMobileDecorateHome = (id: number) =>
    postQuery<boolean>('/shop/decorate/mobileDecorate/setHome', {id});

export const copyMobileDecoratePage = (id: number) =>
    postQuery<boolean>('/shop/decorate/mobileDecorate/copy', {id});

export const updateMobileDecorateField = (id: number, field: string, val: string) =>
    postQuery<boolean>('/shop/decorate/mobileDecorate/updateField', {id, field, val});

export const deleteMobileDecoratePage = (id: number) =>
    postQuery<boolean>('/shop/decorate/mobileDecorate/del', {id});

export const batchDeleteMobileDecoratePages = (ids: ReadonlyArray<string | number | bigint>) =>
    postQuery<boolean>('/shop/decorate/mobileDecorate/batch', {ids: joinIds(ids), type: 'del'});

export const shareMobileDecorate = (id: number) =>
    fetchData<DecorateShareResult>('/shop/decorate/decorateShare/share', {decorate_id: id});

export const importMobileDecorate = (url: string) =>
    postBody<boolean>('/shop/decorate/decorateShare/import', {url});

/** ===== 主导航栏（对齐原版 decorateDiscrete / mobileNav） ===== */
export interface NavLink {
    path?: string;
    label?: string;
    name?: string;
    link?: string;
    id?: number;
    data?: Record<string, unknown>;
}

export interface MobileNavItem {
    picTitle?: string;
    picThumb?: string;
    picUrl?: string;
    picActiveThumb?: string;
    picActiveUrl?: string;
    picId?: number;
    picName?: string;
    picLink?: NavLink | string;
}

export interface MobileNavData {
    navList: MobileNavItem[];
}

/** 基础页面链接（对齐原版 PcNavigationService::getBaseLink） */
export const BASE_LINK_OPTIONS = [
    {name: '商城首页', link: '/'},
    {name: '分类页面（仅分类）', link: 'list'},
    {name: '限时秒杀', link: 'seckill/list'},
    {name: '购物车', link: 'cart'},
    {name: '搜索页面', link: 'search'},
    {name: '会员首页', link: 'member'},
    {name: '我的优惠券', link: 'member/coupon/list'},
    {name: '我的订单', link: 'member/order/list'},
    {name: '待评价订单', link: 'member/comment/list'},
    {name: '收货地址', link: 'member/address/list'},
    {name: '退换货', link: 'member/return/list'},
    {name: '账户余额', link: 'member/account/detail'},
    {name: '我的积分', link: 'member/point/list'},
    {name: '收藏商品', link: 'member/collectProduct/list'},
    {name: '留言咨询', link: 'member/feedback/list'},
    {name: '站内消息', link: 'member/userMessage/list'},
    {name: '发票管理', link: 'member/orderInvoice/list'},
    {name: '账号信息', link: 'member/profile/info'},
];

export interface DecorateDiscreteDetail {
    id?: number;
    decorateSn?: string;
    decorateName?: string;
    data?: MobileNavData | null;
}

export const getMobileNav = () =>
    fetchData<DecorateDiscreteDetail | null>('/shop/decorate/decorateDiscrete/detail', {decorateSn: 'mobileNav'});

export const saveMobileNav = (data: MobileNavData) =>
    postBody<boolean>('/shop/decorate/decorateDiscrete/update', {decorateSn: 'mobileNav', data});

/** ===== 移动端装修编辑器（对齐原版 decorate/decorate/detail|loadDraftData|saveDraft|publish） ===== */
export interface DecorateModuleItem {
    type: string;
    label?: string;
    url?: string;
    moduleIndex?: number;
    isShow?: boolean;
    module: Record<string, any>;
}

export interface DecoratePageData {
    pageModule: Record<string, any>;
    moduleList: DecorateModuleItem[];
}

export interface DecorateEditorDetail {
    decorateId: number;
    decorateTitle: string;
    decorateType: number;
    isHome: number;
    status: number;
    shopId?: number;
    localeId?: number;
    parentId?: number;
    updateTime?: number;
    data?: DecoratePageData | null;
    draftData?: DecoratePageData | null;
}

export const getDecorateEditorDetail = (id: number) =>
    fetchData<DecorateEditorDetail | null>('/shop/decorate/decorate/detail', {id});

export const loadDecorateDraftData = (id: number) =>
    fetchData<DecoratePageData | Record<string, never>>('/shop/decorate/decorate/loadDraftData', {id});

export const saveDecorateDraft = (payload: {id: number; decorateType?: number; localeId?: number; parentId?: number; data: DecoratePageData}) =>
    postBody<boolean>('/shop/decorate/decorate/saveDraft', payload);

export const publishDecorate = (payload: {id: number; decorateType?: number; localeId?: number; parentId?: number; data: DecoratePageData}) =>
    postBody<boolean>('/shop/decorate/decorate/publish', payload);
