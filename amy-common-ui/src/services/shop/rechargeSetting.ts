import {fetchData, fetchPage, joinIds, postBody, postQuery} from './common';
import type {PageResult} from './common';

/** 余额充值列表记录（对齐 Tigshop RechargeSettingFilterState） */
export interface RechargeSettingRecord {
    rechargeId: number;
    money?: number;
    discountMoney?: number;
    isShow?: number;
    sortOrder?: number;
}

/** 余额充值表单（对齐 Tigshop RechargeSettingFormState） */
export interface RechargeSettingForm {
    rechargeId?: number;
    money?: number | string;
    discountMoney?: number | string;
    isShow?: number;
    sortOrder?: number;
}

export const listRechargeSettings = (params?: Record<string, unknown>): Promise<PageResult<RechargeSettingRecord>> =>
    fetchPage<RechargeSettingRecord>('/shop/rechargeSetting/list', params);

export const getRechargeSetting = (id: number) =>
    fetchData<RechargeSettingForm>('/shop/rechargeSetting/detail', {id});

export const createRechargeSetting = (data: RechargeSettingForm) =>
    postBody<boolean>('/shop/rechargeSetting/create', data);

/** 原版 updateRechargeSetting 把 id 与表单一起放在 body */
export const updateRechargeSetting = (data: RechargeSettingForm) =>
    postBody<boolean>('/shop/rechargeSetting/update', data);

/** 原版 updateRechargeSettingFiled：下划线字段名 + val */
export const updateRechargeSettingField = (id: number, field: string, val: string | number) =>
    postQuery<boolean>('/shop/rechargeSetting/updateField', {id, field, val: String(val)});

export const deleteRechargeSetting = (id: number) =>
    postQuery<boolean>('/shop/rechargeSetting/del', {id});

/** 原版 batchSubmit：type=del */
export const batchRechargeSetting = (ids: ReadonlyArray<string | number | bigint>, type = 'del') =>
    postQuery<boolean>('/shop/rechargeSetting/batch', {ids: joinIds(ids), type});
