import {FolderOutlined} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {DeleteOutlined, EditOutlined, PlusOutlined} from '@ant-design/icons';
import {
    ModalForm,
    ProFormDigit,
    ProFormText,
    ProFormTextArea,
    ProTable
} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import {App} from 'antd';
import {useRef, useState} from 'react';
import {PermissionButton} from '@/components/PermissionButton';
import {formatUnixTime} from '@/services/shop/common';
import {
    batchDeleteProductGroups,
    createProductGroup,
    deleteProductGroup,
    getProductGroup,
    listProductGroups,
    updateProductGroup
} from '@/services/shop/productGroup';
import type {ProductGroupRecord} from '@/services/shop/productGroup';

export default function ProductGroupPage() {
    const {message, modal} = App.useApp();
    const actionRef = useRef<ActionType>();
    const [selected, setSelected] = useState<React.Key[]>([]);
    const [editing, setEditing] = useState<ProductGroupRecord>();
    const [open, setOpen] = useState(false);

    const openForm = async (record?: ProductGroupRecord) => {
        if (record?.productGroupId) {
            setEditing((await getProductGroup(record.productGroupId)) || record);
        } else {
            setEditing({productGroupName: '', shopId: 0});
        }
        setOpen(true);
    };

    const columns: ProColumns<ProductGroupRecord>[] = [
        {title: '关键词', dataIndex: 'keyword', hideInTable: true},
        {title: 'ID', dataIndex: 'productGroupId', search: false, width: 70},
        {title: '分组名称', dataIndex: 'productGroupName', search: false, width: 180},
        {title: '分组编号', dataIndex: 'productGroupSn', search: false, width: 140, render: (_, r) => r.productGroupSn || '-'},
        {
            title: '分组描述',
            dataIndex: 'productGroupDescription',
            search: false,
            ellipsis: true,
            render: (_, r) => r.productGroupDescription || '-',
        },
        {title: '关联商品 ID', dataIndex: 'productIds', search: false, ellipsis: true, render: (_, r) => r.productIds || '-'},
        {title: '添加时间', dataIndex: 'addTime', search: false, width: 165, render: (_, r) => formatUnixTime(r.addTime)},
        {title: '店铺 ID', dataIndex: 'shopId', search: false, width: 90},
        {
            title: '操作',
            valueType: 'option',
            width: 140,
            fixed: 'right',
            render: (_, record) => [
                <PermissionButton key="edit" type="link" size="small" icon={<EditOutlined/>}
                                  permission="shop:productGroup:edit"
                                  onClick={() => void openForm(record)}>修改</PermissionButton>,
                <PermissionButton key="del" type="link" danger size="small" icon={<DeleteOutlined/>}
                                  permission="shop:productGroup:remove"
                                  onClick={() => modal.confirm({
                                      title: `确认删除商品分组「${record.productGroupName || record.productGroupId}」？`,
                                      onOk: async () => {
                                          await deleteProductGroup(record.productGroupId!);
                                          message.success('删除成功');
                                          actionRef.current?.reload();
                                      },
                                  })}>删除</PermissionButton>,
            ],
        },
    ];

    return (
        <ShopPage title="商品分组" description="按运营场景将商品编组，用于前台分组展示与活动推荐" icon={<FolderOutlined/>}>
            <ProTable<ProductGroupRecord>
                rowKey="productGroupId"
                actionRef={actionRef}
                columns={columns}
                pagination={false}
                search={{labelWidth: 'auto'}}
                rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                request={async (params) => {
                    const res = await listProductGroups({keyword: String(params.keyword ?? '').trim() || undefined});
                    return {data: res.rows, total: res.total, success: true};
                }}
                toolBarRender={() => [
                    <PermissionButton key="add" type="primary" icon={<PlusOutlined/>}
                                      permission="shop:productGroup:add"
                                      onClick={() => void openForm()}>新增分组</PermissionButton>,
                    <PermissionButton key="batch" danger icon={<DeleteOutlined/>}
                                      permission="shop:productGroup:remove" disabled={!selected.length}
                                      onClick={() => modal.confirm({
                                          title: `确认删除选中的 ${selected.length} 个商品分组？`,
                                          onOk: async () => {
                                              await batchDeleteProductGroups(selected);
                                              message.success('删除成功');
                                              setSelected([]);
                                              actionRef.current?.reload();
                                          },
                                      })}>批量删除</PermissionButton>,
                ]}
            />

            <ModalForm<ProductGroupRecord>
                title={editing?.productGroupId ? '修改商品分组' : '新增商品分组'}
                open={open}
                initialValues={editing}
                grid
                modalProps={{destroyOnHidden: true, width: 720, onCancel: () => setOpen(false)}}
                onFinish={async (values) => {
                    const payload: ProductGroupRecord = {...editing, ...values};
                    if (editing?.productGroupId) {
                        await updateProductGroup(payload);
                    } else {
                        await createProductGroup(payload);
                    }
                    message.success(editing?.productGroupId ? '修改成功' : '新增成功');
                    setOpen(false);
                    actionRef.current?.reload();
                    return true;
                }}
            >
                <ProFormText name="productGroupName" label="分组名称" colProps={{span: 12}}
                             rules={[{required: true, message: '请输入分组名称'}]}/>
                <ProFormText name="productGroupSn" label="分组编号" colProps={{span: 12}} placeholder="选填，便于外部识别"/>
                <ProFormDigit name="shopId" label="店铺 ID" colProps={{span: 12}} min={0}/>
                <ProFormText name="productIds" label="关联商品 ID" colProps={{span: 12}} placeholder="多个商品 ID 用英文逗号分隔"/>
                <ProFormTextArea name="productGroupDescription" label="分组描述" colProps={{span: 24}}
                                 fieldProps={{rows: 3}}/>
            </ModalForm>
        </ShopPage>
    );
}
