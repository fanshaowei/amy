import {SendOutlined} from '@ant-design/icons';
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
import {App, Switch, Tag} from 'antd';
import {useRef, useState} from 'react';
import {PermissionButton} from '@/components/PermissionButton';
import {
    batchDeleteLogisticsCompanies,
    createLogisticsCompany,
    deleteLogisticsCompany,
    getLogisticsCompany,
    listLogisticsCompanies,
    updateLogisticsCompany,
    updateLogisticsCompanyField
} from '@/services/shop/shipping';
import type {LogisticsCompanyRecord} from '@/services/shop/shipping';

export default function LogisticsCompanyPage() {
    const {message, modal} = App.useApp();
    const actionRef = useRef<ActionType>();
    const [selected, setSelected] = useState<React.Key[]>([]);
    const [editing, setEditing] = useState<LogisticsCompanyRecord>();
    const [open, setOpen] = useState(false);

    const openForm = async (record?: LogisticsCompanyRecord) => {
        if (record?.logisticsId) {
            setEditing((await getLogisticsCompany(record.logisticsId)) || record);
        } else {
            setEditing({
                logisticsCode: '',
                logisticsName: '',
                logisticsDesc: '',
                sortOrder: 0,
                isShow: 1,
                shopId: 0
            });
        }
        setOpen(true);
    };

    const columns: ProColumns<LogisticsCompanyRecord>[] = [
        {title: '关键词', dataIndex: 'keyword', hideInTable: true},
        {title: 'ID', dataIndex: 'logisticsId', search: false, width: 70},
        {title: '公司编码', dataIndex: 'logisticsCode', search: false, width: 120, render: (_, r) => r.logisticsCode || '-'},
        {title: '物流公司名称', dataIndex: 'logisticsName', search: false, width: 150},
        {title: '描述', dataIndex: 'logisticsDesc', search: false, ellipsis: true, render: (_, r) => r.logisticsDesc || '-'},
        {
            title: '展示',
            dataIndex: 'isShow',
            search: false,
            width: 80,
            render: (_, record) => (
                <Switch
                    checked={record.isShow === 1}
                    onChange={async (checked) => {
                        await updateLogisticsCompanyField(record.logisticsId!, 'is_show', checked ? '1' : '0');
                        message.success(checked ? '已展示' : '已隐藏');
                        actionRef.current?.reload();
                    }}
                />
            ),
        },
        {title: '排序', dataIndex: 'sortOrder', search: false, width: 70},
        {
            title: '接口配置',
            dataIndex: 'customerName',
            search: false,
            width: 110,
            render: (_, r) => (r.customerName || r.customerPwd || r.monthCode || r.sendSite || r.expType || r.apiLogisticsCode)
                ? <Tag color="blue">已配置</Tag>
                : <Tag>未配置</Tag>,
        },
        {title: '店铺 ID', dataIndex: 'shopId', search: false, width: 90},
        {
            title: '操作',
            valueType: 'option',
            width: 140,
            fixed: 'right',
            render: (_, record) => [
                <PermissionButton key="edit" type="link" size="small" icon={<EditOutlined/>}
                                  permission="shop:logistics:edit"
                                  onClick={() => void openForm(record)}>修改</PermissionButton>,
                <PermissionButton key="del" type="link" danger size="small" icon={<DeleteOutlined/>}
                                  permission="shop:logistics:remove"
                                  onClick={() => modal.confirm({
                                      title: `确认删除物流公司「${record.logisticsName || record.logisticsId}」？`,
                                      onOk: async () => {
                                          await deleteLogisticsCompany(record.logisticsId!);
                                          message.success('删除成功');
                                          actionRef.current?.reload();
                                      },
                                  })}>删除</PermissionButton>,
            ],
        },
    ];

    return (
        <ShopPage title="物流公司" description="维护物流公司编码、展示状态与接口配置" icon={<SendOutlined/>}>
            <ProTable<LogisticsCompanyRecord>
                rowKey="logisticsId"
                actionRef={actionRef}
                columns={columns}
                search={{labelWidth: 'auto'}}
                rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                request={async (params) => {
                    const res = await listLogisticsCompanies({
                        keyword: String(params.keyword ?? '').trim() || undefined,
                        shopId: params.shopId ?? undefined,
                        page: params.current ?? 1,
                        size: params.pageSize ?? 15,
                    });
                    return {data: res.rows, total: res.total, success: true};
                }}
                toolBarRender={() => [
                    <PermissionButton key="add" type="primary" icon={<PlusOutlined/>}
                                      permission="shop:logistics:add"
                                      onClick={() => void openForm()}>新增物流公司</PermissionButton>,
                    <PermissionButton key="batch" danger icon={<DeleteOutlined/>}
                                      permission="shop:logistics:remove" disabled={!selected.length}
                                      onClick={() => modal.confirm({
                                          title: `确认删除选中的 ${selected.length} 家物流公司？`,
                                          onOk: async () => {
                                              await batchDeleteLogisticsCompanies(selected);
                                              message.success('删除成功');
                                              setSelected([]);
                                              actionRef.current?.reload();
                                          },
                                      })}>批量删除</PermissionButton>,
                ]}
            />

            <ModalForm<LogisticsCompanyRecord>
                title={editing?.logisticsId ? '修改物流公司' : '新增物流公司'}
                open={open}
                initialValues={editing}
                grid
                modalProps={{destroyOnHidden: true, width: 720, onCancel: () => setOpen(false)}}
                onFinish={async (values) => {
                    const payload: LogisticsCompanyRecord = {...editing, ...values};
                    if (editing?.logisticsId) {
                        await updateLogisticsCompany(payload);
                    } else {
                        await createLogisticsCompany(payload);
                    }
                    message.success(editing?.logisticsId ? '修改成功' : '新增成功');
                    setOpen(false);
                    actionRef.current?.reload();
                    return true;
                }}
            >
                <ProFormText name="logisticsName" label="物流公司名称" colProps={{span: 12}}
                             rules={[{required: true, message: '请输入物流公司名称'}]}/>
                <ProFormText name="logisticsCode" label="公司编码" colProps={{span: 12}}/>
                <ProFormDigit name="sortOrder" label="排序" colProps={{span: 12}} min={0}/>
                <ProFormDigit name="isShow" label="是否展示（1展示 0隐藏）" colProps={{span: 12}} min={0} max={1}/>
                <ProFormDigit name="shopId" label="店铺 ID" colProps={{span: 12}} min={0}/>
                <ProFormTextArea name="logisticsDesc" label="描述" colProps={{span: 24}} fieldProps={{rows: 2}}/>
                <ProFormText name="customerName" label="客户编码" colProps={{span: 12}}/>
                <ProFormText name="customerPwd" label="密码" colProps={{span: 12}}/>
                <ProFormText name="monthCode" label="月结号" colProps={{span: 8}}/>
                <ProFormText name="sendSite" label="网点编码" colProps={{span: 8}}/>
                <ProFormText name="sendStaff" label="网点名称" colProps={{span: 8}}/>
                <ProFormText name="expType" label="快递业务类型" colProps={{span: 12}}/>
                <ProFormText name="apiLogisticsCode" label="无服务调用物流编号" colProps={{span: 12}}/>
            </ModalForm>
        </ShopPage>
    );
}
