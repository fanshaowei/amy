import {fetchData, fetchPage, joinIds, postBody, postQuery} from './common';
import type {PageResult} from './common';

/** 资金总览（对齐 Tigshop AccountPanelFilterState） */
export interface AccountPanelData {
    voucherAmount: number;
    toCashAmount: number;
    balance: number;
    frozenMoney: number;
    surplus: number;
    usePoints: number;
}

export const getAccountPanel = (params?: Record<string, unknown>) =>
    fetchData<AccountPanelData>('/shop/finance/accountPanel/list', params);

/** 提现账号信息 */
export interface WithdrawAccountData {
    accountType?: number;
    accountName?: string;
    accountNo?: string;
    identity?: string;
    bankName?: string;
}

/** 提现申请记录（对齐 Tigshop UserWithdrawApplyFilterState） */
export interface UserWithdrawApplyRecord {
    id: number;
    userId: number;
    amount: number;
    addTime: number;
    finishedTime: number;
    postscript: string;
    status: number;
    statusType?: string;
    username?: string;
    user?: {userId?: number; username?: string; nickname?: string; mobile?: string};
    accountData?: WithdrawAccountData;
}

export interface UserWithdrawApplyForm {
    id?: number;
    userId?: number;
    amount?: number;
    postscript?: string;
    status?: number;
    accountData?: WithdrawAccountData;
}

export const listUserWithdrawApply = (params?: Record<string, unknown>): Promise<PageResult<UserWithdrawApplyRecord>> =>
    fetchPage<UserWithdrawApplyRecord>('/shop/finance/userWithdrawApply/list', params);

export const getUserWithdrawApply = (id: number) =>
    fetchData<UserWithdrawApplyRecord>('/shop/finance/userWithdrawApply/detail', {id});

export const createUserWithdrawApply = (data: UserWithdrawApplyForm) =>
    postBody<boolean>('/shop/finance/userWithdrawApply/create', data);

export const updateUserWithdrawApply = (data: UserWithdrawApplyForm) =>
    postBody<boolean>('/shop/finance/userWithdrawApply/update', data);

export const deleteUserWithdrawApply = (id: number) =>
    postQuery<boolean>('/shop/finance/userWithdrawApply/del', {id});

export const batchDeleteUserWithdrawApply = (ids: ReadonlyArray<string | number>) =>
    postQuery<boolean>('/shop/finance/userWithdrawApply/batch', {type: 'del', ids: joinIds(ids)});

/** 充值申请记录（对齐 Tigshop UserRechargeOrderFilterState） */
export interface UserRechargeOrderRecord {
    orderId: number;
    userId: number;
    amount: number;
    discountMoney: number;
    addTime: number;
    paidTime: number;
    postscript: string;
    status: number;
    statusType?: string;
    user?: {userId?: number; username?: string; nickname?: string; mobile?: string};
}

export interface UserRechargeOrderForm {
    id?: number;
    userId?: number;
    amount?: number;
    postscript?: string;
    status?: number;
}

export const listUserRechargeOrder = (params?: Record<string, unknown>): Promise<PageResult<UserRechargeOrderRecord>> =>
    fetchPage<UserRechargeOrderRecord>('/shop/finance/userRechargeOrder/list', params);

export const getUserRechargeOrder = (id: number) =>
    fetchData<UserRechargeOrderRecord>('/shop/finance/userRechargeOrder/detail', {id});

export const createUserRechargeOrder = (data: UserRechargeOrderForm) =>
    postBody<boolean>('/shop/finance/userRechargeOrder/create', data);

export const updateUserRechargeOrder = (data: UserRechargeOrderForm) =>
    postBody<boolean>('/shop/finance/userRechargeOrder/update', data);

export const deleteUserRechargeOrder = (id: number) =>
    postQuery<boolean>('/shop/finance/userRechargeOrder/del', {id});

export const batchDeleteUserRechargeOrder = (ids: ReadonlyArray<string | number>) =>
    postQuery<boolean>('/shop/finance/userRechargeOrder/batch', {type: 'del', ids: joinIds(ids)});
