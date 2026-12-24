import {request} from '@umijs/max';
import {fetchData, postBody} from './common';

/** 订单导出栏目：key 为 camelCase 字段名，value 为中文标题 */
export type OrderExportItemMap = Record<string, string>;

export interface OrderExportParams {
    keyword?: string;
    orderStatus?: number;
    payStatus?: number;
    shippingStatus?: number;
    address?: string;
    email?: string;
    mobile?: string;
    logisticsId?: number;
    addStartTime?: string;
    addEndTime?: string;
    exportItem: string;
    page?: number;
    size?: number;
}

const EXPORT_TIMEOUT = 120_000;

/** 导出失败时后端返回 JSON（code/msg），需从 Blob 中解析出错误提示 */
const throwErrorIfJson = async (blob: Blob): Promise<void> => {
    if (!blob.type || !blob.type.includes('application/json')) return;
    const text = await blob.text();
    let msg = '导出失败';
    try {
        const parsed = JSON.parse(text) as {msg?: string; message?: string};
        msg = parsed?.msg || parsed?.message || msg;
    } catch {
        // 解析失败保留默认提示
    }
    throw new Error(msg);
};

/** 可选导出栏目（对齐 order/order/getExportItemList） */
export const getExportItemList = () =>
    fetchData<OrderExportItemMap>('/shop/order/order/getExportItemList');

/** 当前管理员已保存的导出栏目（对齐 order/order/exportItemInfo） */
export const getExportItemInfo = () =>
    fetchData<OrderExportItemMap>('/shop/order/order/exportItemInfo');

/** 保存当前管理员的导出栏目（对齐 order/order/saveExportItem） */
export const saveExportItem = (exportItem: string) =>
    postBody<boolean>('/shop/order/order/saveExportItem', {exportItem});

/** 导出订单 Excel（GET 文件流，对齐 order/order/orderExport） */
export async function downloadOrderExport(params: OrderExportParams, filename: string): Promise<void> {
    const blob = await request<Blob>('/shop/order/order/orderExport', {
        method: 'GET',
        params,
        responseType: 'blob',
        timeout: EXPORT_TIMEOUT,
    });
    await throwErrorIfJson(blob);
    const objectUrl = URL.createObjectURL(blob);
    const anchor = document.createElement('a');
    anchor.href = objectUrl;
    anchor.download = filename;
    document.body.appendChild(anchor);
    anchor.click();
    document.body.removeChild(anchor);
    URL.revokeObjectURL(objectUrl);
}
