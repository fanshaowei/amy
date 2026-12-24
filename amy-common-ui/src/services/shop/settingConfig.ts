import {fetchData, postBody} from './common';

/**
 * 「设置 → 商城设置」配置项，对齐 Tigshop api/setting/config.ts：
 * basicSettings / productSettings / shoppingSettings 与对应 save* 接口。
 * 后端 config 表按 biz_code 存值，getConfigByBizCode 只返回库中已有的项，故均为 Partial。
 */

/** 基础信息（原版 types/setting/config.d.ts 的 BaseConfig 子集） */
export interface BasicConfigValues {
    shopLogo?: string;
    shopName?: string;
    shopCompany?: number;
    shopCompanyTxt?: string;
    poweredBy?: number;
    poweredByLogo?: string;
    poweredByStatus?: number;
    defaultCopyright?: string;
    defaultTechSupport?: string;
    kefuAddress?: string;
    shopIcpNo?: string;
    shopIcpNoUrl?: string;
    shop110No?: string;
    shop110Link?: string;
    shopRegClosed?: number;
    closeOrder?: number;
}

/** 商品设置（原版 BasicProductConfig） */
export interface ProductConfigValues {
    dollarSign?: string;
    dollarSignCn?: string;
    snPrefix?: string;
    showSelledCount?: number;
    showMarketprice?: number;
    marketPriceRate?: number | string;
}

/** 交易设置（原版 BaseShoppingConfig） */
export interface ShoppingConfigValues {
    childAreaNeedRegion?: number;
    integralName?: string;
    integralScale?: number | string;
    orderSendPoint?: number | string;
    integralPercent?: number | string;
    commentSendPoint?: number | string;
    showSendPoint?: number | string;
    useQiandaoPoint?: number;
    canInvoice?: number;
    invoiceAdded?: number;
    returnConsignee?: string;
    returnMobile?: string;
    returnAddress?: string;
}

export const getBasicSettings = () =>
    fetchData<Partial<BasicConfigValues>>('/shop/setting/config/basicSettings');
export const saveBasicSettings = (data: Partial<BasicConfigValues>) =>
    postBody('/shop/setting/config/saveBasic', data);

export const getProductSettings = () =>
    fetchData<Partial<ProductConfigValues>>('/shop/setting/config/productSettings');
export const saveProductSettings = (data: Partial<ProductConfigValues>) =>
    postBody('/shop/setting/config/saveProduct', data);

export const getShoppingSettings = () =>
    fetchData<Partial<ShoppingConfigValues>>('/shop/setting/config/shoppingSettings');
export const saveShoppingSettings = (data: Partial<ShoppingConfigValues>) =>
    postBody('/shop/setting/config/saveShopping', data);
