import {resolveFileSrc, toStoredKey} from '@/utils/fileUrl';
import {fetchData, fetchPage, joinIds, postBody, postQuery} from './common';
import type {PageResult} from './common';

/** 管理员回复 */
export interface CommentReplyRecord {
    commentId?: number;
    userId?: number;
    username?: string;
    content?: string;
    addTime?: number;
    parentId?: number;
}

/** 晒单图片（展示地址） */
export interface CommentShowPic {
    picThumb?: string;
    picUrl?: string;
}

/** 商品评价（列表/详情统一结构：tags 与 showPics 已解析为数组，图片地址已解析） */
export interface CommentRecord {
    commentId?: number;
    userId?: number;
    username?: string;
    /** 会员头像（展示地址） */
    avatar?: string;
    productId?: number;
    productName?: string;
    /** 关联商品缩略图（展示地址） */
    picThumb?: string;
    productSn?: string;
    orderId?: number;
    orderItemId?: number;
    commentRank?: number;
    content?: string;
    addTime?: number;
    status?: number;
    parentId?: number;
    /** 标签数组 */
    tags?: string[];
    /** 晒单图片数组（展示地址） */
    showPics?: CommentShowPic[];
    isRecommend?: number;
    isTop?: number;
    isShowed?: number;
    sortOrder?: number;
    shopId?: number;
    reply?: CommentReplyRecord | null;
}

interface RawCommentRecord extends Omit<CommentRecord, 'tags' | 'showPics'> {
    commentTag?: string | string[] | null;
    showPics?: string | CommentShowPic[] | null;
}

const parseTags = (raw: unknown): string[] => {
    if (Array.isArray(raw)) return raw.map((item) => String(item)).filter(Boolean);
    if (typeof raw === 'string' && raw.trim()) {
        try {
            const parsed = JSON.parse(raw);
            return Array.isArray(parsed) ? parsed.map((item) => String(item)).filter(Boolean) : [];
        } catch {
            return [];
        }
    }
    return [];
};

const parseShowPics = (raw: unknown): CommentShowPic[] => {
    let list: unknown = raw;
    if (typeof raw === 'string') {
        if (!raw.trim()) return [];
        try {
            list = JSON.parse(raw);
        } catch {
            return [];
        }
    }
    if (!Array.isArray(list)) return [];
    return list
        .filter((item): item is Record<string, unknown> => Boolean(item) && typeof item === 'object')
        .map((item) => {
            const thumbKey = String(item.picThumb ?? item.pic_thumb ?? item.picUrl ?? item.pic_url ?? '');
            const urlKey = String(item.picUrl ?? item.pic_url ?? item.picThumb ?? item.pic_thumb ?? '');
            return {
                picThumb: resolveFileSrc(thumbKey),
                picUrl: resolveFileSrc(urlKey),
            };
        })
        .filter((item) => Boolean(item.picThumb || item.picUrl));
};

const normalize = (row: RawCommentRecord): CommentRecord => ({
    ...row,
    avatar: row.avatar ? resolveFileSrc(row.avatar) : '',
    picThumb: row.picThumb ? resolveFileSrc(row.picThumb) : '',
    tags: parseTags(row.commentTag),
    showPics: parseShowPics(row.showPics),
});

const toPayload = (data: CommentRecord) => ({
    commentId: data.commentId,
    productId: data.productId ?? 0,
    username: data.username ?? '',
    avatar: toStoredKey(data.avatar),
    commentRank: data.commentRank ?? 5,
    commentTag: JSON.stringify(data.tags ?? []),
    content: data.content ?? '',
    addTime: data.addTime,
    showPics: JSON.stringify((data.showPics ?? []).map((pic) => ({
        pic_thumb: toStoredKey(pic.picThumb || pic.picUrl),
        pic_url: toStoredKey(pic.picUrl || pic.picThumb),
    }))),
    sortOrder: data.sortOrder ?? 50,
    isRecommend: data.isRecommend ?? 0,
    isTop: data.isTop ?? 0,
});

export async function listComments(params?: Record<string, unknown>): Promise<PageResult<CommentRecord>> {
    const page = await fetchPage<RawCommentRecord>('/shop/comment/list', params);
    return {...page, rows: page.rows.map(normalize)};
}

export async function getComment(id: number): Promise<CommentRecord | null> {
    const row = await fetchData<RawCommentRecord | null>('/shop/comment/detail', {id});
    return row ? normalize(row) : null;
}

export const createComment = (data: CommentRecord) => postBody('/shop/comment/create', toPayload(data));

export const updateComment = (data: CommentRecord) => postBody('/shop/comment/update', toPayload(data));

export const updateCommentField = (id: number, field: string, val: string) =>
    postQuery('/shop/comment/updateField', {id, field, val});

export const deleteComment = (id: number) => postQuery('/shop/comment/del', {id});

export const batchDeleteComments = (ids: ReadonlyArray<string | number | bigint>) =>
    postQuery('/shop/comment/batch', {ids: joinIds(ids)});

/** 管理员回复评论：content 为回复内容，重复回复会覆盖原回复 */
export const replyComment = (commentId: number, content: string) =>
    postBody('/shop/comment/replyComment', {commentId, content});
