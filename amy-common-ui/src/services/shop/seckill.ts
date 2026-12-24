import {fetchData, fetchPage, joinIds, postBody, postQuery} from './common';
import type {PageResult} from './common';

/** 秒杀列表记录（对齐 Tigshop SeckillFilterState + Seckill 模型的 status_name / product 关联） */
export interface SeckillRecord {
    seckillId?: number;
    seckillName?: string;
    seckillStartTime?: string;
    seckillEndTime?: string;
    seckillLimitNum?: number;
    productId?: number;
    productName?: string;
    picThumb?: string;
    shopId?: number;
    /** 未开始 / 进行中 / 已结束 / -- */
    statusName?: string;
}

/** 秒杀商品项（对齐 Tigshop SeckillProductState） */
export interface SeckillProductItem {
    skuId?: number;
    productId?: number;
    picThumb?: string;
    productName?: string;
    skuValue?: string;
    skuData?: {name?: string; value?: string}[];
    skuSn?: string;
    skuTsn?: string;
    skuPrice?: number;
    skuStock?: number;
    productPrice?: number;
    productStock?: number;
    secondsSeckill?: number;
    tipValue?: string;
    seckillPrice?: number | string;
    seckillStock?: number | string;
    seckillSales?: number;
}

/** 秒杀表单（对齐 Tigshop SeckillFormState + Seckill::requestData） */
export interface SeckillForm {
    seckillId?: number;
    seckillName?: string;
    /** yyyy-MM-dd HH:mm:ss */
    seckillStartTime?: string;
    seckillEndTime?: string;
    seckillLimitNum?: number;
    productId?: number;
    seckillItem: SeckillProductItem[];
    shopId?: number;
    productName?: string;
    picThumb?: string;
}

/** 装修用秒杀商品（对齐 listForDecorate 返回） */
export interface SeckillDecorateItem extends SeckillRecord {
    seckillStock?: number;
    seckillSales?: number;
    productPrice?: number;
    productStock?: number;
}

export const listSeckills = (params?: Record<string, unknown>): Promise<PageResult<SeckillRecord>> =>
    fetchPage<SeckillRecord>('/shop/seckill/list', params);

export const listSeckillsForDecorate = (params?: Record<string, unknown>) =>
    fetchData<SeckillDecorateItem[]>('/shop/seckill/listForDecorate', params);

export const getSeckill = (id: number) => fetchData<SeckillForm>('/shop/seckill/detail', {id});

export const createSeckill = (data: SeckillForm) => postBody<boolean>('/shop/seckill/create', data);

/** 原版 updateSeckill 把 id 与表单一起放在 body；后端也兼容 query 参数 id */
export const updateSeckill = (data: SeckillForm) => postBody<boolean>('/shop/seckill/update', data);

export const deleteSeckill = (id: number) => postQuery<boolean>('/shop/seckill/del', {id});

/** 原版 batchSubmit：type=del */
export const batchSeckill = (ids: ReadonlyArray<string | number | bigint>, type = 'del') =>
    postQuery<boolean>('/shop/seckill/batch', {ids: joinIds(ids), type});
