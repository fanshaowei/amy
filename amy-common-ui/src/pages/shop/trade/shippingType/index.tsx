import {EnvironmentOutlined} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {DeleteOutlined, EditOutlined, PlusOutlined} from '@ant-design/icons';
import {
    ModalForm,
    ProFormDigit,
    ProFormRadio,
    ProFormText,
    ProFormTextArea,
    ProTable
} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import {App, Switch} from 'antd';
import {useRef, useState} from 'react';
import {PermissionButton} from '@/components/PermissionButton';
import {YES_NO_OPTIONS} from '@/services/shop/common';
import {
    batchDeleteShippingTypes,
    createShippingType,
    deleteShippingType,
    getShippingType,
    listShippingTypes,
    updateShippingType,
    updateShippingTypeField
} from '@/services/shop/shipping';
import type {ShippingTypeRecord} from '@/services/shop/shipping';

export default function ShippingTypePage() {
    const {message, modal} = App.useApp();
    const actionRef = useRef<ActionType>();
    const [selected, setSelected] = useState<React.Key[]>([]);
    const [editing, setEditing] = useState<ShippingTypeRecord>();
    const [open, setOpen] = useState(false);

    const openForm = async (record?: ShippingTypeRecord) => {
        if (record?.shippingTypeId) {
            setEditing((await getShippingType(record.shippingTypeId)) || record);
        } else {
            setEditing({
                shippingTypeName: '',
                sortOrder: 0,
                isSupportCod: 0,
                shopId: 0,
                shippingTypeDesc: '',
                shippingTimeDesc: ''
            });
        }
        setOpen(true);
    };

    const columns: ProColumns<ShippingTypeRecord>[] = [
        {title: '关键词', dataIndex: 'keyword', hideInTable: true},
        {title: 'ID', dataIndex: 'shippingTypeId', search: false, width: 70},
        {title: '配送类型名称', dataIndex: 'shippingTypeName', search: false, width: 160},
        {title: '配送说明', dataIndex: 'shippingTypeDesc', search: false, ellipsis: true, render: (_, r) => r.shippingTypeDesc || '-'},
        {title: '时效说明', dataIndex: 'shippingTimeDesc', search: false, ellipsis: true, render: (_, r) => r.shippingTimeDesc || '-'},
        {
            title: '支持货到付款',
            dataIndex: 'isSupportCod',
            search: false,
            width: 120,
            render: (_, record) => (
                <Switch
                    checked={record.isSupportCod === 1}
                    onChange={async (checked) => {
                        await updateShippingTypeField(record.shippingTypeId!, 'is_support_cod', checked ? '1' : '0');
                        message.success(checked ? '已开启货到付款' : '已关闭货到付款');
                        actionRef.current?.reload();
                    }}
                />
            ),
        },
        {title: '排序', dataIndex: 'sortOrder', search: false, width: 80},
        {title: '默认配送方式 ID', dataIndex: 'shippingDefaultId', search: false, width: 120},
        {title: '店铺 ID', dataIndex: 'shopId', search: false, width: 90},
        {
            title: '操作',
            valueType: 'option',
            width: 140,
            fixed: 'right',
            render: (_, record) => [
                <PermissionButton key="edit" type="link" size="small" icon={<EditOutlined/>}
                                  permission="shop:shippingType:edit"
                                  onClick={() => void openForm(record)}>修改</PermissionButton>,
                <PermissionButton key="del" type="link" danger size="small" icon={<DeleteOutlined/>}
                                  permission="shop:shippingType:remove"
                                  onClick={() => modal.confirm({
                                      title: `确认删除配送类型「${record.shippingTypeName || record.shippingTypeId}」？`,
                                      onOk: async () => {
                                          await deleteShippingType(record.shippingTypeId!);
                                          message.success('删除成功');
                                          actionRef.current?.reload();
                                      },
                                  })}>删除</PermissionButton>,
            ],
        },
    ];

    return (
        <ShopPage title="配送类型" description="维护配送方式说明、时效与货到付款支持" icon={<EnvironmentOutlined/>}>
            <ProTable<ShippingTypeRecord>
                rowKey="shippingTypeId"
                actionRef={actionRef}
                columns={columns}
                search={{labelWidth: 'auto'}}
                rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                request={async (params) => {
                    const res = await listShippingTypes({
                        keyword: String(params.keyword ?? '').trim() || undefined,
                        shopId: params.shopId ?? undefined,
                        page: params.current ?? 1,
                        size: params.pageSize ?? 15,
                    });
                    return {data: res.rows, total: res.total, success: true};
                }}
                toolBarRender={() => [
                    <PermissionButton key="add" type="primary" icon={<PlusOutlined/>}
                                      permission="shop:shippingType:add"
                                      onClick={() => void openForm()}>新增配送类型</PermissionButton>,
                    <PermissionButton key="batch" danger icon={<DeleteOutlined/>}
                                      permission="shop:shippingType:remove" disabled={!selected.length}
                                      onClick={() => modal.confirm({
                                          title: `确认删除选中的 ${selected.length} 项配送类型？`,
                                          onOk: async () => {
                                              await batchDeleteShippingTypes(selected);
                                              message.success('删除成功');
                                              setSelected([]);
                                              actionRef.current?.reload();
                                          },
                                      })}>批量删除</PermissionButton>,
                ]}
            />

            <ModalForm<ShippingTypeRecord>
                title={editing?.shippingTypeId ? '修改配送类型' : '新增配送类型'}
                open={open}
                initialValues={editing}
                grid
                modalProps={{destroyOnHidden: true, width: 680, onCancel: () => setOpen(false)}}
                onFinish={async (values) => {
                    const payload: ShippingTypeRecord = {...editing, ...values};
                    if (editing?.shippingTypeId) {
                        await updateShippingType(payload);
                    } else {
                        await createShippingType(payload);
                    }
                    message.success(editing?.shippingTypeId ? '修改成功' : '新增成功');
                    setOpen(false);
                    actionRef.current?.reload();
                    return true;
                }}
            >
                <ProFormText name="shippingTypeName" label="配送类型名称" colProps={{span: 12}}
                             rules={[{required: true, message: '请输入配送类型名称'}]}/>
                <ProFormDigit name="shippingDefaultId" label="默认配送方式 ID" colProps={{span: 12}} min={0}/>
                <ProFormDigit name="sortOrder" label="排序" colProps={{span: 12}} min={0}/>
                <ProFormRadio.Group name="isSupportCod" label="支持货到付款" colProps={{span: 12}} options={YES_NO_OPTIONS}/>
                <ProFormDigit name="shopId" label="店铺 ID" colProps={{span: 12}} min={0}/>
                <ProFormTextArea name="shippingTypeDesc" label="配送说明" colProps={{span: 24}} fieldProps={{rows: 2}}/>
                <ProFormTextArea name="shippingTimeDesc" label="时效说明" colProps={{span: 24}} fieldProps={{rows: 2}}/>
            </ModalForm>
        </ShopPage>
    );
}
