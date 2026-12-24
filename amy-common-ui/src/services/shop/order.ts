import {fetchData, fetchPage, joinIds, postBody, postQuery} from './common';
import type {PageResult} from './common';

/** 订单支付流水（列表展示：交易单号、支付方式标签） */
export interface OrderPayLog {
    paylogId?: number;
    paySn?: string;
    payName?: string;
    payCode?: string;
    payStatus?: number;
    transactionId?: string;
    payAmount?: number;
}

/** 订单（`order` 表，字段与后端 Order 实体一致） */
export interface OrderRecord {
    orderId?: number;
    orderSn?: string;
    userId?: number;
    parentOrderId?: number;
    parentOrderSn?: string;
    /** 0待确定 1待发货 2已发货 3已取消 4无效 5已完成 */
    orderStatus?: number;
    /** 0未发货 1已发货 2已收货 4退货 */
    shippingStatus?: number;
    /** 0未支付 1支付中 2已支付 3退款中 4已退款 */
    payStatus?: number;
    addTime?: number;
    consignee?: string;
    address?: string;
    regionIds?: string;
    regionNames?: string;
    addressData?: string;
    mobile?: string;
    email?: string;
    buyerNote?: string;
    adminNote?: string;
    /** 发货方式：1物流 2商家自提 3无需配送 */
    shippingMethod?: number;
    logisticsId?: number;
    logisticsName?: string;
    shippingTypeId?: number;
    shippingTypeName?: string;
    trackingNo?: string;
    shippingTime?: number;
    receivedTime?: number;
    payTypeId?: number;
    payTime?: number;
    isDel?: number;
    shopId?: number;
    isStoreSplited?: number;
    commentStatus?: number;
    totalAmount?: number;
    paidAmount?: number;
    unpaidAmount?: number;
    unrefundAmount?: number;
    productAmount?: number;
    couponAmount?: number;
    pointsAmount?: number;
    discountAmount?: number;
    balance?: number;
    onlinePaidAmount?: number;
    offlinePaidAmount?: number;
    serviceFee?: number;
    shippingFee?: number;
    invoiceFee?: number;
    orderSource?: string;
    isExchangeOrder?: number;
    invoiceData?: string;
    orderType?: number;
    mark?: number;
    vendorId?: number;
    /** 列表接口补充：订单商品项 */
    items?: OrderItemRecord[];
    /** 列表接口补充：下单会员 */
    user?: {userId?: number; username?: string; nickname?: string} | null;
    /** 列表接口补充：支付流水（已支付且非线下支付） */
    payLog?: OrderPayLog | null;
}

/** 订单商品项 */
export interface OrderItemRecord {
    itemId?: number;
    orderId?: number;
    orderSn?: string;
    userId?: number;
    price?: number;
    quantity?: number;
    productId?: number;
    productName?: string;
    productSn?: string;
    picThumb?: string;
    skuId?: number;
    skuData?: string;
    deliveryQuantity?: number;
    productType?: number;
    isGift?: number;
    shopId?: number;
    originPrice?: number;
    promotionData?: string;
    isSeckill?: number;
    extraSkuData?: string;
}

/** 订单金额明细（按店铺） */
export interface OrderAmountDetailRecord {
    orderDiscountDetailId?: number;
    orderId?: number;
    shopId?: number;
    shippingFee?: number;
    discountAmount?: number;
    couponAmount?: number;
    timeDiscountAmount?: number;
}

export interface OrderLogRecord {
    logId?: number;
    orderId?: number;
    orderSn?: string;
    adminId?: number;
    userId?: number;
    description?: string;
    logTime?: number;
    shopId?: number;
}

export interface OrderDetail {
    order: OrderRecord;
    items?: OrderItemRecord[];
    amountDetail?: OrderAmountDetailRecord[];
    couponDetail?: unknown[];
    logs?: OrderLogRecord[];
}

export async function listOrders(params?: Record<string, unknown>): Promise<PageResult<OrderRecord>> {
    return fetchPage<OrderRecord>('/shop/order/order/list', params);
}

export const getOrderDetail = (id: number) =>
    fetchData<OrderDetail | null>('/shop/order/order/detail', {id});

export interface DeliverParams {
    id: number;
    /** 1物流 2商家自提 3无需配送 */
    shippingMethod?: number;
    logisticsId?: number;
    trackingNo?: string;
    /** 后端作为商家备注写入 */
    billRemark?: string;
}

export const deliverOrder = (params: DeliverParams) => postQuery('/shop/order/order/deliver', params);

export const confirmOrderReceipt = (id: number) =>
    postQuery('/shop/order/order/confirmReceipt', {id});

export interface ModifyOrderMoneyParams {
    id: number;
    shippingFee?: number;
    invoiceFee?: number;
    serviceFee?: number;
    discountAmount?: number;
}

export const modifyOrderMoney = (params: ModifyOrderMoneyParams) =>
    postQuery('/shop/order/order/modifyMoney', params);

export const modifyOrderConsignee = (id: number, consignee: string, mobile: string, address: string) =>
    postQuery('/shop/order/order/modifyConsignee', {id, consignee, mobile, address});

export const modifyOrderShipping = (id: number, logisticsId?: number, trackingNo?: string) =>
    postQuery('/shop/order/order/modifyShipping', {id, logisticsId, trackingNo});

export const cancelOrder = (id: number) => postQuery('/shop/order/order/cancelOrder', {id});

export const deleteOrder = (id: number) => postQuery('/shop/order/order/delOrder', {id});

export const setOrderPaid = (id: number) => postQuery('/shop/order/order/setPaid', {id});

export const setOrderConfirm = (id: number) => postQuery('/shop/order/order/setConfirm', {id});

export const setOrderAdminNote = (id: number, adminNote: string) =>
    postQuery('/shop/order/order/setAdminNote', {id, adminNote});

export const splitStoreOrder = (id: number) => postQuery('/shop/order/order/splitStoreOrder', {id});

/** 批量设置订单标记：ids 逗号串，mark 传 0 清除标记 */
export const setOrderMark = (ids: number[], mark: number) =>
    postQuery('/shop/order/order/setMark', {ids: joinIds(ids), mark});

export async function listOrderLogs(orderId: number): Promise<OrderLogRecord[]> {
    const page = await fetchPage<OrderLogRecord>('/shop/order/order/orderLog/list', {orderId});
    return page.rows;
}

export const addOrderLog = (orderId: number, description: string) =>
    postQuery('/shop/order/order/orderLog/create', {orderId, description});

/** 订单设置（按 code + shopId 存 JSON 字符串；平台级为 order_config + shopId=0） */
export interface OrderConfigRecord {
    id?: number;
    shopId?: number;
    code: string;
    /** [JSON] 配置数据 */
    data?: string;
}

export const getOrderConfig = (code: string, shopId = 0) =>
    fetchData<OrderConfigRecord | null>('/shop/order/config/detail', {code, shopId});

export const saveOrderConfig = (data: OrderConfigRecord) =>
    postBody('/shop/order/config/save', data);
