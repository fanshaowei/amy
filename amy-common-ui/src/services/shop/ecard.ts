import {request} from '@umijs/max';
import type {RuoYiResponse} from '@/types/api';
import {fetchData, fetchPage, joinIds, postBody, postQuery} from './common';
import type {PageResult} from './common';

/** 电子卡券分组 isUse：0不使用 1使用 */
export interface ECardGroupRecord {
    groupId?: number;
    groupName: string;
    shopId?: number;
    remark?: string;
    isUse?: number;
    addTime?: number;
    upTime?: number;
}

export async function listECardGroups(params?: Record<string, unknown>): Promise<PageResult<ECardGroupRecord>> {
    return fetchPage<ECardGroupRecord>('/shop/eCardGroup/list', params);
}

export const getECardGroup = (id: number) =>
    fetchData<ECardGroupRecord | null>('/shop/eCardGroup/detail', {id});

export const createECardGroup = (data: ECardGroupRecord) => postBody('/shop/eCardGroup/create', data);

export const updateECardGroup = (data: ECardGroupRecord) => postBody('/shop/eCardGroup/update', data);

export const updateECardGroupField = (id: number, field: string, val: string) =>
    postQuery('/shop/eCardGroup/updateField', {id, field, val});

export const deleteECardGroup = (id: number) => postQuery('/shop/eCardGroup/del', {id});

export const batchDeleteECardGroups = (ids: ReadonlyArray<string | number | bigint>) =>
    postQuery('/shop/eCardGroup/batch', {ids: joinIds(ids)});

/** 启用中的卡券分组下拉（不分页） */
export const listECardGroupOptions = () =>
    fetchData<ECardGroupRecord[]>('/shop/eCardGroup/cardList');

export interface ECardImportResult {
    total: number;
    success: number;
    failed: number;
    errors: string[];
}

/** 批量导入卡密：xlsx / xls / csv / txt，第一列卡号、第二列卡密 */
export async function importECards(groupId: number, file: File): Promise<RuoYiResponse<ECardImportResult>> {
    const formData = new FormData();
    formData.append('groupId', String(groupId));
    formData.append('file', file);
    return request<RuoYiResponse<ECardImportResult>>('/shop/eCardGroup/import', {
        method: 'POST',
        data: formData,
    });
}

/** 电子卡券 isUse：0未使用 1已使用 */
export interface ECardRecord {
    cardId?: number;
    groupId?: number;
    cardNumber: string;
    cardPwd?: string;
    /** 0未使用 1已使用 */
    isUse?: number;
    orderId?: number;
    orderItemId?: number;
    addTime?: number;
    upTime?: number;
}

export async function listECards(params?: Record<string, unknown>): Promise<PageResult<ECardRecord>> {
    return fetchPage<ECardRecord>('/shop/eCard/list', params);
}

export const getECard = (id: number) => fetchData<ECardRecord | null>('/shop/eCard/detail', {id});

export const createECard = (data: ECardRecord) => postBody('/shop/eCard/create', data);

export const updateECard = (data: ECardRecord) => postBody('/shop/eCard/update', data);

export const updateECardField = (id: number, field: string, val: string) =>
    postQuery('/shop/eCard/updateField', {id, field, val});

export const deleteECard = (id: number) => postQuery('/shop/eCard/del', {id});

export const batchDeleteECards = (ids: ReadonlyArray<string | number | bigint>) =>
    postQuery('/shop/eCard/batch', {ids: joinIds(ids)});
