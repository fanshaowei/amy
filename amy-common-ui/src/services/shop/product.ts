import {resolveFileSrc, resolveRichText, toStoredHtml, toStoredKey} from '@/utils/fileUrl';
import {fetchData, fetchPage, joinIds, postBody, postQuery} from './common';
import type {PageResult} from './common';

/** 商品 SPU */
export interface ProductRecord {
    productId?: number;
    productName?: string;
    productSn?: string;
    productTsn?: string;
    productStock?: number;
    productPrice?: number;
    marketPrice?: number;
    shippingTplId?: number;
    /** 1上架 0下架 */
    productStatus?: number;
    /** 1普通 2虚拟 3卡密 4付费内容 */
    productType?: number;
    categoryId?: number;
    brandId?: number;
    shopId?: number;
    keywords?: string;
    shopCategoryId?: number;
    /** 0待审 1通过 2未通过 */
    checkStatus?: number;
    checkReason?: string;
    clickCount?: number;
    productWeight?: number;
    isPromote?: number;
    promotePrice?: number;
    promoteStartDate?: number;
    promoteEndDate?: number;
    productBrief?: string;
    /** HTML 富文本 */
    productDesc?: string;
    picUrl?: string;
    picThumb?: string;
    picOriginal?: string;
    freeShipping?: number;
    integral?: number;
    addTime?: number;
    sortOrder?: number;
    isDelete?: number;
    isBest?: number;
    isNew?: number;
    isHot?: number;
    lastUpdate?: number;
    remark?: string;
    virtualSales?: number;
    isSupportReturn?: number;
    isSupportCod?: number;
    /** 卡密商品绑定的卡券分组 */
    cardGroupId?: number;
}

/** 商品规格 SKU */
export interface ProductSkuRecord {
    skuId?: number;
    productId?: number;
    /** 规格值组合文本 */
    skuValue?: string;
    /** [JSON] 规格值 */
    skuData?: string;
    skuSn?: string;
    skuStock?: number;
    skuTsn?: string;
    skuPrice?: number;
    vendorProductSkuId?: number;
}

/** 商品属性 */
export interface ProductAttributeRecord {
    attributesId?: number;
    productId?: number;
    /** 0普通 1规格 2附加规格 */
    attrType?: number;
    attrName?: string;
    attrValue?: string;
    attrPrice?: number;
    attrColor?: string;
    attrPic?: string;
    attrPicThumb?: string;
}

/** 商品相册 */
export interface ProductGalleryRecord {
    picId?: number;
    productId?: number;
    picUrl?: string;
    picDesc?: string;
    picThumb?: string;
    picOriginal?: string;
    picLarge?: string;
    sortOrder?: number;
}

export interface ProductDetail {
    item: ProductRecord;
    attr_list?: ProductAttributeRecord[];
    product_list?: ProductSkuRecord[];
    img_list?: ProductGalleryRecord[];
}

/** 商品属性值项（对齐 Tigshop 商品编辑 attrList） */
export interface ProductAttrItem {
    /** 0普通 1规格 2附加规格 */
    attrType?: number;
    attrName?: string;
    attrValue?: string;
    /** 附加金额（附加规格用） */
    attrPrice?: number;
    attrColor?: string;
    attrPic?: string;
    attrPicThumb?: string;
}

/** 商品属性分组：属性名/规格名 + 值列表 */
export interface ProductAttrGroup {
    attrName?: string;
    attrList?: ProductAttrItem[];
}

/** 商品属性分组集合（normal 普通属性 / spe 规格 / extra 附加规格） */
export interface ProductAttrList {
    normal?: ProductAttrGroup[];
    spe?: ProductAttrGroup[];
    extra?: ProductAttrGroup[];
}

export interface ProductSaveReq {
    product: ProductRecord;
    productList?: ProductSkuRecord[];
    /** 属性分组；不传则不改动已有属性 */
    attrList?: ProductAttrList;
    shopId?: number;
}

const withItemUrls = (item: ProductRecord): ProductRecord => ({
    ...item,
    ...(item.picUrl ? {picUrl: resolveFileSrc(item.picUrl)} : {}),
    ...(item.picThumb ? {picThumb: resolveFileSrc(item.picThumb)} : {}),
    ...(item.picOriginal ? {picOriginal: resolveFileSrc(item.picOriginal)} : {}),
    ...(item.productDesc ? {productDesc: resolveRichText(item.productDesc)} : {}),
});

/** 写接口统一把展示地址还原为资源 key，富文本内图片同步还原 */
const toSubmitProduct = (product: ProductRecord): ProductRecord => {
    const picUrl = toStoredKey(product.picUrl);
    return {
        ...product,
        picUrl,
        picThumb: toStoredKey(product.picThumb) || picUrl,
        ...(product.productDesc ? {productDesc: toStoredHtml(product.productDesc)} : {}),
    };
};

export async function listProducts(params?: Record<string, unknown>): Promise<PageResult<ProductRecord>> {
    const page = await fetchPage<ProductRecord>('/shop/product/list', params);
    return {
        ...page,
        rows: page.rows.map((row) => ({
            ...row,
            ...(row.picUrl ? {picUrl: resolveFileSrc(row.picUrl)} : {}),
            ...(row.picThumb ? {picThumb: resolveFileSrc(row.picThumb)} : {}),
        })),
    };
}

export async function getProductDetail(id: number): Promise<ProductDetail | null> {
    const detail = await fetchData<ProductDetail | null>('/shop/product/detail', {id});
    if (!detail?.item) return detail;
    return {
        ...detail,
        item: withItemUrls(detail.item),
        attr_list: (detail.attr_list || []).map((attr) => ({
            ...attr,
            ...(attr.attrPic ? {attrPic: resolveFileSrc(attr.attrPic)} : {}),
            ...(attr.attrPicThumb ? {attrPicThumb: resolveFileSrc(attr.attrPicThumb)} : {}),
        })),
        product_list: detail.product_list || [],
        img_list: (detail.img_list || []).map((img) => ({
            ...img,
            ...(img.picUrl ? {picUrl: resolveFileSrc(img.picUrl)} : {}),
            ...(img.picThumb ? {picThumb: resolveFileSrc(img.picThumb)} : {}),
            ...(img.picLarge ? {picLarge: resolveFileSrc(img.picLarge)} : {}),
            ...(img.picOriginal ? {picOriginal: resolveFileSrc(img.picOriginal)} : {}),
        })),
    };
}

/** 属性图片写回资源 key（读取详情时已解析为展示地址） */
const toSubmitAttrList = (attrList: ProductAttrList): ProductAttrList => {
    const convertGroup = (groups?: ProductAttrGroup[]): ProductAttrGroup[] =>
        (groups ?? []).map((group) => ({
            attrName: group.attrName,
            attrList: (group.attrList ?? []).map((item) => {
                const attrPic = toStoredKey(item.attrPic);
                return {
                    ...item,
                    attrPic,
                    attrPicThumb: toStoredKey(item.attrPicThumb) || attrPic,
                };
            }),
        }));
    return {
        normal: convertGroup(attrList.normal),
        spe: convertGroup(attrList.spe),
        extra: convertGroup(attrList.extra),
    };
};

export const createProduct = (req: ProductSaveReq) =>
    postBody<number>('/shop/product/create', {
        ...req,
        product: toSubmitProduct(req.product),
        ...(req.attrList ? {attrList: toSubmitAttrList(req.attrList)} : {}),
    });

export const updateProduct = (req: ProductSaveReq) =>
    postBody<number>('/shop/product/update', {
        ...req,
        product: toSubmitProduct(req.product),
        ...(req.attrList ? {attrList: toSubmitAttrList(req.attrList)} : {}),
    });

export const copyProduct = (productId: number) => postQuery<number>('/shop/product/copy', {productId});

export const updateProductField = (productId: number, field: string, val: string) =>
    postQuery('/shop/product/updateField', {productId, field, val});

export const auditProduct = (productId: number, checkStatus: number, checkReason?: string) =>
    postQuery('/shop/product/audit', {productId, checkStatus, checkReason});

/** 软删除到回收站（is_delete=1） */
export const deleteProduct = (productId: number) => postQuery('/shop/product/del', {productId});

/** 从回收站恢复（is_delete=0） */
export const recycleProduct = (productId: number) => postQuery('/shop/product/recycle', {productId});

export const batchProducts = (productIds: ReadonlyArray<string | number | bigint>, type: 'del' | 'restore') =>
    postQuery('/shop/product/batch', {productIds: joinIds(productIds), type});

export const getProductWaitingCheckedCount = (shopId?: number) =>
    fetchData<number>('/shop/product/getWaitingCheckedCount', {shopId});
