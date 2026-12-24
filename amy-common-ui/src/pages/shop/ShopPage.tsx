import {theme} from 'antd';
import type {CSSProperties, ReactNode} from 'react';
import './shop.less';

interface ShopPageProps {
    title: string;
    description?: string;
    icon?: ReactNode;
    /** 页头右侧扩展区：统计标签、提示等 */
    extra?: ReactNode;
    children: ReactNode;
}

/**
 * 商城管理页面统一外壳：页头（图标 + 标题 + 说明）+ 内容区。
 * 视觉语言对齐商品编辑 / 商品详情抽屉（灰底、白卡片、细边框、主题色点缀），
 * 同时通过 .shop-page 作用域为内部 ProTable / Card / 表单统一表格与工具栏样式。
 */
export function ShopPage({title, description, icon, extra, children}: ShopPageProps) {
    const {token} = theme.useToken();
    const style = {'--shop-primary': token.colorPrimary} as CSSProperties;
    return (
        <div className="shop-page" style={style}>
            <div className="shop-page-hero">
                {icon ? (
                    <div
                        className="shop-page-hero__icon"
                        style={{background: token.colorPrimaryBg, color: token.colorPrimary}}
                    >
                        {icon}
                    </div>
                ) : null}
                <div className="shop-page-hero__main">
                    <div className="shop-page-hero__title">{title}</div>
                    {description ? <div className="shop-page-hero__desc">{description}</div> : null}
                </div>
                {extra ? <div className="shop-page-hero__extra">{extra}</div> : null}
            </div>
            <div className="shop-page-content">{children}</div>
        </div>
    );
}

export default ShopPage;
