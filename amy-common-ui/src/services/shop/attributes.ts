import {fetchData, fetchPage, joinIds, postBody, postQuery} from './common';
import type {PageResult} from './common';

/** 商品属性模板 */
export interface AttrTplRecord {
    tplId?: number;
    tplName: string;
    /** [JSON] 模板属性数据 */
    tplData?: string;
    shopId?: number;
}

/** 属性模板列表查询参数（不传 pageSize 时后端返回全量，供商品编辑页下拉使用） */
export type AttrTplListParams = {
    keyword?: string;
    pageNum?: number;
    pageSize?: number;
    /** 排序字段：tplName / tplId */
    sortField?: string;
    sortOrder?: 'asc' | 'desc';
};

export async function listAttrTpls(params?: AttrTplListParams): Promise<PageResult<AttrTplRecord>> {
    return fetchPage<AttrTplRecord>('/shop/productAttributesTpl/list', params);
}

export const getAttrTpl = (id: number) =>
    fetchData<AttrTplRecord | null>('/shop/productAttributesTpl/detail', {id});

export const createAttrTpl = (data: AttrTplRecord) => postBody('/shop/productAttributesTpl/create', data);

export const updateAttrTpl = (data: AttrTplRecord) => postBody('/shop/productAttributesTpl/update', data);

export const updateAttrTplField = (id: number, field: string, val: string) =>
    postQuery('/shop/productAttributesTpl/updateField', {id, field, val});

/** 属性模板 tplData 结构化后的单条属性 */
export interface AttrTplItem {
    attrName: string;
    attrValue?: string;
}

/** 属性模板 tplData 结构化结果：属性 / 规格 / 附加规格 */
export interface AttrTplParsed {
    normal: AttrTplItem[];
    spe: AttrTplItem[];
    extra: AttrTplItem[];
}

const TPL_GROUPS = ['normal', 'spe', 'extra'] as const;

const pickField = (row: Record<string, unknown>, camel: string, snake: string): string => {
    const v = row[camel] ?? row[snake];
    return typeof v === 'string' ? v : v == null ? '' : String(v);
};

/** 解析 tplData（兼容 attrName/attr_name，兼容纯字符串数组与旧版平铺数组） */
export function parseAttrTplData(raw?: string | null): AttrTplParsed {
    const result: AttrTplParsed = {normal: [], spe: [], extra: []};
    if (!raw) return result;
    let parsed: unknown;
    try {
        parsed = typeof raw === 'string' ? JSON.parse(raw) : raw;
    } catch {
        return result;
    }
    const toItems = (list: unknown): AttrTplItem[] => {
        if (!Array.isArray(list)) return [];
        return list
            .map((item): AttrTplItem | null => {
                if (typeof item === 'string') return item.trim() ? {attrName: item.trim()} : null;
                if (!item || typeof item !== 'object') return null;
                const row = item as Record<string, unknown>;
                const attrName = pickField(row, 'attrName', 'attr_name') || pickField(row, 'name', 'name');
                if (!attrName) return null;
                const attrValue = pickField(row, 'attrValue', 'attr_value');
                return {attrName, ...(attrValue ? {attrValue} : {})};
            })
            .filter((item): item is AttrTplItem => !!item);
    };
    if (Array.isArray(parsed)) {
        result.normal = toItems(parsed);
        return result;
    }
    if (parsed && typeof parsed === 'object') {
        const obj = parsed as Record<string, unknown>;
        TPL_GROUPS.forEach((group) => {
            result[group] = toItems(obj[group]);
        });
    }
    return result;
}

/** 生成属性模板列表「属性名称列表」展示文本（属性、规格、附加规格按顺序拼接） */
export function getAttrTplNames(parsed: AttrTplParsed): string[] {
    return TPL_GROUPS.flatMap((group) => parsed[group].map((item) => item.attrName)).filter(Boolean);
}

/** 序列化回 tplData JSON（沿用库内 attr_name/attr_value 键名） */
export function serializeAttrTplData(data: Partial<AttrTplParsed>): string {
    const payload: Record<string, Array<{attr_name: string; attr_value: string}>> = {};
    TPL_GROUPS.forEach((group) => {
        const list = (data[group] ?? [])
            .map((item) => {
                const name = String(item?.attrName ?? '').trim();
                if (!name) return null;
                const value = String(item?.attrValue ?? '').trim() || name;
                return {attr_name: name, attr_value: value};
            })
            .filter((item): item is {attr_name: string; attr_value: string} => !!item);
        if (list.length) payload[group] = list;
    });
    return JSON.stringify(payload);
}

export const deleteAttrTpl = (id: number) => postQuery('/shop/productAttributesTpl/del', {id});

export const batchDeleteAttrTpls = (ids: ReadonlyArray<string | number | bigint>) =>
    postQuery('/shop/productAttributesTpl/batch', {ids: joinIds(ids)});
