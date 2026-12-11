import {request} from '@umijs/max';
import type {RuoYiResponse} from '@/types/api';
import {resolveFileSrc} from '@/utils/fileUrl';

/**
 * 通用文件上传（走网关文件服务 /file/upload）
 *
 * 返回值里的 url 已由 resolveFileSrc 转成可直接预览的地址；
 * 提交给业务接口前记得用 toStoredKey 还原成资源 key（库里只存 key）。
 */
export interface UploadResult {
    name: string;
    url: string;
}

export const uploadFile = async (file: File) => {
    const formData = new FormData();
    formData.append('file', file);
    const res = await request<RuoYiResponse<UploadResult>>('/file/upload', {
        method: 'POST',
        data: formData,
    });
    if (!res?.data) return res;
    return {...res, data: {...res.data, url: resolveFileSrc(res.data.url)}};
};
