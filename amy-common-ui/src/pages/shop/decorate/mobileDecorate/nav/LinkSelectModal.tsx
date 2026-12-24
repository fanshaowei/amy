import {Button, Empty, Input, Modal, Space, Typography} from 'antd';
import {useEffect, useState} from 'react';
import {searchBrands} from '@/services/shop/brand';
import {getAllCategories} from '@/services/shop/category';
import {BASE_LINK_OPTIONS, listMobileDecoratePages} from '@/services/shop/decorate';
import {listProducts} from '@/services/shop/product';
import type {NavLink} from '@/services/shop/decorate';

const TABS = [
    '商品详情页', '分类搜索', '品牌搜索', '优惠券', '文章资讯', '自定义链接', '其它页面', '装修页面',
] as const;

type Tab = typeof TABS[number];

interface Option {
    key: string;
    name: string;
    link: NavLink;
}

interface LinkSelectModalProps {
    open: boolean;
    value?: NavLink | string;
    onCancel: () => void;
    onOk: (link: NavLink) => void;
}

/** 对齐原版 LinkSelect.vue + LinkBase.vue / LinkDecorate.vue 的链接选择弹窗 */
export function LinkSelectModal({open, value, onCancel, onOk}: LinkSelectModalProps) {
    const [tab, setTab] = useState<Tab>('其它页面');
    const [selected, setSelected] = useState<NavLink | null>(null);
    const [options, setOptions] = useState<Option[]>([]);
    const [loading, setLoading] = useState(false);
    const [keyword, setKeyword] = useState('');
    const [customLink, setCustomLink] = useState('');

    useEffect(() => {
        if (!open) return;
        setSelected(typeof value === 'object' && value ? value : null);
        setCustomLink(typeof value === 'object' && value?.link ? value.link : '');
        setKeyword('');
        setTab('其它页面');
    }, [open, value]);

    useEffect(() => {
        if (!open) return;
        let alive = true;
        const load = async () => {
            setLoading(true);
            try {
                let next: Option[] = [];
                if (tab === '其它页面') {
                    next = BASE_LINK_OPTIONS.map((item) => ({
                        key: item.link,
                        name: item.name,
                        link: {path: 'base', label: item.name, name: item.name, link: item.link},
                    }));
                } else if (tab === '装修页面') {
                    const res = await listMobileDecoratePages({decorate_type: 1, page: 1, size: 100});
                    next = res.rows.map((item) => ({
                        key: String(item.decorateId),
                        name: item.decorateTitle,
                        link: {
                            path: 'decorate', label: item.decorateTitle, name: item.decorateTitle, id: item.decorateId,
                            data: {name: item.decorateTitle, path: 'decorate', id: item.decorateId},
                        },
                    }));
                } else if (tab === '商品详情页') {
                    const res = await listProducts({keyword: keyword.trim() || undefined, page: 1, size: 30});
                    next = res.rows.map((item: any) => ({
                        key: String(item.productId),
                        name: item.productName || `#${item.productId}`,
                        link: {
                            path: 'product', label: item.productName || `#${item.productId}`,
                            name: item.productName || `#${item.productId}`, id: item.productId,
                        },
                    }));
                } else if (tab === '分类搜索') {
                    const rows = await getAllCategories();
                    next = rows.filter((item) => !keyword || (item.categoryName || '').includes(keyword.trim()))
                        .map((item) => ({
                            key: String(item.categoryId),
                            name: item.categoryName || `#${item.categoryId}`,
                            link: {
                                path: 'category', label: '分类搜索', name: item.categoryName || `#${item.categoryId}`,
                                id: item.categoryId,
                            },
                        }));
                } else if (tab === '品牌搜索') {
                    const res = await searchBrands(keyword.trim());
                    next = res.brandList.map((item) => ({
                        key: String(item.brandId),
                        name: item.brandName || `#${item.brandId}`,
                        link: {
                            path: 'brand', label: '品牌搜索', name: item.brandName || `#${item.brandId}`,
                            id: item.brandId,
                        },
                    }));
                }
                if (alive) setOptions(next);
            } finally {
                if (alive) setLoading(false);
            }
        };
        void load();
        return () => { alive = false; };
    }, [open, tab, keyword]);

    const canConfirm = tab === '自定义链接'
        ? Boolean(customLink.trim())
        : Boolean(selected) || (tab === '其它页面' && Boolean(selected));

    const confirm = () => {
        if (tab === '自定义链接') {
            const link = customLink.trim();
            onOk({path: 'custom', label: '自定义链接', name: '自定义链接', link});
            return;
        }
        if (selected) onOk(selected);
    };

    return (
        <Modal
            title="选择链接"
            width={700}
            open={open}
            onCancel={onCancel}
            onOk={confirm}
            okText="确定"
            cancelText="取消"
            okButtonProps={{disabled: !canConfirm}}
        >
            <div className="mobile-nav-link-select">
                <div className="mobile-nav-link-select__tabs">
                    {TABS.map((item) => (
                        <div
                            key={item}
                            className={`mobile-nav-link-select__tab${tab === item ? ' active' : ''}`}
                            onClick={() => { setTab(item); setSelected(null); }}
                        >
                            {item}
                        </div>
                    ))}
                </div>
                <div className="mobile-nav-link-select__content">
                    {tab === '自定义链接' ? (
                        <Space direction="vertical" style={{width: '100%'}}>
                            <Typography.Text type="secondary">请输入小程序页面路径或外部链接</Typography.Text>
                            <Input
                                placeholder="如 /pages/article/issue/list 或 https://..."
                                value={customLink}
                                onChange={(e) => setCustomLink(e.target.value)}
                            />
                        </Space>
                    ) : ['商品详情页', '分类搜索', '品牌搜索', '装修页面'].includes(tab) ? (
                        <>
                            <Input.Search
                                placeholder="请输入搜索关键字"
                                allowClear
                                value={keyword}
                                onChange={(e) => setKeyword(e.target.value)}
                                onSearch={() => setKeyword(keyword.trim())}
                                style={{marginBottom: 12}}
                            />
                            <div className="mobile-nav-link-select__list">
                                {loading ? <Typography.Text type="secondary">加载中...</Typography.Text>
                                    : options.length ? options.map((item) => (
                                        <Button
                                            key={item.key}
                                            type={selected && selected.label === item.link.label && selected.name === item.link.name
                                                && selected.id === item.link.id ? 'primary' : 'default'}
                                            onClick={() => setSelected(item.link)}
                                        >
                                            {item.name}
                                        </Button>
                                    )) : <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无数据"/>}
                            </div>
                        </>
                    ) : tab === '其它页面' ? (
                        <div className="mobile-nav-link-select__list">
                            {options.map((item) => (
                                <Button
                                    key={item.key}
                                    type={selected?.link === item.link.link ? 'primary' : 'default'}
                                    onClick={() => setSelected(item.link)}
                                >
                                    {item.name}
                                </Button>
                            ))}
                        </div>
                    ) : (
                        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂未接入该链接类型"/>
                    )}
                </div>
            </div>
        </Modal>
    );
}
