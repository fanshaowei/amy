import {fetchData, fetchPage, joinIds, postBody, postQuery} from './common';
import type {PageResult} from './common';

/** 运费模板明细 */
export interface ShippingTplInfoRecord {
    id?: number;
    shippingTypeId?: number;
    shippingTplId?: number;
    isFree?: number;
    isDefault?: number;
    /** 地区信息：{"area_regions":[[省id,市id,...]],"area_region_names":["省/市名称"]} */
    regionData?: string | {area_regions?: number[][]; area_region_names?: string[]};
    startNumber?: number;
    startPrice?: number;
    addNumber?: number;
    addPrice?: number;
    freePrice?: number;
    /** 1按件 2按重量 */
    pricingType?: number;
}

/** 运费模板 */
export interface ShippingTplRecord {
    shippingTplId?: number;
    shippingTime?: string;
    shippingTplName: string;
    /** 1包邮 0不包邮 */
    isFree?: number;
    /** 1按件 2按重量 */
    pricingType?: number;
    /** 1默认 0否 */
    isDefault?: number;
    shopId?: number;
    shipping_tpl_info?: ShippingTplInfoRecord[];
}

export async function listShippingTpls(params?: Record<string, unknown>): Promise<PageResult<ShippingTplRecord>> {
    return fetchPage<ShippingTplRecord>('/shop/setting/shippingTpl/list', params);
}

export const getShippingTplConfig = (shopId = 0) =>
    fetchData<{shipping_tpl_info?: ShippingTplInfoRecord[]} | null>('/shop/setting/shippingTpl/config', {shopId});

export const getShippingTplDetail = (id: number) =>
    fetchData<ShippingTplRecord | null>('/shop/setting/shippingTpl/detail', {id});

/** 后端 create/update 用 Map<String,Object> 按 snake_case 取值 */
export interface ShippingTplPayload {
    shipping_tpl_id?: number;
    shipping_tpl_name: string;
    shipping_time?: string;
    is_free?: number;
    pricing_type?: number;
    is_default?: number;
    shop_id?: number;
    shipping_tpl_info?: Array<{
        shipping_type_id?: number;
        is_free?: number;
        is_default?: number;
        region_data?: string;
        start_number?: number;
        start_price?: number;
        add_number?: number;
        add_price?: number;
        free_price?: number;
        pricing_type?: number;
    }>;
}

export const createShippingTpl = (data: ShippingTplPayload) =>
    postBody<number>('/shop/setting/shippingTpl/create', data);

export const updateShippingTpl = (data: ShippingTplPayload) =>
    postBody('/shop/setting/shippingTpl/update', data);

export const updateShippingTplField = (id: number, field: string, val: string) =>
    postQuery('/shop/setting/shippingTpl/updateField', {id, field, val});

export const deleteShippingTpl = (id: number) => postQuery('/shop/setting/shippingTpl/del', {id});

export const batchDeleteShippingTpls = (ids: ReadonlyArray<string | number | bigint>) =>
    postQuery('/shop/setting/shippingTpl/batch', {ids: joinIds(ids)});

/** 配送类型 */
export interface ShippingTypeRecord {
    shippingTypeId?: number;
    shippingTypeName: string;
    shippingDefaultId?: number;
    shippingTypeDesc?: string;
    shippingTimeDesc?: string;
    isSupportCod?: number;
    sortOrder?: number;
    shopId?: number;
}

export async function listShippingTypes(params?: Record<string, unknown>): Promise<PageResult<ShippingTypeRecord>> {
    return fetchPage<ShippingTypeRecord>('/shop/setting/shippingType/list', params);
}

export const getShippingType = (id: number) =>
    fetchData<ShippingTypeRecord | null>('/shop/setting/shippingType/detail', {id});

export const createShippingType = (data: ShippingTypeRecord) =>
    postBody('/shop/setting/shippingType/create', data);

export const updateShippingType = (data: ShippingTypeRecord) =>
    postBody('/shop/setting/shippingType/update', data);

export const updateShippingTypeField = (id: number, field: string, val: string) =>
    postQuery('/shop/setting/shippingType/updateField', {id, field, val});

export const deleteShippingType = (id: number) => postQuery('/shop/setting/shippingType/del', {id});

export const batchDeleteShippingTypes = (ids: ReadonlyArray<string | number | bigint>) =>
    postQuery('/shop/setting/shippingType/batch', {ids: joinIds(ids)});

/** 物流公司 */
export interface LogisticsCompanyRecord {
    logisticsId?: number;
    logisticsCode?: string;
    logisticsName: string;
    logisticsDesc?: string;
    sortOrder?: number;
    isShow?: number;
    shopId?: number;
    customerName?: string;
    customerPwd?: string;
    monthCode?: string;
    sendSite?: string;
    sendStaff?: string;
    expType?: string;
    apiLogisticsCode?: string;
}

export async function listLogisticsCompanies(params?: Record<string, unknown>): Promise<PageResult<LogisticsCompanyRecord>> {
    return fetchPage<LogisticsCompanyRecord>('/shop/setting/logisticsCompany/list', params);
}

/** 下拉选项用：展示中的物流公司 */
export async function getAllLogistics(shopId?: number): Promise<LogisticsCompanyRecord[]> {
    const data = await fetchData<{records?: LogisticsCompanyRecord[]; total?: number}>('/shop/setting/logisticsCompany/getAll', {shopId});
    return data?.records || [];
}

export const getLogisticsCompany = (id: number) =>
    fetchData<LogisticsCompanyRecord | null>('/shop/setting/logisticsCompany/detail', {id});

export const createLogisticsCompany = (data: LogisticsCompanyRecord) =>
    postBody('/shop/setting/logisticsCompany/create', data);

export const updateLogisticsCompany = (data: LogisticsCompanyRecord) =>
    postBody('/shop/setting/logisticsCompany/update', data);

export const updateLogisticsCompanyField = (id: number, field: string, val: string) =>
    postQuery('/shop/setting/logisticsCompany/updateField', {id, field, val});

export const deleteLogisticsCompany = (id: number) =>
    postQuery('/shop/setting/logisticsCompany/del', {id});

export const batchDeleteLogisticsCompanies = (ids: ReadonlyArray<string | number | bigint>) =>
    postQuery('/shop/setting/logisticsCompany/batch', {ids: joinIds(ids)});
