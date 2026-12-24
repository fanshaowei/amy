import {ShoppingOutlined} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {
    AuditOutlined,
    CopyOutlined,
    DeleteOutlined,
    DownOutlined,
    EditOutlined,
    PlusOutlined,
    ReloadOutlined
} from '@ant-design/icons';
import {ModalForm, PageContainer, ProFormRadio, ProFormTextArea, ProTable} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import {useAccess} from '@umijs/max';
import {App, Button, Dropdown, Image, Space, Switch, Tag} from 'antd';
import type {MenuProps} from 'antd';
import {useCallback, useEffect, useMemo, useRef, useState} from 'react';
import {PermissionButton} from '@/components/PermissionButton';
import {buildTree} from '@/utils/tree';
import {getAllCategories} from '@/services/shop/category';
import {searchBrands} from '@/services/shop/brand';
import {formatUnixTime} from '@/services/shop/common';
import type {SelectOption} from '@/services/shop/common';
import {
    auditProduct,
    batchProducts,
    copyProduct,
    deleteProduct,
    getProductDetail,
    getProductWaitingCheckedCount,
    listProducts,
    recycleProduct,
    updateProductField
} from '@/services/shop/product';
import type {ProductDetail, ProductRecord} from '@/services/shop/product';
import {buildCategoryOptions} from '../../shared';
import {ProductDetailDrawer} from './ProductDetailDrawer';
import {ProductForm} from './ProductForm';

const money = (value?: number | null) => (value == null ? '-' : `¥${Number(value).toFixed(2)}`);

const THUMB_STYLE: React.CSSProperties = {
    width: 44,
    height: 44,
    flex: '0 0 44px',
    borderRadius: 4,
    objectFit: 'cover',
    background: '#f5f5f5',
};

/**
 * 商品缩略图：图片加载失败（文件服务未启动 / 外链失效）时展示占位块，
 * 且 alt 留空——否则浏览器会把 alt 文本（商品名）画在图片位置，
 * 紧挨着右侧商品名链接就会出现「一行两个商品名」。
 */
function ProductThumb({src}: {src?: string}) {
    const [failed, setFailed] = useState(false);
    if (!src || failed) {
        return (
            <div style={{...THUMB_STYLE, display: 'flex', alignItems: 'center', justifyContent: 'center',
                color: '#bfbfbf', fontSize: 12}}>
                无图
            </div>
        );
    }
    return (
        <Image src={src} width={44} height={44} alt="" preview={false} style={THUMB_STYLE}
               onError={() => setFailed(true)}/>
    );
}

const CHECK_STATUS: Record<number, {text: string; color: string}> = {
    0: {text: '待审核', color: 'warning'},
    1: {text: '审核通过', color: 'success'},
    2: {text: '审核未通过', color: 'error'},
};

export default function ProductPage() {
    const {message, modal} = App.useApp();
    const access = useAccess();
    const can = useCallback((permission: string) => Boolean(access.hasPermission(permission)), [access]);
    const actionRef = useRef<ActionType>();
    const [selected, setSelected] = useState<React.Key[]>([]);
    const [recycle, setRecycle] = useState(false);
    const [formOpen, setFormOpen] = useState(false);
    const [formRecord, setFormRecord] = useState<ProductDetail>();
    const [detailOpen, setDetailOpen] = useState(false);
    const [detail, setDetail] = useState<ProductDetail | null>();
    const [auditTarget, setAuditTarget] = useState<ProductRecord>();
    const [categoryOptions, setCategoryOptions] = useState<SelectOption<number>[]>([]);
    const [brandOptions, setBrandOptions] = useState<SelectOption<number>[]>([]);
    const [waitChecked, setWaitChecked] = useState(0);

    const categoryLabelMap = useMemo(() => new Map(categoryOptions.map((item) => [item.value, item.label])), [categoryOptions]);
    const brandLabelMap = useMemo(() => new Map(brandOptions.map((item) => [item.value, item.label])), [brandOptions]);

    const loadOptions = useCallback(async () => {
        const categories = await getAllCategories();
        setCategoryOptions(buildCategoryOptions(buildTree(categories, 'categoryId', 'parentId')));
        const {brandList} = await searchBrands();
        setBrandOptions(
            brandList.filter((brand) => brand.brandId != null)
                .map((brand) => ({label: brand.brandName, value: brand.brandId as number}))
        );
    }, []);

    const refreshWaitChecked = useCallback(() => {
        void getProductWaitingCheckedCount().then((count) => setWaitChecked(count || 0)).catch(() => undefined);
    }, []);

    useEffect(() => {
        void loadOptions();
        refreshWaitChecked();
    }, [loadOptions, refreshWaitChecked]);

    useEffect(() => {
        actionRef.current?.reload();
    }, [recycle]);

    const openCreate = () => {
        setFormRecord(undefined);
        setFormOpen(true);
    };

    const openEdit = async (record: ProductRecord) => {
        const data = await getProductDetail(record.productId!);
        setFormRecord(data || undefined);
        setFormOpen(true);
    };

    const openDetail = async (record: ProductRecord) => {
        const data = await getProductDetail(record.productId!);
        setDetail(data);
        setDetailOpen(true);
    };

    const handleMore = async (key: string, record: ProductRecord) => {
        const productId = record.productId!;
        if (key === 'copy') {
            modal.confirm({
                title: `复制商品「${record.productName || ''}」？`,
                content: '将复制商品主信息、规格 SKU 与商品属性，生成一个新的下架商品（不带库存）。',
                onOk: async () => {
                    const newId = await copyProduct(productId);
                    message.success(`复制成功，新商品 ID：${newId}`);
                    actionRef.current?.reload();
                    refreshWaitChecked();
                },
            });
            return;
        }
        if (key === 'audit') {
            setAuditTarget(record);
            return;
        }
        if (key === 'toggle') {
            const next = record.productStatus === 1 ? 0 : 1;
            await updateProductField(productId, 'product_status', String(next));
            message.success(next === 1 ? '商品已上架' : '商品已下架');
            actionRef.current?.reload();
            return;
        }
        if (key === 'del') {
            modal.confirm({
                title: `将商品「${record.productName || ''}」移入回收站？`,
                content: '移入回收站后前台不再展示，可在回收站中恢复。',
                okButtonProps: {danger: true},
                onOk: async () => {
                    await deleteProduct(productId);
                    message.success('已移入回收站');
                    actionRef.current?.reload();
                    refreshWaitChecked();
                },
            });
            return;
        }
        if (key === 'restore') {
            modal.confirm({
                title: `恢复商品「${record.productName || ''}」？`,
                content: '恢复后商品回到正常商品列表（不会自动上架）。',
                onOk: async () => {
                    await recycleProduct(productId);
                    message.success('商品已恢复');
                    actionRef.current?.reload();
                    refreshWaitChecked();
                },
            });
        }
    };

    const buildMoreItems = (record: ProductRecord): NonNullable<MenuProps['items']> => {
        const items: NonNullable<MenuProps['items']> = [];
        if (!recycle) {
            if (can('shop:product:add')) {
                items.push({key: 'copy', icon: <CopyOutlined/>, label: '复制商品'});
            }
            if (can('shop:product:edit')) {
                items.push({key: 'audit', icon: <AuditOutlined/>, label: '审核'});
                items.push({key: 'toggle', label: record.productStatus === 1 ? '下架商品' : '上架商品'});
            }
            if (can('shop:product:remove')) {
                if (items.length) items.push({type: 'divider'});
                items.push({key: 'del', danger: true, icon: <DeleteOutlined/>, label: '移入回收站'});
            }
        } else if (can('shop:product:remove')) {
            items.push({key: 'restore', icon: <ReloadOutlined/>, label: '恢复商品'});
        }
        return items;
    };

    const columns: ProColumns<ProductRecord>[] = [
        {title: '关键词', dataIndex: 'keyword', hideInTable: true},
        {title: 'ID', dataIndex: 'productId', search: false, width: 64},
        {
            title: '商品',
            dataIndex: 'productName',
            search: false,
            width: 260,
            render: (_, record) => (
                <Space size={8} align="center" style={{minWidth: 0}}>
                    <ProductThumb src={record.picUrl}/>
                    <a onClick={() => void openDetail(record)} style={{wordBreak: 'break-all'}}>{record.productName}</a>
                </Space>
            ),
        },
        {
            title: '分类',
            dataIndex: 'categoryId',
            valueType: 'select',
            width: 140,
            fieldProps: {options: categoryOptions, showSearch: true, placeholder: '全部分类'},
            render: (_, record) => record.categoryId != null ? (categoryLabelMap.get(record.categoryId) || '-') : '-',
        },
        {
            title: '品牌',
            dataIndex: 'brandId',
            valueType: 'select',
            width: 120,
            fieldProps: {options: brandOptions, showSearch: true, placeholder: '全部品牌'},
            render: (_, record) => record.brandId != null
                ? (brandLabelMap.get(record.brandId) || record.brandId)
                : '-',
        },
        {title: '售价', dataIndex: 'productPrice', search: false, width: 100, render: (_, record) => money(record.productPrice)},
        {title: '库存', dataIndex: 'productStock', search: false, width: 80},
        {
            title: '上架状态',
            dataIndex: 'productStatus',
            valueType: 'select',
            valueEnum: {'1': {text: '上架'}, '0': {text: '下架'}},
            width: 90,
            render: (_, record) => (
                <Tag color={record.productStatus === 1 ? 'success' : 'default'}>
                    {record.productStatus === 1 ? '上架' : '下架'}
                </Tag>
            ),
        },
        {
            title: '审核状态',
            dataIndex: 'checkStatus',
            valueType: 'select',
            valueEnum: {
                '0': {text: '待审核'},
                '1': {text: '审核通过'},
                '2': {text: '审核未通过'},
            },
            width: 110,
            render: (_, record) => {
                const status = CHECK_STATUS[record.checkStatus ?? 0] ?? {text: '未知', color: 'default'};
                return <Tag color={status.color}>{status.text}</Tag>;
            },
        },
        {title: '排序', dataIndex: 'sortOrder', search: false, width: 70},
        {title: '添加时间', dataIndex: 'addTime', search: false, width: 165, render: (_, record) => formatUnixTime(record.addTime)},
        {
            title: '操作',
            valueType: 'option',
            width: 220,
            fixed: 'right',
            render: (_, record) => {
                const moreItems = buildMoreItems(record);
                return [
                    <PermissionButton key="detail" type="link" size="small" permission="shop:product:query"
                                      onClick={() => void openDetail(record)}>详情</PermissionButton>,
                    !recycle ? (
                        <PermissionButton key="edit" type="link" size="small" icon={<EditOutlined/>}
                                          permission="shop:product:edit"
                                          onClick={() => void openEdit(record)}>编辑</PermissionButton>
                    ) : null,
                    moreItems.length > 0 ? (
                        <Dropdown key="more" menu={{items: moreItems, onClick: ({key}) => void handleMore(key, record)}}>
                            <Button type="link" size="small">更多 <DownOutlined/></Button>
                        </Dropdown>
                    ) : null,
                ];
            },
        },
    ];

    const batchAction = (type: 'del' | 'restore') => {
        const isRestore = type === 'restore';
        modal.confirm({
            title: isRestore
                ? `确认恢复选中的 ${selected.length} 个商品？`
                : `确认将选中的 ${selected.length} 个商品移入回收站？`,
            content: isRestore ? '恢复后商品回到正常商品列表。' : '移入回收站后前台不再展示，可稍后恢复。',
            okButtonProps: isRestore ? undefined : {danger: true},
            onOk: async () => {
                await batchProducts(selected, type);
                message.success(isRestore ? '恢复成功' : '已移入回收站');
                setSelected([]);
                actionRef.current?.reload();
                refreshWaitChecked();
            },
        });
    };

    return (
        <ShopPage
            title="商品管理"
            description="维护商品资料、价格库存、属性规格与上下架审核，支持批量操作与回收站"
            icon={<ShoppingOutlined/>}
            extra={<Tag color="orange" style={{marginInlineEnd: 0}}>待审核 {waitChecked}</Tag>}
        >
            <ProTable<ProductRecord>
                rowKey="productId"
                actionRef={actionRef}
                columns={columns}
                scroll={{x: 1300}}
                rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                request={async (params) => {
                    const {current, pageSize, ...query} = params;
                    const res = await listProducts({
                        ...query,
                        isDelete: recycle ? 1 : 0,
                        pageNum: current,
                        pageSize,
                    });
                    return {data: res.rows, total: res.total, success: true};
                }}
                toolBarRender={() => [
                    <PermissionButton key="add" type="primary" icon={<PlusOutlined/>} permission="shop:product:add"
                                      onClick={openCreate}>新增商品</PermissionButton>,
                    recycle ? (
                        <PermissionButton key="restore" icon={<ReloadOutlined/>} permission="shop:product:edit"
                                          disabled={!selected.length}
                                          onClick={() => batchAction('restore')}>批量恢复</PermissionButton>
                    ) : (
                        <PermissionButton key="del" danger icon={<DeleteOutlined/>} permission="shop:product:edit"
                                          disabled={!selected.length}
                                          onClick={() => batchAction('del')}>批量移入回收站</PermissionButton>
                    ),
                    <Space key="recycle">
                        <Switch checked={recycle} onChange={(checked) => {
                            setRecycle(checked);
                            setSelected([]);
                        }}/>
                        <span>回收站</span>
                    </Space>,
                ]}
            />

            <ProductForm
                open={formOpen}
                record={formRecord}
                categoryOptions={categoryOptions}
                brandOptions={brandOptions}
                onClose={() => setFormOpen(false)}
                onSuccess={() => {
                    setFormOpen(false);
                    actionRef.current?.reload();
                    refreshWaitChecked();
                }}
            />

            <ProductDetailDrawer
                open={detailOpen}
                detail={detail}
                categoryLabel={detail?.item.categoryId != null ? categoryLabelMap.get(detail.item.categoryId) : undefined}
                brandLabel={detail?.item.brandId != null ? brandLabelMap.get(detail.item.brandId) : undefined}
                onEdit={() => {
                    if (!detail?.item) return;
                    setFormRecord(detail);
                    setDetailOpen(false);
                    setFormOpen(true);
                }}
                onClose={() => setDetailOpen(false)}
            />

            <ModalForm<{ checkStatus: number; checkReason?: string }>
                title={`审核商品「${auditTarget?.productName || ''}」`}
                open={Boolean(auditTarget)}
                initialValues={{checkStatus: 1}}
                modalProps={{destroyOnHidden: true, onCancel: () => setAuditTarget(undefined)}}
                onFinish={async (values) => {
                    await auditProduct(auditTarget!.productId!, values.checkStatus, values.checkReason);
                    message.success('审核已提交');
                    setAuditTarget(undefined);
                    actionRef.current?.reload();
                    refreshWaitChecked();
                    return true;
                }}
            >
                <ProFormRadio.Group name="checkStatus" label="审核结果" options={[
                    {label: '审核通过', value: 1},
                    {label: '审核未通过', value: 2},
                ]} rules={[{required: true}]}/>
                <ProFormTextArea name="checkReason" label="审核意见" fieldProps={{rows: 3}}
                                 placeholder="审核未通过时填写原因，便于店铺修改"/>
            </ModalForm>
        </ShopPage>
    );
}
