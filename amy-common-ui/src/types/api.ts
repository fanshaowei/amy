import type {ReactNode} from 'react';

export interface RuoYiResponse<T = unknown> {
    code: number;
    msg: string;
    data: T;
}

export interface RuoYiTableResponse<T> extends Omit<RuoYiResponse<T[]>, 'data'> {
    rows: T[];
    total: number;
}

/**
 * 业务模块列表响应（Controller 返回 R<TableDataInfo> 的场景）。
 * 相比系统模块直接返回 TableDataInfo（rows/total 平铺），这里多一层 data 包装。
 * 新业务模块若采用相同返回结构，可直接复用本类型。
 */
export interface WrappedTableResponse<T> {
    code: number;
    msg: string;
    data: {
        rows: T[];
        total: number;
    };
}

export interface LoginParams {
    username: string;
    password: string;
    code?: string;
    uuid?: string;
}

export interface LoginResult {
    access_token: string;
    expires_in: number;
}

export interface CaptchaResult {
    captchaEnabled?: boolean;
    img?: string;
    uuid?: string;
}

export interface CurrentUser {
    userId: number;
    userName: string;
    nickName: string;
    avatar?: string;
    dept?: { deptName?: string };
}

export interface UserInfoResult {
    code: number;
    msg: string;
    user: CurrentUser;
    roles: string[];
    permissions: string[];
    pwdChrtype?: string;
    isDefaultModifyPwd?: boolean;
    isPasswordExpired?: boolean;
}

export interface BackendRouteMeta {
    title?: string;
    icon?: string;
    noCache?: boolean;
    link?: string;
}

export interface BackendRoute {
    name?: string;
    path: string;
    hidden?: boolean;
    redirect?: string;
    component?: string;
    /** icon 可以是字符串（后端图标名 / ruoyi 旧 svg 名）或 React 组件。pro-layout 渲染时两者都支持。 */
    icon?: ReactNode;
    alwaysShow?: boolean;
    meta?: BackendRouteMeta;
    children?: BackendRoute[];
}
