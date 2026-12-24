import type {SelectOption} from '@/services/shop/common';

export const ORDER_STATUS_OPTIONS: SelectOption[] = [
    {label: '待支付', value: 0},
    {label: '待发货', value: 1},
    {label: '已发货', value: 2},
    {label: '已取消', value: 3},
    {label: '无效', value: 4},
    {label: '已完成', value: 5},
];

/** 订单状态标签页（对齐原版）：-1 全部，-2 已删除（is_del = 1） */
export const ORDER_STATUS_TABS: SelectOption[] = [
    {label: '全部', value: -1},
    {label: '待支付', value: 0},
    {label: '待发货', value: 1},
    {label: '已发货', value: 2},
    {label: '已取消', value: 3},
    {label: '无效', value: 4},
    {label: '已完成', value: 5},
    {label: '已删除', value: -2},
];

/** 支付方式（原版 payCode 列表） */
export const PAY_CODE_OPTIONS: SelectOption<string>[] = [
    {label: '微信支付', value: 'wechat'},
    {label: '支付宝', value: 'alipay'},
    {label: 'PayPal', value: 'paypal'},
    {label: 'YaBandPay微信', value: 'yabanpay_wechat'},
    {label: 'YaBandPay支付宝', value: 'yabanpay_alipay'},
    {label: '云支付微信', value: 'yunpay_wechat'},
    {label: '云支付支付宝', value: 'yunpay_alipay'},
    {label: '云支付云闪付', value: 'yunpay_yunshanfu'},
];

export const PAY_CODE_TEXT: Record<string, string> = Object.fromEntries(
    PAY_CODE_OPTIONS.map((item) => [item.value, item.label]),
);

/** 支付类型（pay_type_id）文案 */
export const PAY_TYPE_ID_TEXT: Record<number, string> = {
    1: '在线支付',
    2: '货到付款',
    3: '线下支付',
};

/** 订单标记颜色（原版 SignTag） */
export const ORDER_MARK_COLORS: Record<number, string> = {
    1: '#ff5050',
    2: '#ffba1f',
    3: '#2ecf92',
    4: '#16afff',
    5: '#792dff',
};

export const ORDER_MARK_OPTIONS: SelectOption[] = [
    {label: '标记 1', value: 1},
    {label: '标记 2', value: 2},
    {label: '标记 3', value: 3},
    {label: '标记 4', value: 4},
    {label: '标记 5', value: 5},
];

export const PAY_STATUS_OPTIONS: SelectOption[] = [
    {label: '未支付', value: 0},
    {label: '支付中', value: 1},
    {label: '已支付', value: 2},
    {label: '退款中', value: 3},
    {label: '已退款', value: 4},
];

export const SHIPPING_STATUS_OPTIONS: SelectOption[] = [
    {label: '未发货', value: 0},
    {label: '已发货', value: 1},
    {label: '已收货', value: 2},
    {label: '退货', value: 4},
];

export const SHIPPING_METHOD_OPTIONS: SelectOption[] = [
    {label: '物流发货', value: 1},
    {label: '商家自提', value: 2},
    {label: '无需配送', value: 3},
];

export const ORDER_STATUS_COLOR: Record<number, string> = {
    0: 'warning',
    1: 'processing',
    2: 'blue',
    3: 'default',
    4: 'default',
    5: 'success',
};

export const PAY_STATUS_COLOR: Record<number, string> = {
    0: 'default',
    1: 'processing',
    2: 'success',
    3: 'warning',
    4: 'error',
};

export const SHIPPING_STATUS_COLOR: Record<number, string> = {
    0: 'default',
    1: 'blue',
    2: 'success',
    4: 'error',
};

export const optionText = (options: SelectOption[], value?: number) =>
    options.find((item) => item.value === value)?.label || (value == null ? '-' : String(value));
