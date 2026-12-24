import {fetchData, fetchPage, postQuery} from './common';
import type {PageResult} from './common';

/** 售后单（状态：1审核中 2审核通过 3拒绝 4待寄回 5已寄回 6已完成 7已取消） */
export interface AftersalesRecord {
    aftersaleId?: number;
    /** 1退货退款 2换货 3维修 4其它 5仅退款 */
    aftersaleType?: number;
    status?: number;
    pics?: string;
    description?: string;
    reply?: string;
    addTime?: number;
    trackingNo?: string;
    logisticsName?: string;
    returnAddress?: string;
    aftersaleReason?: string;
    aftersalesSn?: string;
    orderId?: number;
    userId?: number;
    refundAmount?: number;
    shopId?: number;
    auditTime?: number;
    dealTime?: number;
    finalTime?: number;
    returnGoodsTip?: string;
    /** 列表展示用：订单编号 */
    orderSn?: string;
    /** 列表展示用：订单发货时间 */
    shippingTime?: number;
    /** 列表展示用：申请人昵称 */
    userName?: string;
    /** 列表展示用：售后商品项（含商品信息） */
    aftersalesItems?: AftersalesListItem[];
}

/** 售后列表商品项：售后项 + 关联订单项的商品信息 */
export interface AftersalesListItem {
    aftersalesItemId?: number;
    orderItemId?: number;
    number?: number;
    productId?: number;
    productName?: string;
    productSn?: string;
    picThumb?: string;
    price?: number;
    quantity?: number;
    /** 【JSON】sku 信息 */
    skuData?: string;
}

export interface AftersalesItemRecord {
    aftersalesItemId?: number;
    orderItemId?: number;
    number?: number;
    aftersaleId?: number;
}

export interface AftersalesLogRecord {
    logId?: number;
    aftersaleId?: number;
    logInfo?: string;
    addTime?: number;
    adminName?: string;
    refundMoney?: number;
    refundType?: number;
    refundDesc?: string;
    userName?: string;
    returnPic?: string;
}

export interface AftersalesDetail {
    aftersale: AftersalesRecord;
    items?: AftersalesItemRecord[];
    /** 售后商品项对应的订单项（商品图片、名称、价格、购买数量） */
    orderItems?: OrderItemRecord[];
    logs?: AftersalesLogRecord[];
    order?: {
        orderId?: number;
        orderSn?: string;
        orderStatus?: number;
        payStatus?: number;
        totalAmount?: number;
    } | null;
}

export interface OrderItemRecord {
    itemId?: number;
    orderId?: number;
    orderSn?: string;
    productId?: number;
    productName?: string;
    productSn?: string;
    picThumb?: string;
    skuId?: number;
    /** 【JSON】sku 信息 [{sku_id, sku_value, sku_name}] */
    skuData?: string;
    price?: number;
    quantity?: number;
    deliveryQuantity?: number;
}

export async function listAftersales(params?: Record<string, unknown>): Promise<PageResult<AftersalesRecord>> {
    return fetchPage<AftersalesRecord>('/shop/order/aftersales/list', params);
}

export const getAftersaleApplyTypes = () =>
    fetchData<Record<string, string>>('/shop/order/aftersales/applyType');

export const getReturnGoodsStatuses = () =>
    fetchData<Record<string, string>>('/shop/order/aftersales/returnGoodsStatus');

export const getAftersaleDetail = (id: number) =>
    fetchData<AftersalesDetail | null>('/shop/order/aftersales/detail', {id});

export interface AuditAftersaleParams {
    id: number;
    /** 2审核通过 3拒绝 4要求寄回 */
    status: number;
    reply?: string;
    refundAmount?: number;
    returnAddress?: string;
}

export const auditAftersale = (params: AuditAftersaleParams) =>
    postQuery('/shop/order/aftersales/update', params);

export const receiveAftersale = (id: number) =>
    postQuery('/shop/order/aftersales/receive', {id});

export interface AftersaleRecordParams {
    aftersale_id: number;
    log_info?: string;
    adminName?: string;
    refundMoney?: number;
    refundType?: number;
    refundDesc?: string;
}

export const recordAftersale = (params: AftersaleRecordParams) =>
    postQuery('/shop/order/aftersales/record', params);

export const completeAftersale = (id: number) =>
    postQuery('/shop/order/aftersales/complete', {id});
