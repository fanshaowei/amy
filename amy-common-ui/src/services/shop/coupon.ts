import {fetchData, fetchPage, joinIds, postBody, postQuery} from './common';
import type {PageResult} from './common';

/** 优惠券列表记录（对齐 Tigshop CouponFilterState + Coupon model append） */
export interface CouponRecord {
    couponId?: number;
    couponName?: string;
    couponType?: number;
    isNewUser?: number;
    limitUserRank?: number[];
    couponMoney?: number;
    couponDiscount?: number;
    minOrderAmount?: number;
    maxOrderAmount?: number;
    couponUnit?: number;
    reduceType?: number;
    sendRange?: number;
    sendRangeData?: number[];
    sendType?: number;
    useStartDate?: string;
    useEndDate?: string;
    delayDay?: number;
    useDay?: number;
    sendNum?: number;
    limitNum?: number;
    isShow?: number;
    isGlobal?: number;
    enabledClickGet?: number;
    shopId?: number;
    addTime?: string;
    /** 原版 Coupon::list 计算的活动时间文本：长期有效 / start 至 end */
    timeText?: string;
    promotionDesc?: string;
}

/** 优惠券表单（对齐 Tigshop CouponFormState） */
export interface CouponForm {
    couponId?: number;
    couponName?: string;
    couponDesc?: string;
    couponMoney?: number;
    couponDiscount?: number;
    /** 1 满减券，2 折扣券 */
    couponType?: number;
    /** 0 全部商品，3 指定商品，4 不包含指定商品 */
    sendRange?: number;
    sendRangeData?: number[];
    minOrderAmount?: number;
    maxOrderAmount?: number;
    /** 0 领券后 N 天，1 固定时间范围 */
    sendType?: number;
    useStartDate?: string;
    useEndDate?: string;
    delayDay?: number;
    useDay?: number;
    sendNum?: number;
    limitNum?: number;
    reduceType?: number;
    couponUnit?: number;
    isShow?: number;
    isGlobal?: number;
    /** 0 无限制，1 新人专享，2 会员专享 */
    isNewUser?: number;
    enabledClickGet?: number;
    limitUserRank?: number[];
    shopId?: number;
}

/** 原版 config 接口返回的会员等级 */
export interface CouponRank {
    rankId: number;
    rankName: string;
}

export async function listCoupons(params?: Record<string, unknown>): Promise<PageResult<CouponRecord>> {
    return fetchPage<CouponRecord>('/shop/coupon/list', params);
}

export const getCouponConfig = () => fetchData<CouponRank[]>('/shop/coupon/config');

export const getCoupon = (id: number) => fetchData<CouponForm>('/shop/coupon/detail', {id});

export const createCoupon = (data: CouponForm) => postBody<boolean>('/shop/coupon/create', data);

export const updateCoupon = (data: CouponForm) => postBody<boolean>('/shop/coupon/update', data);

/** 原版 updateCouponFiled：下划线字段名 + val */
export const updateCouponField = (id: number, field: string, val: string | number) =>
    postQuery<boolean>('/shop/coupon/updateField', {id, field, val: String(val)});

export const deleteCoupon = (id: number) => postQuery<boolean>('/shop/coupon/del', {id});

/** 原版 batchSubmit：type=del */
export const batchCoupon = (ids: ReadonlyArray<string | number | bigint>, type = 'del') =>
    postQuery<boolean>('/shop/coupon/batch', {ids: joinIds(ids), type});
