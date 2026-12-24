import {CrownOutlined} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {AuditOutlined, DeleteOutlined, EditOutlined, PlusOutlined} from '@ant-design/icons';
import {
    ModalForm,
    ProFormDigit,
    ProFormItem,
    ProFormRadio,
    ProFormText,
    ProFormTextArea,
    ProTable
} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import {App, Image, Switch, Tag} from 'antd';
import {useCallback, useEffect, useRef, useState} from 'react';
import {ImageUpload} from '@/components/ImageUpload';
import {PermissionButton} from '@/components/PermissionButton';
import {
    auditBrand,
    batchDeleteBrands,
    createBrand,
    deleteBrand,
    getBrand,
    getBrandAuditWaitNum,
    listBrands,
    updateBrand,
    updateBrandField
} from '@/services/shop/brand';
import type {BrandRecord} from '@/services/shop/brand';
import {YES_NO_OPTIONS} from '@/services/shop/common';

const AUDIT_OPTIONS = [
    {label: '待审核', value: 0},
    {label: '审核通过', value: 1},
    {label: '审核拒绝', value: 2},
];

const AUDIT_COLOR: Record<number, string> = {0: 'warning', 1: 'success', 2: 'error'};

const auditText = (status?: number) => AUDIT_OPTIONS.find((item) => item.value === status)?.label || '未知';

export default function BrandPage() {
    const {message, modal} = App.useApp();
    const actionRef = useRef<ActionType>();
    const [selected, setSelected] = useState<React.Key[]>([]);
    const [editing, setEditing] = useState<BrandRecord>();
    const [open, setOpen] = useState(false);
    const [auditing, setAuditing] = useState<BrandRecord>();
    const [waitNum, setWaitNum] = useState(0);

    const refreshWaitNum = useCallback(() => {
        void getBrandAuditWaitNum().then((num) => setWaitNum(num || 0)).catch(() => undefined);
    }, []);

    useEffect(() => {
        refreshWaitNum();
    }, [refreshWaitNum]);

    const openForm = async (record?: BrandRecord) => {
        if (record?.brandId) {
            setEditing((await getBrand(record.brandId)) || record);
        } else {
            setEditing({brandName: '', sortOrder: 0, isShow: 1, brandIsHot: 0, shopId: 0});
        }
        setOpen(true);
    };

    const columns: ProColumns<BrandRecord>[] = [
        {title: '关键词', dataIndex: 'keyword', hideInTable: true},
        {title: '编号', dataIndex: 'brandId', search: false, width: 60},
        {
            title: '品牌 Logo',
            dataIndex: 'brandLogo',
            search: false,
            width: 88,
            render: (_, record) => record.brandLogo
                ? <Image src={record.brandLogo} width={56} height={42} alt={record.brandName}
                         style={{objectFit: 'contain', borderRadius: 4, background: '#fafafa'}}/>
                : '-',
        },
        {title: '品牌名称', dataIndex: 'brandName'},
        {title: '英文名称', dataIndex: 'brandEnName', search: false, width: 130},
        {title: '首字母', dataIndex: 'firstWord', width: 78},
        {title: '排序', dataIndex: 'sortOrder', search: false, width: 74},
        {
            title: '显示',
            dataIndex: 'isShow',
            valueType: 'select',
            valueEnum: {'1': {text: '显示'}, '0': {text: '隐藏'}},
            width: 74,
            render: (_, record) => (
                <Switch
                    checked={record.isShow === 1}
                    onChange={async (checked) => {
                        await updateBrandField(record.brandId!, 'is_show', checked ? '1' : '0');
                        message.success(checked ? '已显示' : '已隐藏');
                        actionRef.current?.reload();
                    }}
                />
            ),
        },
        {
            title: '热门',
            dataIndex: 'brandIsHot',
            search: false,
            width: 74,
            render: (_, record) => (
                <Switch
                    checked={record.brandIsHot === 1}
                    onChange={async (checked) => {
                        await updateBrandField(record.brandId!, 'brand_is_hot', checked ? '1' : '0');
                        message.success(checked ? '已设为热门' : '已取消热门');
                        actionRef.current?.reload();
                    }}
                />
            ),
        },
        {
            title: '审核状态',
            dataIndex: 'status',
            valueType: 'select',
            valueEnum: Object.fromEntries(AUDIT_OPTIONS.map((item) => [String(item.value), {text: item.label}])),
            width: 96,
            render: (_, record) => <Tag color={AUDIT_COLOR[record.status ?? 0] || 'default'}>{auditText(record.status)}</Tag>,
        },
        {
            title: '操作',
            valueType: 'option',
            width: 230,
            fixed: 'right',
            render: (_, record) => [
                <PermissionButton key="edit" type="link" size="small" icon={<EditOutlined/>}
                                  permission="shop:brand:edit"
                                  onClick={() => void openForm(record)}>修改</PermissionButton>,
                <PermissionButton key="audit" type="link" size="small" icon={<AuditOutlined/>}
                                  permission="shop:brand:edit" onClick={() => setAuditing(record)}>审核</PermissionButton>,
                <PermissionButton key="del" type="link" danger size="small" icon={<DeleteOutlined/>}
                                  permission="shop:brand:remove"
                                  onClick={() => modal.confirm({
                                      title: `确认删除品牌「${record.brandName}」？`,
                                      onOk: async () => {
                                          await deleteBrand(record.brandId!);
                                          message.success('删除成功');
                                          actionRef.current?.reload();
                                          refreshWaitNum();
                                      },
                                  })}>删除</PermissionButton>,
            ],
        },
    ];

    return (
        <ShopPage
            title="品牌管理"
            description="管理品牌资料、展示状态与热门标记，支持审核与批量维护"
            icon={<CrownOutlined/>}
            extra={<Tag color="orange" style={{marginInlineEnd: 0}}>待审核 {waitNum}</Tag>}
        >
            <ProTable<BrandRecord>
                rowKey="brandId"
                actionRef={actionRef}
                columns={columns}
                scroll={{x: 1100}}
                rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                request={async (params) => {
                    const {current, pageSize, ...query} = params;
                    const res = await listBrands({...query, pageNum: current, pageSize});
                    return {data: res.rows, total: res.total, success: true};
                }}
                toolBarRender={() => [
                    <PermissionButton key="add" type="primary" icon={<PlusOutlined/>} permission="shop:brand:add"
                                      onClick={() => void openForm()}>新增品牌</PermissionButton>,
                    <PermissionButton key="batch" danger icon={<DeleteOutlined/>} permission="shop:brand:remove"
                                      disabled={!selected.length}
                                      onClick={() => modal.confirm({
                                          title: `确认删除选中的 ${selected.length} 个品牌？`,
                                          onOk: async () => {
                                              await batchDeleteBrands(selected);
                                              message.success('删除成功');
                                              setSelected([]);
                                              actionRef.current?.reload();
                                              refreshWaitNum();
                                          },
                                      })}>批量删除</PermissionButton>,
                ]}
            />

            <ModalForm<BrandRecord>
                title={editing?.brandId ? '修改品牌' : '新增品牌'}
                open={open}
                initialValues={editing}
                grid
                modalProps={{destroyOnHidden: true, width: 760, onCancel: () => setOpen(false)}}
                onFinish={async (values) => {
                    const payload: BrandRecord = {...editing, ...values};
                    if (editing?.brandId) {
                        await updateBrand(payload);
                    } else {
                        await createBrand(payload);
                    }
                    message.success(editing?.brandId ? '修改成功' : '新增成功');
                    setOpen(false);
                    actionRef.current?.reload();
                    refreshWaitNum();
                    return true;
                }}
            >
                <ProFormText name="brandName" label="品牌名称" colProps={{span: 12}} rules={[{required: true, message: '请输入品牌名称'}]}/>
                <ProFormText name="brandEnName" label="英文名称" colProps={{span: 12}}/>
                <ProFormText name="firstWord" label="首字母" colProps={{span: 12}} placeholder="用于前台品牌索引"/>
                <ProFormText name="brandType" label="品牌类型" colProps={{span: 12}}/>
                <ProFormText name="siteUrl" label="品牌官网" colProps={{span: 12}}/>
                <ProFormDigit name="sortOrder" label="排序" colProps={{span: 12}} min={0}/>
                <ProFormRadio.Group name="isShow" label="显示状态" colProps={{span: 12}}
                                    options={[{label: '显示', value: 1}, {label: '隐藏', value: 0}]}/>
                <ProFormRadio.Group name="brandIsHot" label="是否热门" colProps={{span: 12}} options={YES_NO_OPTIONS}/>
                <ProFormDigit name="shopId" label="店铺 ID" colProps={{span: 12}} min={0}/>
                <ProFormItem name="brandLogo" label="品牌 Logo">
                    <ImageUpload size={96} fit="contain" clearable hint="建议使用透明底 PNG/SVG 转图片，不超过 2MB"/>
                </ProFormItem>
                <ProFormTextArea name="brandDesc" label="品牌描述" colProps={{span: 24}} fieldProps={{rows: 3}}/>
            </ModalForm>

            <ModalForm<{ status: number; rejectRemark?: string }>
                title={`审核品牌「${auditing?.brandName || ''}」`}
                open={Boolean(auditing)}
                initialValues={{status: 1}}
                modalProps={{destroyOnHidden: true, onCancel: () => setAuditing(undefined)}}
                onFinish={async (values) => {
                    await auditBrand(auditing!.brandId!, values.status, values.rejectRemark);
                    message.success('审核已提交');
                    setAuditing(undefined);
                    actionRef.current?.reload();
                    refreshWaitNum();
                    return true;
                }}
            >
                <ProFormRadio.Group name="status" label="审核结果" options={[
                    {label: '审核通过', value: 1},
                    {label: '审核拒绝', value: 2},
                ]} rules={[{required: true}]}/>
                <ProFormTextArea name="rejectRemark" label="拒绝原因" fieldProps={{rows: 3}}
                                 placeholder="审核拒绝时填写原因，便于店铺/用户查看"/>
            </ModalForm>
        </ShopPage>
    );
}
