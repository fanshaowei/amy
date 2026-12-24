import {resolveFileSrc, toStoredKey} from '@/utils/fileUrl';
import {fetchData, fetchPage, joinIds, postBody, postQuery} from './common';
import type {PageResult} from './common';

/** 商品分组 */
export interface ProductGroupRecord {
    productGroupId?: number;
    productGroupName: string;
    productGroupSn?: string;
    productGroupDescription?: string;
    /** 关联商品 id，逗号分隔 */
    productIds?: string;
    addTime?: number;
    shopId?: number;
}

export async function listProductGroups(params?: Record<string, unknown>): Promise<PageResult<ProductGroupRecord>> {
    return fetchPage<ProductGroupRecord>('/shop/productGroup/list', params);
}

export const getProductGroup = (id: number) =>
    fetchData<ProductGroupRecord | null>('/shop/productGroup/detail', {id});

export const createProductGroup = (data: ProductGroupRecord) => postBody('/shop/productGroup/create', data);

export const updateProductGroup = (data: ProductGroupRecord) => postBody('/shop/productGroup/update', data);

export const deleteProductGroup = (id: number) => postQuery('/shop/productGroup/del', {id});

export const batchDeleteProductGroups = (ids: ReadonlyArray<string | number | bigint>) =>
    postQuery('/shop/productGroup/batch', {ids: joinIds(ids)});

/** 商品服务 */
export interface ProductServiceRecord {
    productServiceId?: number;
    productServiceName: string;
    productServiceDesc?: string;
    icoImg?: string;
    sortOrder?: number;
    /** 默认开启 1是 0否 */
    defaultOn?: number;
    shopId?: number;
}

const withServiceUrl = (row: ProductServiceRecord): ProductServiceRecord =>
    row.icoImg ? {...row, icoImg: resolveFileSrc(row.icoImg)} : row;

export async function listProductServices(params?: Record<string, unknown>): Promise<PageResult<ProductServiceRecord>> {
    const page = await fetchPage<ProductServiceRecord>('/shop/productServices/list', params);
    return {...page, rows: page.rows.map(withServiceUrl)};
}

export async function getProductService(id: number): Promise<ProductServiceRecord | null> {
    const row = await fetchData<ProductServiceRecord | null>('/shop/productServices/detail', {id});
    return row ? withServiceUrl(row) : null;
}

export const createProductService = (data: ProductServiceRecord) =>
    postBody('/shop/productServices/create', {...data, icoImg: toStoredKey(data.icoImg)});

export const updateProductService = (data: ProductServiceRecord) =>
    postBody('/shop/productServices/update', {...data, icoImg: toStoredKey(data.icoImg)});

export const updateProductServiceField = (id: number, field: string, val: string) =>
    postQuery('/shop/productServices/updateField', {id, field, val});

export const deleteProductService = (id: number) => postQuery('/shop/productServices/del', {id});

export const batchDeleteProductServices = (ids: ReadonlyArray<string | number | bigint>) =>
    postQuery('/shop/productServices/batch', {ids: joinIds(ids)});
