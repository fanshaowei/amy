import {CloseCircleFilled, HolderOutlined, PlusOutlined, UploadOutlined} from '@ant-design/icons';
import {App, Button, Input, Space, Spin, Tag, Tooltip, Typography, Upload} from 'antd';
import {useEffect, useState} from 'react';
import {PermissionButton} from '@/components/PermissionButton';
import {uploadFile} from '@/services/common/file';
import {toStoredKey} from '@/utils/fileUrl';
import {getMobileNav, resolveNavImage, saveMobileNav} from '@/services/shop/decorate';
import type {MobileNavData, MobileNavItem, NavLink} from '@/services/shop/decorate';
import {ShopPage} from '../../../ShopPage';
import {LinkSelectModal} from './LinkSelectModal';
import './index.less';

const NAV_PERM = 'shop:mobileNav:update';
const MAX_NAV = 5;

/** 对齐原版 Nav.vue 的 navList 默认兜底数据（首次无数据时写入） */
const DEFAULT_NAV_LIST: MobileNavItem[] = [
    {
        picTitle: '首页',
        picThumb: 'https://oss.tigshop.com/img/gallery/demo/1680247587QG2y44h7a7f0M1dx9T!!pic200x200.png',
        picUrl: 'https://oss.tigshop.com/img/gallery/demo/1680247587QG2y44h7a7f0M1dx9T!!pic.png',
        picActiveThumb: 'https://oss.tigshop.com/img/gallery/demo/16802475870v7jHejQtgFvn7Yd6e!!pic200x200.png',
        picActiveUrl: 'https://oss.tigshop.com/img/gallery/demo/16802475870v7jHejQtgFvn7Yd6e!!pic.png',
        picLink: {path: 'base', label: '商城首页', name: '商城首页', link: '/'},
        picId: 583,
        picName: 'ico_1',
    },
    {
        picTitle: '我的',
        picThumb: 'https://oss.tigshop.com/img/gallery/demo/1680247679vqWSO1Ci9sAGJCzzZa!!pic200x200.png',
        picUrl: 'https://oss.tigshop.com/img/gallery/demo/1680247679vqWSO1Ci9sAGJCzzZa!!pic.png',
        picActiveThumb: 'https://oss.tigshop.com/img/gallery/demo/1680247682VX4iwQSO82hyzUedDz!!pic200x200.png',
        picActiveUrl: 'https://oss.tigshop.com/img/gallery/demo/1680247682VX4iwQSO82hyzUedDz!!pic.png',
        picLink: {path: 'base', label: '会员中心', name: '会员中心', link: 'member'},
        picId: 589,
        picName: 'ico_4',
    },
];

const formatLink = (link?: NavLink | string): string => {
    if (!link || typeof link === 'string') return '';
    return link.label ? (link.name ? `${link.label}|${link.name}` : link.label) : '';
};

const withImageUrls = (item: MobileNavItem): MobileNavItem => ({
    ...item,
    picThumb: resolveNavImage(item.picThumb || item.picUrl),
    picUrl: resolveNavImage(item.picUrl),
    picActiveThumb: resolveNavImage(item.picActiveThumb || item.picActiveUrl),
    picActiveUrl: resolveNavImage(item.picActiveUrl),
});

/** 与 ImageUpload 上传一致，但预览尺寸更小，适配原版「选中 / 未选中」双图格 */
function SmallImageUpload({
    value,
    onChange,
}: {
    value?: string;
    onChange: (url: string) => void;
}) {
    const [uploading, setUploading] = useState(false);
    return (
        <div className="mobile-nav-pic-cell">
            {value ? (
                <img className="mobile-nav-pic-cell__img" src={value} alt=""/>
            ) : (
                <div className="mobile-nav-pic-cell__empty">暂无图片</div>
            )}
            <Upload
                accept="image/*"
                showUploadList={false}
                maxCount={1}
                beforeUpload={(file) => {
                    void (async () => {
                        setUploading(true);
                        try {
                            const res = await uploadFile(file);
                            onChange(res?.data?.url ?? '');
                        } finally {
                            setUploading(false);
                        }
                    })();
                    return false;
                }}
            >
                <Button size="small" type="link" icon={<UploadOutlined/>} loading={uploading}>
                    更换图片
                </Button>
            </Upload>
        </div>
    );
}

export default function MobileNavPage() {
    const {message, modal} = App.useApp();
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [navList, setNavList] = useState<MobileNavItem[]>([]);
    const [previewActive, setPreviewActive] = useState(0);
    const [linkIndex, setLinkIndex] = useState<number | null>(null);
    const [dragIndex, setDragIndex] = useState<number | null>(null);

    const persist = async (list: MobileNavItem[], silent = false) => {
        const payload = {
            navList: list.map((item) => ({
                ...item,
                picUrl: toStoredKey(item.picUrl),
                picThumb: toStoredKey(item.picThumb || item.picUrl),
                picActiveUrl: toStoredKey(item.picActiveUrl),
                picActiveThumb: toStoredKey(item.picActiveThumb || item.picActiveUrl),
            })),
        };
        await saveMobileNav(payload);
        if (!silent) message.success('操作成功');
    };

    useEffect(() => {
        let alive = true;
        const load = async () => {
            setLoading(true);
            try {
                const result = await getMobileNav();
                const list = (result?.data?.navList ?? []).map(withImageUrls);
                if (!alive) return;
                if (list.length === 0) {
                    const defaults = DEFAULT_NAV_LIST.map(withImageUrls);
                    setNavList(defaults);
                    await persist(defaults, true);
                } else {
                    setNavList(list);
                }
            } finally {
                if (alive) setLoading(false);
            }
        };
        void load();
        return () => { alive = false; };
    }, []);

    const updateItem = (index: number, patch: Partial<MobileNavItem>) => {
        setNavList((prev) => prev.map((item, i) => (i === index ? {...item, ...patch} : item)));
    };

    const onAdd = () => {
        setNavList((prev) => {
            if (prev.length >= MAX_NAV) return prev;
            const next = [...prev];
            next.splice(next.length - 1, 0, {
                picTitle: '',
                picThumb: '',
                picUrl: '',
                picActiveThumb: '',
                picActiveUrl: '',
                picLink: {},
            });
            return next;
        });
    };

    const onRemove = (index: number) => {
        setNavList((prev) => prev.filter((_, i) => i !== index));
        setPreviewActive((prev) => Math.min(prev, Math.max(0, navList.length - 2)));
    };

    const onDrop = (target: number) => {
        if (dragIndex === null || dragIndex === target) return;
        setNavList((prev) => {
            const first = prev[0];
            const last = prev[prev.length - 1];
            if (!first || !last) return prev;
            const middle = prev.slice(1, -1);
            const from = dragIndex - 1;
            const to = target - 1;
            if (from < 0 || from >= middle.length || to < 0 || to >= middle.length) return prev;
            const [moved] = middle.splice(from, 1);
            if (!moved) return prev;
            middle.splice(to, 0, moved);
            return [first, ...middle, last];
        });
        setDragIndex(null);
    };

    const onSubmit = async () => {
        setSaving(true);
        try {
            await persist(navList);
        } finally {
            setSaving(false);
        }
    };

    return (
        <ShopPage
            title="主导航栏"
            description="配置移动端底部导航图标、名称与跳转链接，保存后小程序立即生效"
            icon={<HolderOutlined/>}
        >
            <Spin spinning={loading}>
                <div className="mobile-nav-layout">
                    <div className="mobile-nav-preview">
                        <div className="mobile-nav-preview__phone">
                            <div className="mobile-nav-preview__titlebar">页面标题</div>
                            <div className="mobile-nav-preview__body">
                                <Typography.Text type="secondary">底部导航预览</Typography.Text>
                            </div>
                            <div className="mobile-nav-preview__bottom">
                                {navList.map((item, index) => (
                                    <div
                                        key={index}
                                        className="mobile-nav-preview__item"
                                        onClick={() => setPreviewActive(index)}
                                    >
                                        <img
                                            src={(index === previewActive ? item.picActiveUrl : item.picUrl)
                                                || (index === previewActive ? item.picActiveThumb : item.picThumb)}
                                            alt=""
                                        />
                                        <span>{item.picTitle}</span>
                                    </div>
                                ))}
                            </div>
                        </div>
                    </div>
                    <div className="mobile-nav-config">
                        <div className="mobile-nav-config__title">底部导航设置</div>
                        <div className="mobile-nav-config__group">
                            <div className="mobile-nav-config__group-title">添加图片</div>
                            <div className="mobile-nav-config__group-con">
                                {navList.map((item, index) => {
                                    const isEdge = index === 0 || index === navList.length - 1;
                                    return (
                                        <div
                                            key={index}
                                            className={`mobile-nav-item${dragIndex === index ? ' dragging' : ''}`}
                                            draggable={!isEdge}
                                            onDragStart={() => setDragIndex(index)}
                                            onDragOver={(e) => { if (!isEdge) e.preventDefault(); }}
                                            onDrop={() => { if (!isEdge) onDrop(index); }}
                                            onDragEnd={() => setDragIndex(null)}
                                        >
                                            {!isEdge ? (
                                                <Tooltip title="拖拽调整顺序">
                                                    <HolderOutlined className="mobile-nav-item__handle"/>
                                                </Tooltip>
                                            ) : null}
                                            <div className="mobile-nav-item__pics">
                                                <SmallImageUpload
                                                    value={item.picActiveThumb || item.picActiveUrl}
                                                    onChange={(url) => updateItem(index, {
                                                        picActiveThumb: url,
                                                        picActiveUrl: url,
                                                    })}
                                                />
                                                <div className="mobile-nav-item__pic-label">选中</div>
                                                <SmallImageUpload
                                                    value={item.picThumb || item.picUrl}
                                                    onChange={(url) => updateItem(index, {
                                                        picThumb: url,
                                                        picUrl: url,
                                                    })}
                                                />
                                                <div className="mobile-nav-item__pic-label">未选中</div>
                                            </div>
                                            <div className="mobile-nav-item__info">
                                                <div className="mobile-nav-item__row">
                                                    <span className="mobile-nav-item__label">标题</span>
                                                    <Input
                                                        value={item.picTitle}
                                                        placeholder="建议10个字以内，可不填"
                                                        maxLength={10}
                                                        onChange={(e) => updateItem(index, {picTitle: e.target.value})}
                                                    />
                                                </div>
                                                <div className="mobile-nav-item__row">
                                                    <span className="mobile-nav-item__label">链接</span>
                                                    <Input
                                                        readOnly
                                                        disabled={isEdge}
                                                        value={formatLink(item.picLink)}
                                                        placeholder="请选择链接地址"
                                                        onClick={() => { if (!isEdge) setLinkIndex(index); }}
                                                        suffix={!isEdge ? (
                                                            <Typography.Link onClick={() => setLinkIndex(index)}>选择</Typography.Link>
                                                        ) : undefined}
                                                    />
                                                </div>
                                            </div>
                                            {!isEdge ? (
                                                <Tooltip title="删除该导航">
                                                    <CloseCircleFilled
                                                        className="mobile-nav-item__del"
                                                        onClick={() => modal.confirm({
                                                            title: '确认删除该导航项？',
                                                            onOk: () => onRemove(index),
                                                        })}
                                                    />
                                                </Tooltip>
                                            ) : null}
                                        </div>
                                    );
                                })}
                                {navList.length < MAX_NAV ? (
                                    <Button className="mobile-nav-add" type="dashed" icon={<PlusOutlined/>} onClick={onAdd}>
                                        添加导航 {navList.length}/{MAX_NAV}
                                    </Button>
                                ) : null}
                            </div>
                        </div>
                        <div className="mobile-nav-save">
                            <PermissionButton
                                permission={NAV_PERM}
                                type="primary"
                                size="large"
                                loading={saving}
                                onClick={() => void onSubmit()}
                            >
                                保存
                            </PermissionButton>
                            <Space style={{marginLeft: 12}}>
                                <Tag color="blue">最多 {MAX_NAV} 项</Tag>
                                <Typography.Text type="secondary">首尾导航固定，中间项可拖拽排序</Typography.Text>
                            </Space>
                        </div>
                    </div>
                </div>
            </Spin>
            <LinkSelectModal
                open={linkIndex !== null}
                value={linkIndex !== null ? navList[linkIndex]?.picLink : undefined}
                onCancel={() => setLinkIndex(null)}
                onOk={(link: NavLink) => {
                    if (linkIndex !== null) updateItem(linkIndex, {picLink: link});
                    setLinkIndex(null);
                }}
            />
        </ShopPage>
    );
}
