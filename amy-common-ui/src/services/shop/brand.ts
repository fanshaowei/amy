import {resolveFileSrc, toStoredKey} from '@/utils/fileUrl';
import {fetchData, fetchPage, joinIds, postBody, postQuery} from './common';
import type {PageResult} from './common';

/** 品牌管理（含审核），status：0待审 1通过 2拒绝 */
export interface BrandRecord {
    brandId?: number;
    brandName: string;
    brandEnName?: string;
    brandLogo?: string;
    brandDesc?: string;
    siteUrl?: string;
    sortOrder?: number;
    /** 1显示 0隐藏 */
    isShow?: number;
    /** 1热门 0否 */
    brandIsHot?: number;
    brandType?: string;
    firstWord?: string;
    /** 审核状态 0待审 1通过 2拒绝 */
    status?: number;
    checkStatus?: number;
    rejectRemark?: string;
    shopId?: number;
}

const withUrls = (row: BrandRecord): BrandRecord => ({
    ...row,
    ...(row.brandLogo ? {brandLogo: resolveFileSrc(row.brandLogo)} : {}),
});

const toPayload = (data: BrandRecord): BrandRecord => ({
    ...data,
    brandLogo: toStoredKey(data.brandLogo),
});

export async function listBrands(params?: Record<string, unknown>): Promise<PageResult<BrandRecord>> {
    const page = await fetchPage<BrandRecord>('/shop/brand/list', params);
    return {...page, rows: page.rows.map(withUrls)};
}

export interface BrandSearchResult {
    brandList: BrandRecord[];
    firstWordList: string[];
}

/** 下拉选项用：对齐原版 product/brand/search，仅 is_show=1，支持 word 按首字母过滤 */
export async function searchBrands(word = ''): Promise<BrandSearchResult> {
    const res = await fetchData<BrandSearchResult>('/shop/brand/search', {word});
    return {
        brandList: (res.brandList ?? []).map(withUrls),
        firstWordList: res.firstWordList ?? [],
    };
}

export async function getBrand(id: number): Promise<BrandRecord | null> {
    const row = await fetchData<BrandRecord | null>('/shop/brand/detail', {id});
    return row ? withUrls(row) : null;
}

export const createBrand = (data: BrandRecord) => postBody('/shop/brand/create', toPayload(data));

export const updateBrand = (data: BrandRecord) => postBody('/shop/brand/update', toPayload(data));

export const updateBrandField = (id: number, field: string, val: string) =>
    postQuery('/shop/brand/updateField', {id, field, val});

export const deleteBrand = (id: number) => postQuery('/shop/brand/del', {id});

export const batchDeleteBrands = (ids: ReadonlyArray<string | number | bigint>) =>
    postQuery('/shop/brand/batch', {ids: joinIds(ids)});

export const auditBrand = (brandId: number, status: number, rejectRemark?: string) =>
    postQuery('/shop/brand/audit', {brandId, status, rejectRemark});

export const getBrandAuditWaitNum = () => fetchData<number>('/shop/brand/auditWaitNum');
