import {CustomerServiceOutlined} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {DeleteOutlined, EditOutlined, PlusOutlined} from '@ant-design/icons';
import {
    DrawerForm,
    ProFormDigit,
    ProFormItem,
    ProFormRadio,
    ProFormText,
    ProFormTextArea,
    ProTable
} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import {useAccess} from '@umijs/max';
import {App, Button, Image, Input, InputNumber, Popover, Space, Switch, Typography} from 'antd';
import {useRef, useState} from 'react';
import {ImageUpload} from '@/components/ImageUpload';
import {PermissionButton} from '@/components/PermissionButton';
import {YES_NO_OPTIONS} from '@/services/shop/common';
import {
    batchDeleteProductServices,
    createProductService,
    deleteProductService,
    getProductService,
    listProductServices,
    updateProductService,
    updateProductServiceField
} from '@/services/shop/productGroup';
import type {ProductServiceRecord} from '@/services/shop/productGroup';

const EMPTY_FORM: ProductServiceRecord = {
    productServiceName: '',
    productServiceDesc: '',
    sortOrder: 50,
    defaultOn: 1,
    shopId: 0,
};

/** 行内编辑（对应原版 PopForm）：点击文本弹出输入框并保存 */
function InlineEdit({
    value,
    title,
    field,
    id,
    type,
    max,
    extra,
    placeholder,
    canEdit,
    validate,
    onSaved,
}: {
    value?: string | number | null;
    title: string;
    field: string;
    id?: number;
    type: 'text' | 'textarea' | 'number';
    max?: number;
    extra?: string;
    placeholder?: string;
    canEdit: boolean;
    validate?: (val: string) => string | undefined;
    onSaved: () => void;
}) {
    const {message} = App.useApp();
    const [open, setOpen] = useState(false);
    const [val, setVal] = useState(String(value ?? ''));
    const [saving, setSaving] = useState(false);

    const displayText = value === null || value === undefined || value === '' ? '-' : String(value);
    if (!canEdit) return <span>{displayText}</span>;

    const handleOpenChange = (next: boolean) => {
        setOpen(next);
        if (next) setVal(value === null || value === undefined ? '' : String(value));
    };

    const submit = async () => {
        const next = val.trim();
        const err = validate?.(next);
        if (err) {
            message.warning(err);
            return;
        }
        if (next === String(value ?? '')) {
            setOpen(false);
            return;
        }
        setSaving(true);
        try {
            await updateProductServiceField(id!, field, next);
            message.success('修改成功');
            setOpen(false);
            onSaved();
        } finally {
            setSaving(false);
        }
    };

    const control = type === 'textarea' ? (
        <Input.TextArea
            value={val}
            maxLength={max}
            showCount
            autoSize={{minRows: 2, maxRows: 4}}
            onChange={(e) => setVal(e.target.value)}
            placeholder={placeholder}
        />
    ) : type === 'number' ? (
        <InputNumber
            value={val === '' ? null : Number(val)}
            min={0}
            precision={0}
            style={{width: '100%'}}
            onChange={(v) => setVal(v === null || v === undefined ? '' : String(v))}
        />
    ) : (
        <Input
            value={val}
            maxLength={max}
            showCount
            onChange={(e) => setVal(e.target.value)}
            onPressEnter={() => void submit()}
            placeholder={placeholder}
        />
    );

    return (
        <Popover
            open={open}
            trigger="click"
            placement="bottomLeft"
            onOpenChange={handleOpenChange}
            title={title}
            content={(
                <div style={{width: 280}}>
                    {control}
                    {extra ? <div style={{marginTop: 6, color: '#999', fontSize: 12}}>{extra}</div> : null}
                    <Space style={{marginTop: 8, justifyContent: 'flex-end', width: '100%'}}>
                        <Button size="small" onClick={() => setOpen(false)}>取消</Button>
                        <Button size="small" type="primary" loading={saving} onClick={() => void submit()}>确定</Button>
                    </Space>
                </div>
            )}
        >
            <Typography.Link title={`点击修改${title}`}>{displayText}</Typography.Link>
        </Popover>
    );
}

export default function ProductServicesPage() {
    const {message, modal} = App.useApp();
    const access = useAccess();
    const canEdit = access.hasPermission('shop:productServices:edit');
    const actionRef = useRef<ActionType>();
    const [selected, setSelected] = useState<React.Key[]>([]);
    const [editing, setEditing] = useState<ProductServiceRecord>();
    const [formValues, setFormValues] = useState<ProductServiceRecord>(EMPTY_FORM);
    const [formKey, setFormKey] = useState(0);
    const [open, setOpen] = useState(false);

    const openForm = async (record?: ProductServiceRecord) => {
        let current: ProductServiceRecord = {...EMPTY_FORM};
        if (record?.productServiceId) {
            current = (await getProductService(record.productServiceId)) || record;
        }
        setEditing(current);
        setFormValues(current);
        setFormKey((k) => k + 1);
        setOpen(true);
    };

    const columns: ProColumns<ProductServiceRecord>[] = [
        {
            title: '关键词',
            dataIndex: 'keyword',
            hideInTable: true,
            fieldProps: {placeholder: '输入服务名称'},
        },
        {
            title: '服务名称',
            dataIndex: 'productServiceName',
            search: false,
            width: 300,
            sorter: true,
            render: (_, record) => (
                <InlineEdit
                    id={record.productServiceId}
                    field="product_service_name"
                    title="服务名称"
                    type="textarea"
                    max={100}
                    value={record.productServiceName}
                    canEdit={canEdit}
                    validate={(v) => (v ? undefined : '服务名称不能为空')}
                    onSaved={() => actionRef.current?.reload()}
                />
            ),
        },
        {
            title: '图标',
            dataIndex: 'icoImg',
            search: false,
            width: 120,
            render: (_, record) => record.icoImg
                ? <Image src={record.icoImg} alt="" height={25} preview={false}
                         style={{height: 25, objectFit: 'contain'}}/>
                : '-',
        },
        {
            title: '简介',
            dataIndex: 'productServiceDesc',
            search: false,
            render: (_, record) => (
                <InlineEdit
                    id={record.productServiceId}
                    field="product_service_desc"
                    title="简介"
                    type="text"
                    max={100}
                    value={record.productServiceDesc}
                    canEdit={canEdit}
                    onSaved={() => actionRef.current?.reload()}
                />
            ),
        },
        {
            title: '默认显示',
            dataIndex: 'defaultOn',
            search: false,
            width: 100,
            sorter: true,
            render: (_, record) => (
                <Switch
                    checked={record.defaultOn === 1}
                    disabled={!canEdit}
                    onChange={async (checked) => {
                        await updateProductServiceField(record.productServiceId!, 'default_on', checked ? '1' : '0');
                        message.success(checked ? '已设为默认显示' : '已取消默认显示');
                        actionRef.current?.reload();
                    }}
                />
            ),
        },
        {
            title: '排序',
            dataIndex: 'sortOrder',
            search: false,
            width: 110,
            sorter: true,
            render: (_, record) => (
                <InlineEdit
                    id={record.productServiceId}
                    field="sort_order"
                    title="排序"
                    type="number"
                    value={record.sortOrder}
                    extra="默认值为50，数值越小，排序越靠前"
                    canEdit={canEdit}
                    validate={(v) => (/^\d+$/.test(v) ? undefined : '请输入非负整数')}
                    onSaved={() => actionRef.current?.reload()}
                />
            ),
        },
        {
            title: '操作',
            valueType: 'option',
            width: 150,
            fixed: 'right',
            render: (_, record) => [
                <PermissionButton key="edit" type="link" size="small" icon={<EditOutlined/>}
                                  permission="shop:productServices:edit"
                                  onClick={() => void openForm(record)}>编辑</PermissionButton>,
                <PermissionButton key="del" type="link" danger size="small" icon={<DeleteOutlined/>}
                                  permission="shop:productServices:remove"
                                  onClick={() => modal.confirm({
                                      title: `确认删除商品服务「${record.productServiceName || record.productServiceId}」？`,
                                      onOk: async () => {
                                          await deleteProductService(record.productServiceId!);
                                          message.success('删除成功');
                                          actionRef.current?.reload();
                                      },
                                  })}>删除</PermissionButton>,
            ],
        },
    ];

    return (
        <ShopPage title="商品服务" description="维护商品服务项、图标与默认显示状态" icon={<CustomerServiceOutlined/>}>
            <ProTable<ProductServiceRecord>
                rowKey="productServiceId"
                actionRef={actionRef}
                columns={columns}
                search={{labelWidth: 'auto'}}
                pagination={{defaultPageSize: 10, showSizeChanger: true}}
                rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                request={async (params, sort) => {
                    const res = await listProductServices({
                        keyword: String(params.keyword ?? '').trim() || undefined,
                    });
                    let rows = res.rows;
                    const sortKey = Object.keys(sort ?? {}).find((k) => sort?.[k]);
                    const order = sortKey ? sort?.[sortKey] : undefined;
                    if (sortKey && order) {
                        rows = [...rows].sort((a, b) => {
                            const av = (a as unknown as Record<string, unknown>)[sortKey];
                            const bv = (b as unknown as Record<string, unknown>)[sortKey];
                            const diff = typeof av === 'number' && typeof bv === 'number'
                                ? av - bv
                                : String(av ?? '').localeCompare(String(bv ?? ''), 'zh-CN');
                            return order === 'ascend' ? diff : -diff;
                        });
                    }
                    // 后端一次返回全部，前端按页码切片实现分页
                    const current = Number(params.current) || 1;
                    const pageSize = Number(params.pageSize) || 10;
                    const start = (current - 1) * pageSize;
                    return {
                        data: rows.slice(start, start + pageSize),
                        total: rows.length,
                        success: true,
                    };
                }}
                toolBarRender={() => [
                    <PermissionButton key="add" type="primary" icon={<PlusOutlined/>}
                                      permission="shop:productServices:add"
                                      onClick={() => void openForm()}>添加商品服务</PermissionButton>,
                    <PermissionButton key="batch" danger icon={<DeleteOutlined/>}
                                      permission="shop:productServices:remove" disabled={!selected.length}
                                      onClick={() => modal.confirm({
                                          title: '您确认要批量删除所选数据吗？',
                                          onOk: async () => {
                                              await batchDeleteProductServices(selected);
                                              message.success('删除成功');
                                              setSelected([]);
                                              actionRef.current?.reload();
                                          },
                                      })}>批量删除</PermissionButton>,
                    selected.length > 0 ? (
                        <span key="selected" style={{color: '#666'}}>
                            已选择：<b>{selected.length}</b> 项
                        </span>
                    ) : null,
                ]}
            />

            <DrawerForm<ProductServiceRecord>
                key={formKey}
                title={editing?.productServiceId ? '编辑商品服务' : '添加商品服务'}
                open={open}
                width={600}
                initialValues={formValues}
                drawerProps={{destroyOnHidden: true, onClose: () => setOpen(false)}}
                onFinish={async (values) => {
                    const payload: ProductServiceRecord = {
                        ...editing,
                        ...values,
                        icoImg: values.icoImg ?? '',
                    };
                    if (editing?.productServiceId) {
                        await updateProductService(payload);
                    } else {
                        await createProductService(payload);
                    }
                    message.success(editing?.productServiceId ? '修改成功' : '添加成功');
                    setOpen(false);
                    actionRef.current?.reload();
                    return true;
                }}
            >
                <ProFormText
                    name="productServiceName"
                    label="名称"
                    rules={[{required: true, message: '名称不能为空!'}]}
                    fieldProps={{maxLength: 100}}
                />
                <ProFormTextArea
                    name="productServiceDesc"
                    label="简介"
                    fieldProps={{rows: 2, maxLength: 100, placeholder: '请输入简介'}}
                />
                <ProFormItem
                    name="icoImg"
                    label="图标"
                    extra="请统一上传比例为2:1的图片，宽200px，高100px（高清）"
                >
                    <ImageUpload size={88} fit="contain" clearable/>
                </ProFormItem>
                <ProFormDigit
                    name="sortOrder"
                    label="排序"
                    min={0}
                    fieldProps={{precision: 0}}
                    extra="默认值为50，数值越小，排序越靠前"
                />
                <ProFormRadio.Group name="defaultOn" label="是否默认" options={YES_NO_OPTIONS}/>
            </DrawerForm>
        </ShopPage>
    );
}
