import request from "@/utils/request";
import type { OrderNumResponse, OrderListResponse, OrderInfoResponse, ShippingInfoResponse } from "@/types/user/order";

// 会员端订单操作接口后端使用 @RequestParam 接收参数（非 JSON body），
// POST 必须按表单编码提交，否则后端报 Required request parameter 'id' is not present，
// 前端表现为弹窗确认后无任何反应
const postForm = (url: string, data: Record<string, any>) => {
    const body = Object.keys(data)
        .filter((key) => data[key] !== undefined && data[key] !== null)
        .map((key) => `${encodeURIComponent(key)}=${encodeURIComponent(String(data[key]))}`)
        .join("&");
    return request({
        url,
        method: "post",
        data: body,
        header: { "Content-Type": "application/x-www-form-urlencoded" }
    });
};

// 获取商品订单列表
export const getOrderList = (params: any) => {
    return request<OrderListResponse>({
        url: "user/order/list",
        method: "get",
        params
    });
};

export const getOrderNum = () => {
    return request<OrderNumResponse>({
        url: "user/order/orderNum",
        method: "get"
    });
};

// 删除
export const delOrder = (data: object) => {
    return postForm("user/order/delOrder", data as Record<string, any>);
};
// 取消订单
export const cancelOrder = (data: object) => {
    return postForm("user/order/cancelOrder", data as Record<string, any>);
};
//获取订单详情
export const getOrder = (params: object) => {
    return request<OrderInfoResponse>({
        url: "user/order/detail",
        method: "get",
        params
    });
};

// 再次购买
export const orderBuyAgain = (data: object) => {
    return postForm("user/order/buyAgain", data as Record<string, any>);
};

export const confirmReceipt = (data: object) => {
    return postForm("user/order/confirmReceipt", data as Record<string, any>);
};

export const getShippingInfo = (params: object) => {
    return request<ShippingInfoResponse>({
        url: "user/order/shippingInfo",
        method: "get",
        params
    });
};
