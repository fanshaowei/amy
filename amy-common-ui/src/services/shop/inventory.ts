import {fetchData, fetchPage, joinIds, postQuery} from './common';
import type {PageResult} from './common';

/** 商品库存日志（只读，对齐原版 ProductInventoryLogFilterState） type：1入库(增) 2出库(减) */
export interface InventoryLogRecord {
    logId?: number;
    productId?: number;
    specId?: number;
    /** 原版 with(["product"]) 关联出的商品名称 */
    productName?: string;
    /** 变化后库存 / 剩余库存 */
    number?: number;
    /** 变化前库存 */
    oldNumber?: number;
    changeNumber?: number;
    type?: number;
    /** 原版「操作」列，取 product_inventory_log.desc */
    desc?: string;
    /** 原版 Model::getAddTimeAttr 已格式化为 yyyy-MM-dd HH:mm:ss */
    addTime?: string;
    shopId?: number;
}

/** 原版 controller 参数：keyword（按商品名称）/ type / page / size / sort_field / sort_order */
export interface InventoryLogParams {
    keyword?: string;
    type?: number;
    page?: number;
    size?: number;
    sort_field?: string;
    sort_order?: string;
}

export function listInventoryLogs(params?: InventoryLogParams): Promise<PageResult<InventoryLogRecord>> {
    return fetchPage<InventoryLogRecord>('/shop/productInventoryLog/list', params as Record<string, unknown> | undefined);
}

/** 商品询价 status：0未回复 1已回复 */
export interface PriceInquiryRecord {
    id?: number;
    mobile?: string;
    content?: string;
    productId?: number;
    remark?: string;
    status?: number;
    shopId?: number;
    createTime?: number;
}

export async function listPriceInquiries(params?: Record<string, unknown>): Promise<PageResult<PriceInquiryRecord>> {
    return fetchPage<PriceInquiryRecord>('/shop/priceInquiry/list', params);
}

export const getPriceInquiry = (id: number) =>
    fetchData<PriceInquiryRecord | null>('/shop/priceInquiry/detail', {id});

/** 回复询价：写入回复内容并把状态置为已回复 */
export const replyPriceInquiry = (id: number, remark: string) =>
    postQuery('/shop/priceInquiry/reply', {id, remark});

export const deletePriceInquiry = (id: number) => postQuery('/shop/priceInquiry/del', {id});

export const batchDeletePriceInquiries = (ids: ReadonlyArray<string | number | bigint>) =>
    postQuery('/shop/priceInquiry/batch', {ids: joinIds(ids)});
