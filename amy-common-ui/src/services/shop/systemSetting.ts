import {postBody, fetchData} from './common';

/**
 * 「设置 → 系统设置」配置项，严格对齐 Tigshop-Admin：
 * api/setting/config.ts（getConfigGlobal / getConfigLogin）与 api/setting/payment.ts，
 * 后端 php/app/adminapi/controller/setting/Config.php 的 globalSettings / loginSettings / *PaySettings。
 *
 * 后端 config 表按 biz_code 存值，getConfigByBizCode 只返回库中已有的项，故均为 Partial；
 * 敏感字段按 ConfigService::fuzzyConfig 居中打码，原样提交时后端自动还原库中原文。
 */

/** 国家 / 地区选项（globalSettings 附带的 countries，来自 region parent_id=0） */
export interface CountryOption {
    regionId: number;
    regionName: string;
}

/** 货币选项（yabanpayCurrencyList / paypalCurrencyList，原版 json_decode 后给下拉使用） */
export interface CurrencyOption {
    id?: number;
    name: string;
    value: string;
}

/** 原版 types/setting/config.d.ts 的 GlobalConfig */
export interface GlobalConfigValues {
    layout?: string;
    navTheme?: string;
    primaryColor?: string;
    adminLightLogo?: string;
    versionInfoHidden?: number;
    pcDomain?: string;
    h5Domain?: string;
    adminDomain?: string;
    imDomain?: string;
    uploadMaxSize?: number;
    autoRedirect?: number;
    shopTitle?: string;
    shopTitleSuffix?: string;
    shopKeywords?: string;
    shopDesc?: string;
    defaultAvatar?: string;
    icoImg?: string;
    icoDefinedCss?: string;
    storageType?: number;
    storageSaveFullPath?: number;
    storageLocalUrl?: string;
    storageOssUrl?: string;
    storageOssAccessKeyId?: string;
    storageOssAccessKeySecret?: string;
    storageOssBucket?: string;
    storageOssRegion?: string;
    storageCosUrl?: string;
    storageCosSecretId?: string;
    storageCosSecretKey?: string;
    storageCosBucket?: string;
    storageCosRegion?: string;
    langOn?: number;
    langType?: number;
    defaultCountry?: number;
    langVolcengineAccessKey?: string;
    langVolcengineSecret?: string;
    msgHackWord?: string;
    isOpenPscws?: number;
    shopDefaultRegions?: string;
    searchKeywords?: string;
    countries?: CountryOption[];
}

/** 原版 types/setting/config.d.ts 的 LoginConfig */
export interface LoginConfigValues {
    isOpenMobileAreaCode?: number;
    usernamePrefix?: string;
    openWechatRegister?: number;
    wechatRegisterBindPhone?: number;
    openWechatOauth?: number;
    googleLoginOn?: number;
    googleClientId?: string;
    googleClientSecret?: string;
    facebookLoginOn?: number;
    facebookClientId?: string;
    facebookClientSecret?: string;
    wechatAppId?: string;
    wechatAppSecret?: string;
    wechatServerUrl?: string;
    wechatServerToken?: string;
    wechatServerSecret?: string;
    openEmailRegister?: number;
}

/** 支付基础设置（BasicPaySettingsForm） */
export interface BasicPayValues {
    useSurplus?: number;
    usePoints?: number;
    useCoupon?: number;
}

/** 微信支付（WechatPaySettingsForm） */
export interface WechatPayValues {
    useWechat?: number;
    wechatMchidType?: number;
    wechatPayMchid?: string;
    wechatPaySubMchid?: string | number;
    wechatPayKey?: string;
    wechatPaySerialNo?: string;
    wechatPayCertificate?: number;
    wechatPayPrivateKey?: number;
    wechatPayCheckType?: number;
    wechatPayPlatformCertificate?: number;
    wechatPayPublicKeyId?: string | number;
    wechatPayPublicKey?: number;
    wechatMiniProgramAppId?: string;
    wechatMiniProgramSecret?: string;
    wechatPayAppId?: string;
    wechatPayAppSecret?: string;
}

/** 支付宝（AliPaySettingsForm） */
export interface AliPayValues {
    useAlipay?: number;
    alipayAppid?: string;
    alipayMobileAppid?: string;
    alipayRsaPrivateKey?: string;
    alipayRsaPublicKey?: string;
}

/** YaBandPay（YaBandPaySettingsForm） */
export interface YabanPayValues {
    useYabanpay?: number;
    useYabanpayWechat?: number;
    useYabanpayAlipay?: number;
    yabanpayCurrency?: string;
    yabandpayUid?: string;
    yabandpaySecretKey?: string;
    yabanpayCurrencyList?: CurrencyOption[];
}

/** 线下支付（OfflinePaySettingsForm） */
export interface OfflinePayValues {
    useOffline?: number;
    offlinePayBank?: string;
    offlinePayCompany?: string;
}

/** PayPal（PayPalSettingsForm） */
export interface PayPalValues {
    usePaypal?: number;
    paypalCurrency?: string;
    paypalClientId?: string;
    paypalSecret?: string;
    paypalCurrencyList?: CurrencyOption[];
}

/** 云支付（YunPaySettingsForm） */
export interface YunPayValues {
    useYunpay?: number;
    yunpayUid?: string;
    yunpaySecretKey?: string;
}

const GET = <T>(path: string) => fetchData<Partial<T>>(`/shop/setting/config/${path}`);
const SAVE = (path: string, data: Record<string, unknown>) =>
    postBody(`/shop/setting/config/${path}`, data);

// 全局设置
export const getGlobalSettings = () => GET<GlobalConfigValues>('globalSettings');
export const saveGlobalSettings = (data: Record<string, unknown>) => SAVE('saveGlobal', data);

// 登录设置
export const getLoginSettings = () => GET<LoginConfigValues>('loginSettings');
export const saveLoginSettings = (data: Record<string, unknown>) => SAVE('saveLogin', data);

// 支付设置：基础设置
export const getBasicPaySettings = () => GET<BasicPayValues>('basicPaySettings');
export const saveBasicPaySettings = (data: Record<string, unknown>) => SAVE('saveBasicPay', data);

// 支付设置：微信支付
export const getWechatPaySettings = () => GET<WechatPayValues>('wechatPaySettings');
export const saveWechatPaySettings = (data: Record<string, unknown>) => SAVE('saveWechatPay', data);
/** 原版 createPlatformCertificate：生成 / 更新平台证书 */
export const createPlatformCertificate = () => postBody('/shop/setting/config/createPlatformCertificate');
/** 原版 uploadFile：type 1=API证书 2=API证书密钥 3=微信支付公钥文件 */
export const uploadPayCertificate = (type: number, file: File) => {
    const formData = new FormData();
    formData.append('file', file);
    return postBody(`/shop/setting/config/uploadFile?type=${type}`, formData);
};

// 支付设置：支付宝
export const getAliPaySettings = () => GET<AliPayValues>('aliPaySettings');
export const saveAliPaySettings = (data: Record<string, unknown>) => SAVE('saveAliPay', data);

// 支付设置：YaBandPay
export const getYabanPaySettings = () => GET<YabanPayValues>('yaBandPaySettings');
export const saveYabanPaySettings = (data: Record<string, unknown>) => SAVE('saveYaBandPay', data);

// 支付设置：线下支付
export const getOfflinePaySettings = () => GET<OfflinePayValues>('offlinePaySettings');
export const saveOfflinePaySettings = (data: Record<string, unknown>) => SAVE('saveOfflinePay', data);

// 支付设置：PayPal
export const getPayPalSettings = () => GET<PayPalValues>('payPalSettings');
export const savePayPalSettings = (data: Record<string, unknown>) => SAVE('savePayPal', data);

// 支付设置：云支付
export const getYunPaySettings = () => GET<YunPayValues>('yunPaySettings');
export const saveYunPaySettings = (data: Record<string, unknown>) => SAVE('saveYunPay', data);
