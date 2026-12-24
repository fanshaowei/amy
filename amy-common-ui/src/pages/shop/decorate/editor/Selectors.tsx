import {App, ColorPicker, Empty, Input, Modal, Select, Spin} from 'antd';
import {PictureOutlined, PlusOutlined} from '@ant-design/icons';
import {useEffect, useRef, useState} from 'react';
import {uploadFile} from '@/services/common/file';
import {getAllCategories} from '@/services/shop/category';
import {resolveNavImage} from '@/services/shop/decorate';
import {listProducts} from '@/services/shop/product';
import {LinkSelectModal} from '../mobileDecorate/nav/LinkSelectModal';

/** 原版 SelectColor.vue 预置色板 */
const PREDEFINE_COLORS = [
    '#ff4500',
    '#ff8c00',
    '#ffd700',
    '#90ee90',
    '#00ced1',
    '#1e90ff',
    '#c71585',
    'rgba(255, 69, 0, 0.68)',
    'rgba(255, 120, 0, 1)',
    'rgba(255, 255, 0, 1)',
    'rgba(102, 205, 170, 0.5)',
    'hsl(181, 100%, 37%)',
    'hsla(209, 100%, 56%, 0.73)',
    '#c7158577',
];

export interface PicValue {
    picUrl?: string;
    picThumb?: string;
}

/** 图片地址解析：原版演示数据 relative OSS key 与本地上传 key 都可预览 */
export function picSrc(raw?: string | null): string {
    if (!raw) return '';
    const value = String(raw).trim();
    if (!value) return '';
    if (/^(img|gallery)\//i.test(value)) return `https://oss.tigshop.com/${value}`;
    return resolveNavImage(value);
}

/** 原版 SelectColor（el-color-picker show-alpha + predefine）+ 外层“重置” */
export function ColorControl({
    value,
    onChange,
    resetValue,
}: {
    value?: string;
    onChange: (value: string) => void;
    resetValue: string;
}) {
    return (
        <div className="dv-color-control">
            <a className="dec-color-reset" onClick={() => onChange(resetValue)}>
                重置
            </a>
            <ColorPicker
                value={value || undefined}
                showText
                allowClear
                presets={[{label: '预设颜色', colors: PREDEFINE_COLORS}]}
                onChange={(color) => {
                    const rgb = color.toRgb();
                    onChange(rgb.a >= 1 ? color.toHexString() : color.toRgbString());
                }}
                onClear={() => onChange('')}
            />
        </div>
    );
}

/** 对齐原版 PicSelect.vue：重置 + 60×60 缩略图（空为添加图，已有为更换图） */
export function PicControl({
    value,
    onChange,
    defaultValue = {},
}: {
    value?: PicValue | null;
    onChange: (next: PicValue) => void;
    defaultValue?: PicValue;
}) {
    const {message} = App.useApp();
    const inputRef = useRef<HTMLInputElement | null>(null);
    const [uploading, setUploading] = useState(false);
    const current = value?.picThumb || value?.picUrl || '';
    const preview = picSrc(current);

    const reset = () => {
        onChange({
            picUrl: defaultValue.picUrl || '',
            picThumb: defaultValue.picThumb || '',
        });
    };

    const handleFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
        const file = e.target.files?.[0];
        e.target.value = '';
        if (!file) return;
        setUploading(true);
        try {
            const res = await uploadFile(file);
            const url = res?.data?.url;
            if (!url) {
                message.error('图片上传失败');
                return;
            }
            onChange({picUrl: url, picThumb: url});
        } catch (err) {
            message.error('图片上传失败');
        } finally {
            setUploading(false);
        }
    };

    return (
        <div className="dec-picSelect-con">
            <a className="dec-reset" onClick={reset}>
                重置
            </a>
            <div className="dec-pic-select">
                <div className="item-image">
                    <div
                        className={`item-image-con${uploading ? ' is-loading' : ''}`}
                        onClick={() => inputRef.current?.click()}
                    >
                        {preview ? (
                            <>
                                <img className="item-image-src" src={preview} alt=""/>
                                <span className="change-image">更换图片</span>
                            </>
                        ) : (
                            <span className="item-image-empty">
                                <PictureOutlined/>
                            </span>
                        )}
                    </div>
                </div>
            </div>
            <input
                ref={inputRef}
                type="file"
                accept="image/*"
                hidden
                onChange={(e) => void handleFile(e)}
            />
        </div>
    );
}

/** 对齐原版 SelectLink.vue：只读输入框展示 label|name，点击打开链接选择弹窗，可清空 */
export function LinkControl({
    value,
    onChange,
}: {
    value: any;
    onChange: (next: any) => void;
}) {
    const [open, setOpen] = useState(false);
    const current = typeof value === 'string'
        ? {label: '自定义链接', name: value, link: value}
        : value && typeof value === 'object'
          ? value
          : null;
    const display = current
        ? `${current.label || ''}${current.name ? `|${current.name}` : ''}`
        : '';
    return (
        <>
            <div className="input-with-clear tig-link-select-input" onClick={() => setOpen(true)}>
                <Input readOnly value={display} placeholder="请选择链接地址"/>
                <span
                    className="input-clear-icon"
                    onClick={(e) => {
                        e.stopPropagation();
                        onChange([]);
                    }}
                >
                    ✕
                </span>
            </div>
            <LinkSelectModal
                open={open}
                value={value}
                onCancel={() => setOpen(false)}
                onOk={(link) => {
                    onChange(link);
                    setOpen(false);
                }}
            />
        </>
    );
}

/** 对齐原版 ProductSelect.vue：60×60 商品缩略图网格 + 删除 + 添加商品 + 拖拽排序 */
export function ProductIdsControl({
    value,
    onChange,
}: {
    value?: number[];
    onChange: (ids: number[]) => void;
}) {
    const ids = Array.isArray(value) ? value.map((v) => Number(v)).filter((v) => Number.isFinite(v) && v > 0) : [];
    const idsKey = ids.join(',');
    const dragIndex = useRef<number | null>(null);
    const [open, setOpen] = useState(false);
    const [keyword, setKeyword] = useState('');
    const [rows, setRows] = useState<any[]>([]);
    const [loading, setLoading] = useState(false);
    const [checked, setChecked] = useState<number[]>([]);
    const [picked, setPicked] = useState<Record<number, any>>({});

    // 按 productIds 拉取商品信息（缩略图 / 名称），对齐原版 ProductSelect loadList
    useEffect(() => {
        if (!idsKey) {
            setPicked({});
            return undefined;
        }
        let alive = true;
        listProducts({ids: idsKey, pageNum: 1, pageSize: Math.max(100, ids.length)})
            .then((res) => {
                if (!alive) return;
                const map: Record<number, any> = {};
                (res.rows || []).forEach((item: any) => {
                    map[Number(item.productId)] = item;
                });
                setPicked(map);
            })
            .catch(() => {
                if (alive) setPicked({});
            });
        return () => {
            alive = false;
        };
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [idsKey]);

    useEffect(() => {
        if (!open) return;
        setChecked(ids);
        setKeyword('');
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [open]);

    useEffect(() => {
        if (!open) return undefined;
        let alive = true;
        setLoading(true);
        listProducts({keyword: keyword.trim() || undefined, pageNum: 1, pageSize: 50})
            .then((res) => {
                if (!alive) return;
                setRows(res.rows || []);
            })
            .catch(() => {
                if (alive) setRows([]);
            })
            .finally(() => {
                if (alive) setLoading(false);
            });
        return () => {
            alive = false;
        };
    }, [open, keyword]);

    const toggle = (id: number) => {
        setChecked((prev) => (prev.includes(id) ? prev.filter((v) => v !== id) : [...prev, id]));
    };

    const move = (from: number, to: number) => {
        if (from === to || from < 0 || to < 0 || from >= ids.length || to >= ids.length) return;
        const next = [...ids];
        const [moved] = next.splice(from, 1);
        if (moved === undefined) return;
        next.splice(to, 0, moved);
        onChange(next);
    };

    return (
        <>
            <div className="dec-goods-group">
                <div className="dec-goods-group-list">
                    {ids.map((id, index) => {
                        const info = picked[id] || {};
                        const thumb = picSrc(info.picThumb || info.picUrl);
                        return (
                            <div
                                key={id}
                                className="dec-goods-group-item dec-tip dec-goods-group-item-goods"
                                draggable
                                title={info.productName || `#${id}`}
                                onDragStart={(e) => {
                                    dragIndex.current = index;
                                    e.dataTransfer.effectAllowed = 'move';
                                }}
                                onDragOver={(e) => e.preventDefault()}
                                onDrop={(e) => {
                                    e.preventDefault();
                                    if (dragIndex.current != null) move(dragIndex.current, index);
                                    dragIndex.current = null;
                                }}
                                onDragEnd={() => {
                                    dragIndex.current = null;
                                }}
                            >
                                <div className="dec-goods-group-item-con">
                                    <div className="item-goods-con">
                                        <a
                                            href="#/shop/goods/product"
                                            target="_blank"
                                            title={info.productName || ''}
                                            draggable={false}
                                        >
                                            {thumb ? (
                                                <img className="item-goods-img" src={thumb} alt=""/>
                                            ) : (
                                                <span className="dv-goods-id">{id}</span>
                                            )}
                                        </a>
                                    </div>
                                    <div
                                        className="del-item"
                                        onClick={(e) => {
                                            e.stopPropagation();
                                            onChange(ids.filter((v) => v !== id));
                                        }}
                                    >
                                        <span className="del-item-x">×</span>
                                    </div>
                                </div>
                            </div>
                        );
                    })}
                    <div
                        className="dec-goods-group-item dec-goods-group-add dec-tip"
                        data-title="添加商品"
                        onClick={() => setOpen(true)}
                    >
                        <div className="dec-goods-group-item-con">
                            <div className="item-goods-con">
                                <a className="dv-goods-add-a">
                                    <PlusOutlined/>
                                </a>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
            <Modal
                title="选择商品"
                width={680}
                open={open}
                destroyOnHidden
                okText="确定"
                cancelText="取消"
                onCancel={() => setOpen(false)}
                onOk={() => {
                    onChange(checked);
                    setOpen(false);
                }}
            >
                <Input.Search
                    allowClear
                    placeholder="请输入商品名称搜索"
                    value={keyword}
                    onChange={(e) => setKeyword(e.target.value)}
                    style={{marginBottom: 12}}
                />
                <Spin spinning={loading}>
                    <div className="dv-product-picker-list">
                        {rows.length ? (
                            rows.map((item: any) => {
                                const id = Number(item.productId);
                                const active = checked.includes(id);
                                return (
                                    <div
                                        key={id}
                                        className={`dv-product-picker-item${active ? ' active' : ''}`}
                                        onClick={() => toggle(id)}
                                    >
                                        <span className="pick-box">{active ? '✓' : ''}</span>
                                        <img src={picSrc(item.picThumb || item.picUrl)} alt=""/>
                                        <span className="pick-name">{item.productName || `#${id}`}</span>
                                    </div>
                                );
                            })
                        ) : (
                            <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无商品"/>
                        )}
                    </div>
                </Spin>
            </Modal>
        </>
    );
}

/** 对齐原版 SelectCategory（分类选择），字段 productCategoryId 存 [id] */
export function CategoryIdControl({
    value,
    onChange,
}: {
    value?: any;
    onChange: (ids: number[]) => void;
}) {
    const [cats, setCats] = useState<any[]>([]);
    useEffect(() => {
        let alive = true;
        getAllCategories()
            .then((rows) => {
                if (alive) setCats(rows || []);
            })
            .catch(() => {
                if (alive) setCats([]);
            });
        return () => {
            alive = false;
        };
    }, []);
    const current = Array.isArray(value)
        ? Number(value[value.length - 1])
        : Number(value || 0);
    return (
        <Select
            showSearch
            allowClear
            optionFilterProp="label"
            placeholder="选择分类"
            style={{width: '100%'}}
            value={current > 0 ? current : undefined}
            options={cats.map((item) => ({
                label: item.categoryName || `#${item.categoryId}`,
                value: Number(item.categoryId),
            }))}
            onChange={(val) => onChange(val ? [Number(val)] : [])}
        />
    );
}
