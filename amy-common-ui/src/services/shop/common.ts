import {request} from '@umijs/max';
import dayjs from 'dayjs';
import type {RuoYiResponse, WrappedTableResponse} from '@/types/api';

/** 商城后台统一列表结果（Controller 返回 R<TableDataInfo>，rows/total 在 data 下） */
export interface PageResult<T> {
    rows: T[];
    total: number;
}

export interface SelectOption<T = number> {
    label: string;
    value: T;
}

/** GET 分页列表 */
export async function fetchPage<T>(url: string, params?: Record<string, unknown>): Promise<PageResult<T>> {
    const res = await request<WrappedTableResponse<T>>(url, {params});
    const data = res?.data;
    return {rows: data?.rows ?? [], total: data?.total ?? 0};
}

/** GET 详情 / 单值 */
export async function fetchData<T>(url: string, params?: Record<string, unknown>): Promise<T> {
    const res = await request<RuoYiResponse<T>>(url, {params});
    return res.data;
}

/**
 * 商城后台多数写接口用 @RequestParam 收参（非 JSON body），
 * 统一走 POST + query string；POST 请求同样会被 axios 放入 URL 查询串，Spring 的 @RequestParam 可直接绑定。
 */
export async function postQuery<T = boolean>(url: string, params?: object): Promise<T> {
    const res = await request<RuoYiResponse<T>>(url, {method: 'POST', params});
    return res.data;
}

/** POST + @RequestBody（JSON 请求体） */
export async function postBody<T = boolean>(url: string, data?: unknown): Promise<T> {
    const res = await request<RuoYiResponse<T>>(url, {method: 'POST', data});
    return res.data;
}

/** 批量接口的 ids 列表：Spring @RequestParam List<Integer> 可直接由逗号分隔串转换 */
export const joinIds = (ids: ReadonlyArray<string | number | bigint>) => ids.map((id) => String(id)).join(',');

/** 后端时间字段为 Unix 秒（Integer），统一格式化为 yyyy-MM-dd HH:mm:ss */
export const formatUnixTime = (value?: number | null) =>
    value ? dayjs.unix(value).format('YYYY-MM-DD HH:mm:ss') : '-';

/** antd ProTable valueEnum 映射 */
export function toValueEnum<T extends string | number>(options: SelectOption<T>[]) {
    return Object.fromEntries(options.map((item) => [String(item.value), {text: item.label}]));
}

export const STATUS_OPTIONS: SelectOption[] = [
    {label: '正常', value: 1},
    {label: '停用', value: 0},
];

export const YES_NO_OPTIONS: SelectOption[] = [
    {label: '是', value: 1},
    {label: '否', value: 0},
];
