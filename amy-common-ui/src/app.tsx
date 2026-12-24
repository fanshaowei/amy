import type {RunTimeLayoutConfig, RequestConfig} from '@umijs/max';
import {history} from '@umijs/max';
import {message as antdMessage} from 'antd';
import React from 'react';
import AvatarDropdown from '@/components/RightContent/AvatarDropdown';
import {SystemThemeProvider, DEFAULT_SYSTEM_STYLE, fetchSystemStyle, getSystemStyle, setSystemStyleExternal} from '@/theme/SystemStyle';
import type {SystemStyle} from '@/theme/SystemStyle';
import {renderIcon} from '@/components/IconSelect';
import type {BackendRoute, CurrentUser} from '@/types/api';
import {getRouters, getUserInfo} from '@/services/auth';
import {clearSession, getToken} from '@/utils/auth';
// 品牌标识：通用底座默认徽记，接入新业务时替换 src/assets/images/logo.png 即可
import logoUrl from '@/assets/images/logo.png';

export interface AmyInitialState {
    currentUser?: CurrentUser;
    roles: string[];
    permissions: string[];
    routes: BackendRoute[];
    /** 系统整体样式（主题色 / 链接色 / 圆角 / 组件尺寸），登录态就绪后携带 */
    systemStyle?: SystemStyle;
}

export async function getInitialState(): Promise<AmyInitialState> {
    if (!getToken()) {
        // 登录页也要还原系统主题：/system/config/public/style 已加入网关白名单，
        // 无需 token 即可只读获取。接口不可用时 fetchSystemStyle 内部会回退默认值并吞掉异常，
        // 不会阻断登录页加载。
        const style = await fetchSystemStyle();
        setSystemStyleExternal(style);
        return {roles: [], permissions: [], routes: [], systemStyle: style};
    }

    try {
        const [userInfoResult, routeResult, styleResult] = await Promise.all([
            getUserInfo(),
            getRouters(),
            fetchSystemStyle(),
        ]);
        const routes = routeResult.data;
        // 登录态就绪（含刷新页面）即把样式写入外部 store，驱动全局主题还原，
        // 避免「保存后能看到、重新登录又回到默认」的问题。
        setSystemStyleExternal(styleResult);
        return {
            currentUser: userInfoResult.user,
            roles: userInfoResult.roles || [],
            permissions: userInfoResult.permissions || [],
            routes: routes || [],
            systemStyle: styleResult,
        };
    } catch {
        clearSession();
        return {roles: [], permissions: [], routes: [], systemStyle: DEFAULT_SYSTEM_STYLE};
    }
}

// axios 0.x 默认会把嵌套对象 JSON.stringify（如 params=%7B"beginTime":...%7D），
// RuoYi 后端要求的是 params[beginTime]=...&params[endTime]=...（绑定到 BaseEntity.params），
// 因此这里自定义序列化：嵌套对象展开为 bracket 记法。
function serializeParams(params: Record<string, unknown>): string {
    const parts: string[] = [];
    const append = (key: string, value: unknown) => {
        parts.push(`${encodeURIComponent(key)}=${encodeURIComponent(String(value))}`);
    };
    Object.entries(params).forEach(([key, value]) => {
        if (value === null || value === undefined) return;
        if (Array.isArray(value)) {
            value.forEach((item) => append(`${key}[]`, item));
        } else if (value instanceof Date) {
            append(key, value.toISOString());
        } else if (typeof value === 'object') {
            Object.entries(value as Record<string, unknown>).forEach(([subKey, subValue]) => {
                if (subValue === null || subValue === undefined) return;
                append(`${key}[${subKey}]`, subValue);
            });
        } else {
            append(key, value);
        }
    });
    return parts.join('&');
}

/**
 * 从请求错误对象里提取后端返回的业务消息。
 *
 * 后端 GlobalExceptionHandler 把 ServiceException 映射成 HTTP 600(BUSINESS_ERROR)，
 * axios 会直接 reject 且绕过响应拦截器：error.message 只是英文
 * "Request failed with status code 600"，真正的中文提示在 response.data.msg。
 * 响应体可能是对象，也可能是未被解析的 JSON 字符串，这里都兼容。
 */
function extractBackendMessage(error: unknown): string | undefined {
    const e = error as { response?: { data?: unknown }; data?: unknown } | null;
    for (const raw of [e?.response?.data, e?.data]) {
        if (!raw) continue;
        let body: unknown = raw;
        if (typeof raw === 'string') {
            try {
                body = JSON.parse(raw);
            } catch {
                continue;
            }
        }
        if (body && typeof body === 'object') {
            const msg = (body as { msg?: unknown; message?: unknown }).msg
                ?? (body as { message?: unknown }).message;
            if (typeof msg === 'string' && msg.trim()) return msg;
        }
    }
    return undefined;
}

/**
 * 登录态失效：收到第一个过期响应就提示一次并立即跳回登录页。
 *
 * 网关 AuthFilter 调用 webFluxResponseWriter(res, msg, HttpStatus.UNAUTHORIZED)，
 * 命中的是「(response, value, int code)」重载：HTTP 状态仍是 200，401 写在响应体
 * R.fail(401, msg) 里。因此 responseInterceptors 里判断 response.status === 401
 * 的分支永远走不到；停留在页面上时一次操作会并发发出多个请求，旧逻辑每个响应
 * 都走「code !== 200」各弹一次 message.error，屏幕上就叠出一串「登录状态已过期」，
 * 且既不清 token 也不跳登录页。
 *
 * expiredToken 记录触发过期的那个 token：同一轮的并发 401 全部静默；
 * 重新登录后 token 换发，自动复位，下次过期仍能正常处理。
 */
let expiredToken: string | null = null;
const SESSION_EXPIRED_MESSAGE_KEY = 'session-expired';

/**
 * @returns true 表示已按「会话过期」处理（调用方应静默 reject）；
 *          false 表示不属于会话过期（登录页 / 未登录），按普通业务错误处理。
 */
function handleSessionExpired(msg?: string): boolean {
    const token = getToken();
    if (expiredToken !== null) {
        if (token && token !== expiredToken) {
            // 期间已重新登录（换发新 token），复位以便下次过期继续生效
            expiredToken = null;
        } else {
            // 本轮已处理过：清 session 后返回的并发请求 / 旧请求，全部静默
            return true;
        }
    }
    // 未登录（如登录页的公开接口报错）或已在登录页：不跳转，按普通错误提示
    if (!token || history.location.pathname === '/login') return false;

    expiredToken = token;
    clearSession();
    // 固定 key 兜底去重：即使并发响应漏过上面的判断，也只会显示一个提示
    antdMessage.error({
        content: msg || '登录状态已过期，请重新登录',
        key: SESSION_EXPIRED_MESSAGE_KEY,
        duration: 3,
    });
    const current = `${history.location.pathname}${history.location.search}`;
    history.push(`/login?redirect=${encodeURIComponent(current)}`);
    return true;
}

export const request: RequestConfig = {
    baseURL: API_BASE_URL,
    timeout: 10000,
    paramsSerializer: serializeParams,
    requestInterceptors: [
        (url, options) => {
            const token = getToken();
            const requiresToken = options.headers?.isToken !== 'false';
            const headers = {...options.headers};
            delete headers.isToken;
            delete headers.repeatSubmit;
            if (token && requiresToken) headers.Authorization = `Bearer ${token}`;
            return {url, options: {...options, headers}};
        }
    ],
    responseInterceptors: [
        async (response) => {
            const body = response.data as { code?: number; msg?: string } | undefined;
            // 登录态失效：网关返回 HTTP 200 + {code:401,msg:'登录状态已过期'}（兼容真 HTTP 401）。
            // 首个 401 弹一次提示并立即跳登录页，同一次操作里并发的其余 401 静默拒绝，
            // 避免一串重复 toast 堆在页面上、也不让页面继续停留在已失效的后台。
            if (response.status === 401 || body?.code === 401) {
                if (handleSessionExpired(body?.msg)) {
                    const error = new Error(body?.msg || '登录状态已过期');
                    // 标记已处理：errorHandler 不再提示、不再打日志
                    (error as Error & { sessionExpired?: boolean }).sessionExpired = true;
                    return Promise.reject(error);
                }
            }
            // RuoYi 业务错误：code 非 200（如 601 菜单已分配不允许删除、500 通用失败等）。
            // umi-request 默认只对 data.success === false 触发 errorThrower，
            // RuoYi 后端无该字段，所以这里手动拦截并提示错误 + reject。
            if (body && typeof body === 'object' && typeof body.code === 'number' && body.code !== 200 && body.code !== 0) {
                const errorMsg = body.msg || '请求失败';
                antdMessage.error(errorMsg);
                return Promise.reject(new Error(errorMsg));
            }
            return response;
        }
    ],
    errorConfig: {
        errorThrower: (response) => {
            const body = response as { code?: number; msg?: string };
            if (body.code && body.code !== 200) {
                const error = new Error(body.msg || '请求失败');
                error.name = 'RuoYiBusinessError';
                throw error;
            }
        },
        errorHandler: (error) => {
            // 响应拦截器已按「会话过期」处理过（提示一次 + 跳转），不再重复提示或打日志
            if ((error as Error & { sessionExpired?: boolean }).sessionExpired) throw error;

            // 真 HTTP 401 会被 axios 直接 reject、绕过响应拦截器，这里兜底走同一套过期处理
            const status = (error as { response?: { status?: number } })?.response?.status;
            if (status === 401) {
                const expiredMsg = extractBackendMessage(error);
                if (handleSessionExpired(expiredMsg)) {
                    (error as Error & { backendNotified?: boolean }).backendNotified = true;
                    throw error;
                }
            }

            // 业务异常：后端以 HTTP 600(BUSINESS_ERROR) 返回 {code,msg}，axios 视为请求失败、
            // 绕过响应拦截器。这里补提示，并把中文 msg 写回 error.message，
            // 否则调用方 catch 里只会看到 "Request failed with status code 600"。
            const backendMsg = extractBackendMessage(error);
            if (backendMsg) {
                (error as Error).message = backendMsg;
                // 标记已由全局弹出，避免登录页等调用方再弹一次同样的提示
                (error as Error & { backendNotified?: boolean }).backendNotified = true;
                antdMessage.error(backendMsg);
            } else if (error.name !== 'RuoYiBusinessError') {
                // 网络错误 / 超时 / 无 msg 的非 2xx 响应：统一兜底弹窗，
                // 避免用户点了按钮却"毫无反应"。同时把 axios 的英文状态文案换成人话。
                const status = (error as { response?: { status?: number } })?.response?.status;
                const text = status && /^Request failed with status code \d+$/.test(error.message)
                    ? `请求失败（HTTP ${status}）`
                    : (error.message || '网络异常，请稍后重试');
                (error as Error).message = text;
                // 标记已由全局弹出，登录页等调用方据此跳过，避免同一错误弹两次
                (error as Error & { backendNotified?: boolean }).backendNotified = true;
                antdMessage.error(text);
                console.error(error);
            }
            throw error;
        }
    }
};

export const layout: RunTimeLayoutConfig = ({initialState}) => {
    // 从系统样式外部 store 读取导航模式与侧边菜单类型，实现可配置化。
    // 外部 store 变更会触发 SystemThemeProvider 重渲染 → ProLayout 重渲染 → 此函数重新执行。
    const theme = getSystemStyle();
    return {
    title: 'Amy 管理后台',
    // 默认圆形 Logo；接入新业务时替换 src/assets/images/logo.png 并修改 config/config.ts 的 title 即可。
    // 圆形底避免方形白边，浅色 / realDark 侧边栏都能看清。
    logo: <img src={logoUrl} alt="Amy 管理后台" style={{width: 34, height: 34, borderRadius: '50%'}}/>,
    fixedHeader: true,
    fixSiderbar: true,
    layout: theme.layout,
    // ProLayout 的 navTheme 类型是 'light' | 'realDark'；系统样式内部用更直观的 'dark'/'light' 存储，此处映射。
    navTheme: theme.navTheme === 'dark' ? 'realDark' : 'light',
    contentWidth: 'Fluid',
    rightContentRender: () => <AvatarDropdown currentUser={initialState?.currentUser}/>,
    menuDataRender: (menuData) => {
        const backend = initialState?.routes;
        // 菜单严格以「后端 getRouters 返回」为准：无权限账号后端返回空数组，侧边栏即空白。
        // 不再 fallback 到静态路由（mapStaticRoutesToSidebar），否则无权限账号会看到全部业务菜单。
        // 对齐 RuoYi 原版行为：菜单完全由后端动态路由驱动。
        return filterHiddenRoutes(backend || []).map((item) => toProLayoutMenu(item, '/'));
    },
    /**
     * 这里不覆写 menuItemRender / subMenuItemRender，沿用 Ant Design Pro 官方实现。
     * 官方写法见 src/.umi/plugin-layout/Layout.tsx（menuItemRender）：保留框架渲染好的
     * defaultDom，只在外层包 <Link> 做路由跳转。收起态只有图标、图标居中、悬浮 tooltip、
     * 弹出子菜单显示「图标 + 文字」等行为都由 pro-layout 内部按 defaultDom 的结构控制。
     * 一旦像之前那样整个丢弃 defaultDom 自己渲染，就会丢失它内部的收起态类名
     * （-item-title-collapsed / -item-text-has-icon / hashId），导致上述行为全部失效。
     *
     * 代价：pro-layout 约定只有一级菜单渲染 icon（BaseMenu 内部 hasIcon = level === 0 ...），
     * 二级及更深的子菜单图标不再强行显示——这是 Ant Design Pro 的默认形态。
     */
    onPageChange: () => {
        if (!getToken() && history.location.pathname !== '/login') {
            history.push(`/login?redirect=${encodeURIComponent(history.location.pathname)}`);
        } else if (!hasRoutePermission(history.location.pathname, initialState?.permissions || [])) {
            history.push('/403');
        }
    }
    };
};

/**
 * 递归移除 hidden === true 的菜单项。
 * 后端把 sys_menu.visible='1' 映射为 RouterVo.hidden=true；
 * 即便父菜单隐藏了，也得连带剔除它的子菜单（参考 ruoyi-ui 递归遍历 children 的逻辑），
 * 否则 pro-layout 会保留子菜单但丢失父级标题。
 */
function filterHiddenRoutes(routes: BackendRoute[]): BackendRoute[] {
    return routes
        .filter((r) => !r.hidden)
        .map((r) => ({
            ...r,
            children: r.children ? filterHiddenRoutes(r.children) : undefined
        }));
}

/**
 * 把后端 RouterVo（或静态路由）转成 pro-layout 能正确显示的菜单数据。
 * 后端 buildMenus 把路由名（英文驼峰）放在 `name` 字段、把中文菜单名放在 `meta.title`，
 * 而 pro-layout 的 BaseMenu.getIntlName 只读 `item.name`、不读 `meta.title`，
 * 所以这里把 `name` 重写为 `meta.title`，并把图标从 meta 里提到顶级 icon 字段。
 * 同时把字符串 icon（后端存的 'user'/'system' 等 ruoyi svg 名，或 antd 图标名）解析为 React 元素；
 * 解析不出来时返回 undefined。
 *
 * 路径处理：后端 sys_menu.path 是相对路径（'operlog'、'logininfor'），没有 '/' 前缀；
 * pro-layout 要求完整路径（'/system/operlog'）。这里按 umi 的 mergePath 规则递归拼接父级 path，
 * 否则菜单点击会落到 catch-all '*'，组件渲染失败。
 */
function toProLayoutMenu(item: BackendRoute, parentPath: string): BackendRoute {
    const title = item.meta?.title || item.name || item.path;
    const iconName = (item.icon || item.meta?.icon) as string | undefined;
    const IconComp = iconName ? renderIcon(iconName) : null;
    const mergedPath = mergePath(item.path, parentPath);
    return {
        ...item,
        name: title,
        path: mergedPath,
        icon: IconComp ? React.createElement(IconComp) : undefined,
        children: item.children?.map((c) => toProLayoutMenu(c, mergedPath))
    };
}

/**
 * 模仿 umi route-utils 的 mergePath：相对路径 + 父路径拼成完整路径，绝对路径保持不变。
 */
function mergePath(path: string | undefined, parentPath: string): string {
    if (!path) return parentPath;
    if (path === '/' || path === '*' || path === '/*') return path;
    if (path.startsWith('/')) return path;
    if (/^https?:\/\//.test(path)) return path;
    const parent = parentPath.endsWith('/') ? parentPath.slice(0, -1) : parentPath;
    return `${parent}/${path}`.replace(/\/+/g, '/');
}

const ROUTE_PERMISSIONS: Record<string, string> = {
    '/system/user': 'system:user:list',
    '/system/role': 'system:role:list',
    '/system/menu': 'system:menu:list',
    '/system/dept': 'system:dept:list',
    '/system/post': 'system:post:list',
    '/system/dict': 'system:dict:list',
    '/system/config': 'system:config:list',
    '/system/sysstyle': 'system:sysstyle:list',
    '/system/notice': 'system:notice:list',
    '/system/log/operlog': 'system:operlog:list',
    '/system/log/logininfor': 'system:logininfor:list',
    '/monitor/job': 'monitor:job:list',
    '/monitor/job-log': 'monitor:job:list',
    '/monitor/online': 'monitor:online:list',
    // 商城管理（P1 商品主数据 + P2 交易）
    '/shop/goods/product': 'shop:product:list',
    '/shop/goods/category': 'shop:category:list',
    '/shop/goods/brand': 'shop:brand:list',
    '/shop/goods/group': 'shop:productGroup:list',
    '/shop/goods/comment': 'shop:comment:list',
    '/shop/goods/attrTpl': 'shop:productAttributesTpl:list',
    '/shop/goods/services': 'shop:productServices:list',
    '/shop/inventory/inventoryLog': 'shop:productInventoryLog:list',
    '/shop/quotation/enquiry': 'shop:priceInquiry:list',
    // 营销管理按原版 promotion.ts 归位（仅 优惠券 / 限时秒杀 / 余额充值 三项）
    '/shop/promotion/coupon/list': 'shop:coupon:list',
    '/shop/promotion/seckill/list': 'shop:seckill:list',
    '/shop/promotion/recharge_setting/list': 'shop:rechargeSetting:list',
    // 装修：主题风格 / 移动端装修（分类页）/ 分类导航
    '/shop/decorate/page': 'shop:mobileDecorate:list',
    '/shop/decorate/editor': 'shop:mobileDecorate:edit',
    '/shop/decorate/mobileNav': 'shop:mobileNav:list',
    '/shop/decorate/classify': 'shop:categoryDecorate:query',
    '/shop/decorate/mobileCatNav': 'shop:mobileCatNav:list',
    '/shop/decorate/themeStyle': 'shop:themeStyle:query',
    '/shop/trade/order': 'shop:order:list',
    '/shop/trade/orderExport': 'shop:orderExport:list',
    '/shop/trade/aftersales': 'shop:aftersales:list',
    // P3 会员中心增强（菜单分组对齐原版 authority 表）
    '/shop/user/userList': 'shop:user:list',
    '/shop/user/level': 'shop:userRank:list',
    '/shop/user/feedback': 'shop:feedback:list',
    '/shop/user/messageLog': 'shop:userMessageLog:list',
    '/shop/user/levelLog': 'shop:userRankLog:list',
    '/shop/finance/funds/accountPanel': 'shop:accountPanel:list',
    '/shop/finance/funds/withdrawApply': 'shop:userWithdrawApply:list',
    '/shop/finance/funds/rechargeOrder': 'shop:userRechargeOrder:list',
    '/shop/finance/funds/pointLog': 'shop:userPointsLog:list',
    '/shop/certification/list': 'shop:userCompany:list',
    // 归位前的旧链接（config.ts 已 redirect 到新路径）
    '/shop/user/pointLog': 'shop:userPointsLog:list',
    '/shop/user/certification': 'shop:userCompany:list',
    // 商城设置前三项共用查询权限（订单设置沿用自身权限点）
    '/shop/setting/config/base-basic': 'shop:settingConfig:query',
    '/shop/setting/config/base-product': 'shop:settingConfig:query',
    '/shop/setting/config/base-shopping': 'shop:settingConfig:query',
    '/shop/setting/config/order': 'shop:orderConfig:query',
    // 系统设置：原版 authority 38 config（系统设置）下的前三项
    '/shop/setting/system/global-setting': 'shop:systemGlobal:query',
    '/shop/setting/system/login-setting': 'shop:systemLogin:query',
    '/shop/setting/system/payment-setting': 'shop:systemPayment:query',
    '/shop/setting/shipping/shippingTpl': 'shop:shippingTpl:list',
    '/shop/setting/shipping/shippingType': 'shop:shippingType:list',
    '/shop/setting/shipping/logistics': 'shop:logistics:list'
};

function hasRoutePermission(path: string, permissions: string[]) {
    const permission = ROUTE_PERMISSIONS[path];
    return !permission || permissions.includes('*:*:*') || permissions.includes(permission);
}

export function rootContainer(container: React.ReactNode) {
    // 全局主题：用 SystemThemeProvider 包裹整个应用，使所有 antd / Pro 组件统一应用
    // 系统整体样式（主色 / 圆角 / 组件尺寸等）。Provider 内部已包含 antd 的 <App>，
    // 因此这里不再单独包一层 <App>。
    return <SystemThemeProvider>{container}</SystemThemeProvider>;
}

declare global {
    namespace App {
        interface InitialState extends AmyInitialState {
        }
    }
}
