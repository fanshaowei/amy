import {EditOutlined, PictureOutlined} from '@ant-design/icons';
import {Button, Drawer, Empty, Image, Table, Tag, theme as antdTheme} from 'antd';
import type {ColumnsType} from 'antd/es/table';
import {useEffect, useMemo, useRef, useState} from 'react';
import type {CSSProperties, ReactNode} from 'react';
import {formatUnixTime} from '@/services/shop/common';
import {listECardGroups} from '@/services/shop/ecard';
import type {ProductAttributeRecord, ProductDetail, ProductSkuRecord} from '@/services/shop/product';

interface ProductDetailDrawerProps {
    open: boolean;
    detail?: ProductDetail | null;
    categoryLabel?: string;
    brandLabel?: string;
    onClose: () => void;
    /** 传入后可一键跳转编辑当前商品 */
    onEdit?: () => void;
}

type DetailSectionKey = 'basic' | 'attrs' | 'sku' | 'gallery' | 'desc';

const sectionId = (key: DetailSectionKey) => `product-detail-section-${key}`;

const money = (value?: number | null) => (value == null ? '-' : `¥${Number(value).toFixed(2)}`);
const priceText = (value?: number | null) => (value == null || Number(value) <= 0 ? null : `+¥${Number(value).toFixed(2)}`);

const CHECK_STATUS_TEXT: Record<number, {text: string; color: string}> = {
    0: {text: '待审核', color: 'warning'},
    1: {text: '审核通过', color: 'success'},
    2: {text: '审核未通过', color: 'error'},
};

const PRODUCT_TYPE_TEXT: Record<number, string> = {
    1: '普通商品',
    2: '虚拟商品',
    3: '卡密商品',
    4: '付费内容',
};

interface DetailAttrValue {
    value: string;
    price?: number;
    color?: string;
    pic?: string;
}

interface DetailAttrGroup {
    name: string;
    values: DetailAttrValue[];
}

/** 把详情返回的扁平 attr_list 按 attrType + attrName 分组 */
function groupAttributes(rows: ProductAttributeRecord[], type: number): DetailAttrGroup[] {
    const groups: DetailAttrGroup[] = [];
    const index = new Map<string, DetailAttrGroup>();
    rows.forEach((row) => {
        if ((row.attrType ?? 0) !== type) return;
        const name = (row.attrName || '').trim();
        const value = (row.attrValue || '').trim();
        if (!name && !value) return;
        let group = index.get(name);
        if (!group) {
            group = {name: name || '未命名属性', values: []};
            index.set(name, group);
            groups.push(group);
        }
        if (value || row.attrPic) {
            group.values.push({
                value: value || '未填写',
                price: row.attrPrice != null && Number(row.attrPrice) > 0 ? Number(row.attrPrice) : undefined,
                color: row.attrColor || undefined,
                pic: row.attrPicThumb || row.attrPic || undefined,
            });
        }
    });
    return groups;
}

/** 详情分区卡片：灰底标题条 + 主题色竖条 + 计数徽标 */
function DetailSection({
    sectionKey,
    title,
    description,
    count,
    children,
}: {
    sectionKey: DetailSectionKey;
    title: string;
    description?: string;
    count?: number;
    children: ReactNode;
}) {
    const {token} = antdTheme.useToken();
    return (
        <section
            id={sectionId(sectionKey)}
            style={{
                marginBottom: 16,
                background: '#fff',
                border: '1px solid #e8ecf2',
                borderRadius: 10,
                boxShadow: '0 1px 2px rgba(15, 23, 42, 0.04)',
                scrollMarginTop: 60,
                overflow: 'hidden',
            }}
        >
            <div style={{
                display: 'flex',
                alignItems: 'center',
                gap: 8,
                padding: '12px 20px',
                background: '#f7f9fc',
                borderBottom: '1px solid #eef1f5',
            }}>
                <span style={{width: 3, height: 14, borderRadius: 2, background: token.colorPrimary, flex: 'none'}}/>
                <span style={{fontSize: 14, fontWeight: 600, color: '#1f2329'}}>{title}</span>
                {count != null ? (
                    <span style={{
                        fontSize: 12,
                        color: '#8c95a3',
                        background: '#eef1f5',
                        borderRadius: 10,
                        padding: '0 8px',
                        lineHeight: '18px',
                    }}>{count}</span>
                ) : null}
                {description ? (
                    <span style={{fontSize: 12, color: '#8c95a3', marginLeft: 4}}>{description}</span>
                ) : null}
            </div>
            <div style={{padding: 18}}>{children}</div>
        </section>
    );
}

/** 属性分组行：左侧属性名，右侧值标签（含图片/色块/加价） */
function AttrGroupRows({groups, accent}: {groups: DetailAttrGroup[]; accent: string}) {
    if (!groups.length) {
        return <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无内容" style={{margin: '4px 0'}}/>;
    }
    return (
        <div>
            {groups.map((group, index) => (
                <div
                    key={`${group.name}-${index}`}
                    style={{
                        display: 'flex',
                        alignItems: 'flex-start',
                        gap: 12,
                        padding: '9px 0',
                        borderBottom: index === groups.length - 1 ? 'none' : '1px dashed #eef1f5',
                    }}
                >
                    <div style={{
                        width: 110,
                        flex: 'none',
                        fontSize: 13,
                        fontWeight: 500,
                        color: '#4e5969',
                        lineHeight: '26px',
                        wordBreak: 'break-all',
                    }}>{group.name}</div>
                    <div style={{display: 'flex', flexWrap: 'wrap', gap: 8, flex: 1, minWidth: 0}}>
                        {group.values.length ? group.values.map((value, idx) => (
                            <span
                                key={`${value.value}-${idx}`}
                                style={{
                                    display: 'inline-flex',
                                    alignItems: 'center',
                                    gap: 6,
                                    minHeight: 26,
                                    padding: '2px 10px',
                                    background: '#f7f9fc',
                                    border: `1px solid ${accent}33`,
                                    borderRadius: 6,
                                    fontSize: 13,
                                    color: '#1f2329',
                                    lineHeight: '20px',
                                    wordBreak: 'break-all',
                                }}
                            >
                                {value.pic ? (
                                    <Image
                                        src={value.pic}
                                        width={20}
                                        height={20}
                                        alt=""
                                        preview={false}
                                        style={{objectFit: 'cover', borderRadius: 4, flex: 'none'}}
                                    />
                                ) : null}
                                {value.color ? (
                                    <span
                                        aria-label={`色值 ${value.color}`}
                                        style={{
                                            width: 12,
                                            height: 12,
                                            borderRadius: '50%',
                                            background: value.color,
                                            border: '1px solid rgba(0, 0, 0, 0.12)',
                                            flex: 'none',
                                        }}
                                    />
                                ) : null}
                                <span>{value.value}</span>
                                {priceText(value.price) ? (
                                    <span style={{fontSize: 12, color: '#fa8c16', fontWeight: 500}}>
                                        {priceText(value.price)}
                                    </span>
                                ) : null}
                            </span>
                        )) : (
                            <span style={{fontSize: 12, color: '#b0b8c4', lineHeight: '26px'}}>未填写属性值</span>
                        )}
                    </div>
                </div>
            ))}
        </div>
    );
}

/** 子模块标题：彩色圆点 + 名称 + 说明 */
function AttrBlock({
    title,
    description,
    color,
    children,
}: {
    title: string;
    description: string;
    color: string;
    children: ReactNode;
}) {
    return (
        <div style={{marginBottom: 18}}>
            <div style={{display: 'flex', alignItems: 'center', gap: 8, marginBottom: 6}}>
                <span style={{
                    width: 6,
                    height: 6,
                    borderRadius: '50%',
                    background: color,
                    boxShadow: `0 0 0 3px ${color}22`,
                    flex: 'none',
                }}/>
                <span style={{fontSize: 13.5, fontWeight: 600, color: '#1f2329'}}>{title}</span>
                <span style={{fontSize: 12, color: '#98a2b3'}}>{description}</span>
            </div>
            {children}
        </div>
    );
}

export function ProductDetailDrawer({
    open,
    detail,
    categoryLabel,
    brandLabel,
    onClose,
    onEdit,
}: ProductDetailDrawerProps) {
    const {token} = antdTheme.useToken();
    const item = detail?.item;
    const contentRef = useRef<HTMLDivElement>(null);
    const [activeSection, setActiveSection] = useState<DetailSectionKey>('basic');

    const attrRows = useMemo(() => detail?.attr_list ?? [], [detail]);
    const skuRows = useMemo(() => detail?.product_list ?? [], [detail]);
    const galleryRows = useMemo(() => detail?.img_list ?? [], [detail]);
    const hasDesc = Boolean(item?.productDesc);
    const [cardGroupName, setCardGroupName] = useState('');

    // 卡密商品：展示绑定的卡券分组名称
    useEffect(() => {
        if (!open || !item || item.productType !== 3) {
            setCardGroupName('');
            return undefined;
        }
        let cancelled = false;
        listECardGroups({})
            .then((page) => {
                if (cancelled) return;
                const group = page.rows.find((row) => row.groupId === item.cardGroupId);
                setCardGroupName(group?.groupName || (item.cardGroupId ? `#${item.cardGroupId}` : '未绑定'));
            })
            .catch(() => {
                if (!cancelled) setCardGroupName(item.cardGroupId ? `#${item.cardGroupId}` : '未绑定');
            });
        return () => {
            cancelled = true;
        };
    }, [open, item]);

    const sections = useMemo(() => {
        const list: Array<{key: DetailSectionKey; label: string}> = [
            {key: 'basic', label: '基本信息'},
            {key: 'attrs', label: '属性与规格'},
            {key: 'sku', label: '规格 SKU'},
        ];
        if (galleryRows.length > 0) list.push({key: 'gallery', label: '商品相册'});
        if (hasDesc) list.push({key: 'desc', label: '商品详情'});
        return list;
    }, [galleryRows.length, hasDesc]);

    // 抽屉打开时监听滚动，联动顶部锚点高亮
    useEffect(() => {
        if (!open) return undefined;
        setActiveSection('basic');
        const scroller = contentRef.current?.closest('.ant-drawer-body') as HTMLElement | null;
        if (!scroller) return undefined;
        const onScroll = () => {
            // 滚动到底部时最后一个分区无法顶到视口上方，直接高亮最后一项
            if (scroller.scrollTop + scroller.clientHeight >= scroller.scrollHeight - 4) {
                setActiveSection(sections[sections.length - 1]?.key ?? 'basic');
                return;
            }
            const threshold = scroller.getBoundingClientRect().top + 76;
            let current: DetailSectionKey = 'basic';
            for (const section of sections) {
                const el = document.getElementById(sectionId(section.key));
                if (el && el.getBoundingClientRect().top <= threshold) current = section.key;
            }
            setActiveSection(current);
        };
        onScroll();
        scroller.addEventListener('scroll', onScroll, {passive: true});
        return () => scroller.removeEventListener('scroll', onScroll);
    }, [open, sections]);

    const jumpToSection = (key: DetailSectionKey) => {
        setActiveSection(key);
        document.getElementById(sectionId(key))?.scrollIntoView({behavior: 'smooth', block: 'start'});
    };

    const skuColumns: ColumnsType<ProductSkuRecord> = [
        {
            title: '规格值',
            dataIndex: 'skuValue',
            render: (value?: string) => {
                const parts = (value || '').split(/[;；]/).map((part) => part.trim()).filter(Boolean);
                if (!parts.length) return '-';
                return (
                    <span style={{display: 'inline-flex', flexWrap: 'wrap', gap: 6}}>
                        {parts.map((part, idx) => (
                            <Tag key={`${part}-${idx}`} style={{marginInlineEnd: 0}}>{part}</Tag>
                        ))}
                    </span>
                );
            },
        },
        {title: '规格货号', dataIndex: 'skuSn', width: 160, render: (value?: string) => value || '-'},
        {
            title: '规格售价',
            dataIndex: 'skuPrice',
            width: 130,
            render: (value?: number | null) => (
                <span style={{color: token.colorPrimary, fontWeight: 600}}>{money(value)}</span>
            ),
        },
        {
            title: '规格库存',
            dataIndex: 'skuStock',
            width: 110,
            render: (value?: number | null) => (
                <span style={{color: !value ? '#b0b8c4' : '#1f2329'}}>{value ?? 0}</span>
            ),
        },
    ];

    const check = CHECK_STATUS_TEXT[item?.checkStatus ?? 0] ?? {text: '未知', color: 'default'};
    const productTypeText = PRODUCT_TYPE_TEXT[item?.productType ?? 1] ?? '普通商品';

    const infoItems: Array<{label: string; value: ReactNode; span?: boolean}> = item ? [
        {label: '商品 ID', value: item.productId ?? '-'},
        {label: '商品货号', value: item.productSn || '-'},
        {label: '商品分类', value: categoryLabel || '-'},
        {label: '商品品牌', value: brandLabel || '-'},
        {label: '商品类型', value: productTypeText},
        ...(item.productType === 3 ? [{label: '卡券分组', value: cardGroupName || '-'}] : []),
        {label: '排序', value: item.sortOrder ?? '-'},
        {label: '是否免邮', value: item.freeShipping === 1 ? '免邮' : '买家承担运费'},
        {label: '商品重量', value: item.productWeight != null ? `${item.productWeight} kg` : '-'},
        {label: '支持退货', value: item.isSupportReturn === 1 ? '支持' : '不支持'},
        {label: '货到付款', value: item.isSupportCod === 1 ? '支持' : '不支持'},
        {label: '积分抵扣', value: item.integral ?? '-'},
        {
            label: '促销活动',
            value: item.isPromote === 1
                ? `${money(item.promotePrice)}（${formatUnixTime(item.promoteStartDate)} ~ ${formatUnixTime(item.promoteEndDate)}）`
                : '未开启',
        },
        {label: '关键词', value: item.keywords || '-', span: true},
        {label: '添加时间', value: formatUnixTime(item.addTime)},
        {label: '最后更新', value: formatUnixTime(item.lastUpdate)},
        {label: '审核备注', value: item.checkReason || '-', span: true},
        {label: '商品简介', value: item.productBrief || '-', span: true},
    ] : [];

    const attrBlocks = [
        {type: 0, label: '商品属性', description: '用于筛选与详情展示的普通属性', color: token.colorPrimary},
        {type: 1, label: '商品规格', description: '规格值组合生成下方 SKU 明细', color: '#fa8c16'},
        {type: 2, label: '附加规格', description: '可按需加价选购的额外选项', color: '#13c2c2'},
    ];

    const gridCellStyle: CSSProperties = {
        display: 'flex',
        flexDirection: 'column',
        gap: 4,
        minWidth: 0,
    };

    return (
        <Drawer
            title={(
                <div style={{display: 'flex', alignItems: 'baseline', gap: 10, lineHeight: 1.3}}>
                    <span style={{fontSize: 16, fontWeight: 600, color: '#1f2329'}}>商品详情</span>
                    <span style={{fontSize: 12, fontWeight: 400, color: '#8c95a3'}}>
                        {item?.productId
                            ? `${item.productName || '未命名商品'} · ID ${item.productId}`
                            : '查看商品信息'}
                    </span>
                </div>
            )}
            width={960}
            open={open}
            onClose={onClose}
            destroyOnHidden
            extra={onEdit && item ? (
                <Button type="primary" icon={<EditOutlined/>} onClick={onEdit}>编辑商品</Button>
            ) : undefined}
            styles={{body: {padding: 0, background: '#f3f5f8'}}}
        >
            {item ? (
                <div ref={contentRef} style={{padding: '16px 20px 28px'}}>
                    {/* 概览卡片：主图 + 标题标签 + 价格指标 */}
                    <div style={{
                        background: '#fff',
                        border: '1px solid #e8ecf2',
                        borderRadius: 10,
                        boxShadow: '0 1px 2px rgba(15, 23, 42, 0.04)',
                        padding: 20,
                        marginBottom: 16,
                    }}>
                        <div style={{display: 'flex', gap: 20}}>
                            <div style={{flex: 'none'}}>
                                {item.picUrl ? (
                                    <Image
                                        src={item.picUrl}
                                        width={140}
                                        height={140}
                                        alt=""
                                        style={{objectFit: 'cover', borderRadius: 10, border: '1px solid #eef1f5'}}
                                    />
                                ) : (
                                    <div style={{
                                        width: 140,
                                        height: 140,
                                        borderRadius: 10,
                                        border: '1px dashed #dfe5ee',
                                        background: '#f7f9fc',
                                        display: 'flex',
                                        flexDirection: 'column',
                                        alignItems: 'center',
                                        justifyContent: 'center',
                                        gap: 6,
                                        color: '#b0b8c4',
                                        fontSize: 12,
                                    }}>
                                        <PictureOutlined style={{fontSize: 24}}/>
                                        暂无主图
                                    </div>
                                )}
                            </div>
                            <div style={{flex: 1, minWidth: 0}}>
                                <div style={{
                                    display: 'flex',
                                    alignItems: 'center',
                                    gap: 8,
                                    flexWrap: 'wrap',
                                    marginBottom: 8,
                                }}>
                                    <span style={{
                                        fontSize: 17,
                                        fontWeight: 600,
                                        color: '#1f2329',
                                        wordBreak: 'break-all',
                                    }}>{item.productName || '未命名商品'}</span>
                                    <Tag color={item.productStatus === 1 ? 'success' : 'default'}>
                                        {item.productStatus === 1 ? '上架中' : '已下架'}
                                    </Tag>
                                    <Tag color={check.color}>{check.text}</Tag>
                                    {item.isBest === 1 ? <Tag color="gold">推荐</Tag> : null}
                                    {item.isNew === 1 ? <Tag color="blue">新品</Tag> : null}
                                    {item.isHot === 1 ? <Tag color="volcano">热卖</Tag> : null}
                                </div>
                                <div style={{
                                    display: 'flex',
                                    gap: 14,
                                    flexWrap: 'wrap',
                                    fontSize: 12,
                                    color: '#8c95a3',
                                    marginBottom: 12,
                                }}>
                                    <span>货号 {item.productSn || '-'}</span>
                                    <span>类型 {productTypeText}</span>
                                    <span>分类 {categoryLabel || '-'}</span>
                                    <span>品牌 {brandLabel || '-'}</span>
                                </div>
                                <div style={{
                                    display: 'flex',
                                    alignItems: 'baseline',
                                    gap: 12,
                                    flexWrap: 'wrap',
                                    marginBottom: 14,
                                }}>
                                    <span style={{
                                        fontSize: 24,
                                        fontWeight: 600,
                                        color: token.colorPrimary,
                                        lineHeight: 1,
                                    }}>{money(item.productPrice)}</span>
                                    {item.marketPrice != null ? (
                                        <span style={{fontSize: 13, color: '#98a2b3'}}>
                                            市场价 <span style={{textDecoration: 'line-through'}}>{money(item.marketPrice)}</span>
                                        </span>
                                    ) : null}
                                </div>
                                <div style={{
                                    display: 'grid',
                                    gridTemplateColumns: 'repeat(3, minmax(0, 1fr))',
                                    gap: 10,
                                }}>
                                    {[
                                        {label: '商品库存', value: item.productStock ?? 0},
                                        {label: '累计销量', value: item.virtualSales ?? 0},
                                        {
                                            label: '商品重量',
                                            value: item.productWeight != null ? `${item.productWeight} kg` : '-',
                                        },
                                    ].map((metric) => (
                                        <div
                                            key={metric.label}
                                            style={{
                                                background: '#f7f9fc',
                                                borderRadius: 8,
                                                padding: '8px 12px',
                                            }}
                                        >
                                            <div style={{fontSize: 12, color: '#8c95a3', marginBottom: 2}}>
                                                {metric.label}
                                            </div>
                                            <div style={{fontSize: 16, fontWeight: 600, color: '#1f2329'}}>
                                                {metric.value}
                                            </div>
                                        </div>
                                    ))}
                                </div>
                            </div>
                        </div>
                        {item.productBrief ? (
                            <div style={{
                                marginTop: 16,
                                padding: '10px 14px',
                                background: '#f7f9fc',
                                borderRadius: 8,
                                fontSize: 13,
                                lineHeight: 1.7,
                                color: '#4e5969',
                                whiteSpace: 'pre-wrap',
                                wordBreak: 'break-all',
                            }}>
                                <span style={{color: '#8c95a3', marginRight: 8}}>商品简介</span>
                                {item.productBrief}
                            </div>
                        ) : null}
                    </div>

                    {/* 锚点导航：随滚动高亮当前分区 */}
                    <div style={{
                        position: 'sticky',
                        top: 0,
                        zIndex: 10,
                        display: 'flex',
                        alignItems: 'center',
                        gap: 8,
                        flexWrap: 'wrap',
                        margin: '0 -20px 16px',
                        padding: '10px 20px',
                        background: 'rgba(243, 245, 248, 0.94)',
                        backdropFilter: 'blur(6px)',
                        borderBottom: '1px solid #e6eaf0',
                    }}>
                        {sections.map((section, idx) => {
                            const isActive = activeSection === section.key;
                            return (
                                <button
                                    key={section.key}
                                    type="button"
                                    onClick={() => jumpToSection(section.key)}
                                    style={{
                                        display: 'inline-flex',
                                        alignItems: 'center',
                                        gap: 6,
                                        height: 30,
                                        padding: '0 12px',
                                        borderRadius: 15,
                                        border: isActive
                                            ? `1px solid ${token.colorPrimaryBorder}`
                                            : '1px solid #e5e9f0',
                                        background: isActive ? token.colorPrimaryBg : '#fff',
                                        color: isActive ? token.colorPrimary : '#4e5969',
                                        fontSize: 13,
                                        fontWeight: isActive ? 600 : 400,
                                        cursor: 'pointer',
                                        transition: 'all 0.2s',
                                    }}
                                >
                                    <span style={{
                                        width: 18,
                                        height: 18,
                                        borderRadius: '50%',
                                        display: 'inline-flex',
                                        alignItems: 'center',
                                        justifyContent: 'center',
                                        fontSize: 11,
                                        background: isActive ? token.colorPrimary : '#f0f2f5',
                                        color: isActive ? '#fff' : '#8c95a3',
                                    }}>{idx + 1}</span>
                                    {section.label}
                                </button>
                            );
                        })}
                    </div>

                    <DetailSection sectionKey="basic" title="基本信息" description="商品资料、营销与配送设置">
                        <div style={{
                            display: 'grid',
                            gridTemplateColumns: 'repeat(2, minmax(0, 1fr))',
                            gap: '14px 24px',
                        }}>
                            {infoItems.map((info) => (
                                <div
                                    key={info.label}
                                    style={{
                                        ...gridCellStyle,
                                        gridColumn: info.span ? '1 / -1' : undefined,
                                        paddingBottom: 12,
                                        borderBottom: '1px dashed #eef1f5',
                                    }}
                                >
                                    <span style={{fontSize: 12, color: '#8c95a3'}}>{info.label}</span>
                                    <span style={{
                                        fontSize: 13,
                                        color: '#1f2329',
                                        lineHeight: 1.6,
                                        wordBreak: 'break-all',
                                        whiteSpace: 'pre-wrap',
                                    }}>{info.value}</span>
                                </div>
                            ))}
                        </div>
                    </DetailSection>

                    <DetailSection
                        sectionKey="attrs"
                        title="属性与规格"
                        description="商品属性、规格与附加规格"
                        count={attrRows.length}
                    >
                        {attrBlocks.map((block, blockIdx) => (
                            <div
                                key={block.type}
                                style={{
                                    marginBottom: blockIdx === attrBlocks.length - 1 ? 0 : 18,
                                    paddingBottom: blockIdx === attrBlocks.length - 1 ? 0 : 4,
                                    borderBottom: blockIdx === attrBlocks.length - 1 ? 'none' : '1px solid #eef1f5',
                                }}
                            >
                                <AttrBlock title={block.label} description={block.description} color={block.color}>
                                    <AttrGroupRows
                                        groups={groupAttributes(attrRows, block.type)}
                                        accent={block.color}
                                    />
                                </AttrBlock>
                            </div>
                        ))}
                    </DetailSection>

                    <DetailSection
                        sectionKey="sku"
                        title="规格 SKU"
                        description="按规格组合维护的售价与库存"
                        count={skuRows.length}
                    >
                        {skuRows.length ? (
                            <Table<ProductSkuRecord>
                                rowKey={(row, index) => row.skuId ?? `${row.skuValue || 'sku'}-${index}`}
                                size="small"
                                pagination={false}
                                columns={skuColumns}
                                dataSource={skuRows}
                            />
                        ) : (
                            <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无规格 SKU" style={{margin: '4px 0'}}/>
                        )}
                    </DetailSection>

                    {galleryRows.length ? (
                        <DetailSection
                            sectionKey="gallery"
                            title="商品相册"
                            description="点击图片可放大预览"
                            count={galleryRows.length}
                        >
                            <Image.PreviewGroup>
                                <div style={{display: 'flex', gap: 12, flexWrap: 'wrap'}}>
                                    {galleryRows.map((img, index) => (
                                        <Image
                                            key={img.picId ?? index}
                                            src={img.picUrl}
                                            width={110}
                                            height={110}
                                            alt={img.picDesc || `商品相册${index + 1}`}
                                            style={{objectFit: 'cover', borderRadius: 8, border: '1px solid #eef1f5'}}
                                        />
                                    ))}
                                </div>
                            </Image.PreviewGroup>
                        </DetailSection>
                    ) : null}

                    {hasDesc ? (
                        <DetailSection
                            sectionKey="desc"
                            title="商品详情"
                            description="详情内容以沙箱方式展示，不支持脚本执行"
                        >
                            <div style={{
                                border: '1px solid #eef1f5',
                                borderRadius: 8,
                                overflow: 'hidden',
                                background: '#fff',
                            }}>
                                <iframe
                                    title="商品详情"
                                    sandbox=""
                                    srcDoc={item.productDesc}
                                    style={{display: 'block', width: '100%', minHeight: 420, border: 'none'}}
                                />
                            </div>
                        </DetailSection>
                    ) : null}
                </div>
            ) : null}
        </Drawer>
    );
}
