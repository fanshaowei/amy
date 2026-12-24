import {resolveFileSrc, toStoredKey} from '@/utils/fileUrl';
import {fetchData, fetchPage, joinIds, postBody, postQuery} from './common';
import type {PageResult} from './common';

export interface CategoryRecord {
    categoryId?: number;
    categoryName: string;
    parentId?: number;
    sortOrder?: number;
    /** 1显示 0隐藏 */
    isShow?: number;
    /** 1热门 0否 */
    isHot?: number;
    measureUnit?: string;
    keywords?: string;
    categoryDesc?: string;
    seoTitle?: string;
    shortName?: string;
    categoryPic?: string;
    categoryIco?: string;
    searchKeywords?: string;
    children?: CategoryRecord[];
}

const withUrls = (row: CategoryRecord): CategoryRecord => ({
    ...row,
    ...(row.categoryPic ? {categoryPic: resolveFileSrc(row.categoryPic)} : {}),
    ...(row.categoryIco ? {categoryIco: resolveFileSrc(row.categoryIco)} : {}),
});

const toPayload = (data: CategoryRecord): CategoryRecord => ({
    ...data,
    categoryPic: toStoredKey(data.categoryPic),
    categoryIco: toStoredKey(data.categoryIco),
});

export async function listCategories(params?: Record<string, unknown>): Promise<PageResult<CategoryRecord>> {
    const page = await fetchPage<CategoryRecord>('/shop/category/list', params);
    return {...page, rows: page.rows.map(withUrls)};
}

export async function getAllCategories(params?: { parentId?: number; isShow?: number }): Promise<CategoryRecord[]> {
    const rows = await fetchData<CategoryRecord[]>('/shop/category/getAllCategory', params);
    return (rows || []).map(withUrls);
}

export async function getCategory(id: number): Promise<CategoryRecord | null> {
    const row = await fetchData<CategoryRecord | null>('/shop/category/detail', {id});
    return row ? withUrls(row) : null;
}

export const createCategory = (data: CategoryRecord) => postBody('/shop/category/create', toPayload(data));

export const updateCategory = (data: CategoryRecord) => postBody('/shop/category/update', toPayload(data));

export const updateCategoryField = (id: number, field: string, val: string) =>
    postQuery('/shop/category/updateField', {id, field, val});

export const deleteCategory = (id: number) => postQuery('/shop/category/del', {id});

export const batchDeleteCategories = (ids: ReadonlyArray<string | number | bigint>) =>
    postQuery('/shop/category/batch', {ids: joinIds(ids)});

/** 将该分类下商品转移到目标分类 */
export const moveCategoryProducts = (id: number, targetCatId: number) =>
    postQuery('/shop/category/moveCat', {id, targetCatId});
