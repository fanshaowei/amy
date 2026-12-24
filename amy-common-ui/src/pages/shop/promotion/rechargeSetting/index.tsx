import {DeleteOutlined, EditOutlined, PlusOutlined, WalletOutlined} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {ProTable} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import {App, Button, Drawer, Form, Input, InputNumber, Popover, Radio, Space, Switch, Typography} from 'antd';
import {useRef, useState} from 'react';
import {PermissionButton} from '@/components/PermissionButton';
import {
    batchRechargeSetting,
    createRechargeSetting,
    deleteRechargeSetting,
    getRechargeSetting,
    listRechargeSettings,
    updateRechargeSetting,
    updateRechargeSettingField,
} from '@/services/shop/rechargeSetting';
import type {RechargeSettingForm, RechargeSettingRecord} from '@/services/shop/rechargeSetting';

/** 对齐原版 Info.vue 的表单初始值（sort_order 默认 1，is_show 默认 1） */
function emptyForm(): RechargeSettingForm {
    return {money: '', discountMoney: '', sortOrder: 1, isShow: 1};
}

/** 对齐原版 PopForm：点击单元格弹出小输入框，确认后调用 updateField */
function EditableField({record, field, value, numeric = true, extra, onDone}: {
    record: RechargeSettingRecord;
    field: string;
    value?: number | string;
    numeric?: boolean;
    extra?: string;
    onDone: () => void;
}) {
    const {message} = App.useApp();
    const [open, setOpen] = useState(false);
    const [input, setInput] = useState(String(value ?? ''));
    const text = value === undefined || value === null || value === '' ? '0' : String(value);
    const commit = async () => {
        if (numeric && (input.trim() === '' || Number.isNaN(Number(input)))) {
            message.warning('请输入数字');
            return;
        }
        try {
            await updateRechargeSettingField(record.rechargeId, field, input);
            setOpen(false);
            onDone();
        } catch {
            // 失败提示由全局错误处理统一弹出
        }
    };
    return (
        <Popover open={open} onOpenChange={(v) => {
            setOpen(v);
            if (v) setInput(String(value ?? ''));
        }} trigger="click" content={
            <div>
                <Space>
                    <Input size="small" style={{width: 160}} value={input} autoFocus
                           onChange={(e) => setInput(e.target.value)} onPressEnter={() => void commit()}/>
                    <Button size="small" type="primary" onClick={() => void commit()}>确定</Button>
                </Space>
                {extra && <Typography.Text type="secondary" style={{fontSize: 12, display: 'block', marginTop: 6}}>
                    {extra}
                </Typography.Text>}
            </div>
        }>
            <Typography.Text style={{cursor: 'pointer', borderBottom: '1px dashed #d9d9d9'}}>{text}</Typography.Text>
        </Popover>
    );
}

/** 余额充值：对齐 Tigshop promotion/rechargeSetting/List.vue + Info.vue */
export default function RechargeSettingPage() {
    const {message, modal} = App.useApp();
    const actionRef = useRef<ActionType>();
    const [form] = Form.useForm();
    const [selected, setSelected] = useState<React.Key[]>([]);
    const [open, setOpen] = useState(false);
    const [editing, setEditing] = useState<RechargeSettingForm | undefined>();
    const [submitting, setSubmitting] = useState(false);

    const openForm = async (record?: RechargeSettingRecord) => {
        const values = record?.rechargeId ? await getRechargeSetting(record.rechargeId) : emptyForm();
        setEditing(values);
        setOpen(true);
        form.resetFields();
        form.setFieldsValue(values);
    };

    const submit = async () => {
        const values = await form.validateFields();
        setSubmitting(true);
        try {
            const payload: RechargeSettingForm = {...editing, ...values};
            if (editing?.rechargeId) await updateRechargeSetting(payload);
            else await createRechargeSetting(payload);
            message.success('操作成功');
            setOpen(false);
            actionRef.current?.reload();
        } finally {
            setSubmitting(false);
        }
    };

    const columns: ProColumns<RechargeSettingRecord>[] = [
        {
            title: '充值金额', dataIndex: 'money', search: false,
            render: (_, record) => (
                <EditableField record={record} field="money" value={record.money}
                               onDone={() => actionRef.current?.reload()}/>
            ),
        },
        {
            title: '赠送金额', dataIndex: 'discountMoney', search: false,
            render: (_, record) => (
                <EditableField record={record} field="discount_money" value={record.discountMoney}
                               onDone={() => actionRef.current?.reload()}/>
            ),
        },
        {
            title: '是否显示', dataIndex: 'isShow', search: false, sorter: true, width: 110,
            render: (_, record) => (
                <Switch checked={record.isShow === 1}
                        onChange={async (checked) => {
                            await updateRechargeSettingField(record.rechargeId, 'is_show', checked ? 1 : 0);
                            actionRef.current?.reload();
                        }}/>
            ),
        },
        {
            title: '排序', dataIndex: 'sortOrder', search: false, sorter: true, width: 110,
            render: (_, record) => (
                <EditableField record={record} field="sort_order" value={record.sortOrder}
                               extra="默认值为50，数值越小，排序越靠前"
                               onDone={() => actionRef.current?.reload()}/>
            ),
        },
        {
            title: '操作', valueType: 'option', width: 150, fixed: 'right',
            render: (_, record) => [
                <PermissionButton key="edit" type="link" size="small" icon={<EditOutlined/>}
                                  permission="shop:rechargeSetting:edit"
                                  onClick={() => void openForm(record)}>编辑</PermissionButton>,
                <PermissionButton key="del" type="link" danger size="small" icon={<DeleteOutlined/>}
                                  permission="shop:rechargeSetting:remove"
                                  onClick={() => modal.confirm({
                                      title: '确认删除该充值金额？',
                                      onOk: async () => {
                                          await deleteRechargeSetting(record.rechargeId);
                                          message.success('删除成功');
                                          actionRef.current?.reload();
                                      },
                                  })}>删除</PermissionButton>,
            ],
        },
    ];

    return (
        <ShopPage title="余额充值" description="配置充值面额与赠送金额，供会员充值时快捷选择" icon={<WalletOutlined/>}>
            <ProTable<RechargeSettingRecord>
                rowKey="rechargeId"
                actionRef={actionRef}
                columns={columns}
                search={false}
                pagination={{defaultPageSize: 15, showSizeChanger: true}}
                rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                request={async (params, sort) => {
                    const entry = Object.entries(sort ?? {})[0];
                    const res = await listRechargeSettings({
                        page: params.current ?? 1,
                        size: params.pageSize ?? 15,
                        sort_field: entry?.[0],
                        sort_order: entry?.[1] === 'ascend' ? 'asc' : entry?.[1] === 'descend' ? 'desc' : undefined,
                    });
                    return {data: res.rows, total: res.total, success: true};
                }}
                toolBarRender={() => [
                    <PermissionButton key="add" type="primary" icon={<PlusOutlined/>}
                                      permission="shop:rechargeSetting:add"
                                      onClick={() => void openForm()}>添加充值余额</PermissionButton>,
                    <PermissionButton key="batch" danger icon={<DeleteOutlined/>}
                                      permission="shop:rechargeSetting:remove" disabled={!selected.length}
                                      onClick={() => modal.confirm({
                                          title: `您确认要批量删除所选 ${selected.length} 项数据吗？`,
                                          onOk: async () => {
                                              await batchRechargeSetting(selected);
                                              message.success('删除成功');
                                              setSelected([]);
                                              actionRef.current?.reload();
                                          },
                                      })}>批量删除</PermissionButton>,
                    selected.length > 0
                        ? <span key="selected">已选择：<b>{selected.length}</b> 项</span>
                        : <span key="selected-empty"/>,
                ]}
            />

            <Drawer title={editing?.rechargeId ? '编辑充值余额' : '添加充值余额'} width={600} open={open}
                    onClose={() => setOpen(false)} destroyOnHidden
                    extra={<Button type="primary" loading={submitting} onClick={() => void submit()}>提交</Button>}>
                <Form form={form} layout="vertical">
                    <Form.Item name="money" label="充值金额"
                               rules={[{required: true, message: '充值金额不能为空'}, {
                                   validator: (_, value) => Number(value) > 0
                                       ? Promise.resolve() : Promise.reject(new Error('金额不能为0或者为空！')),
                               }]}>
                        <InputNumber min={0} precision={2} style={{width: 220}}/>
                    </Form.Item>
                    <Form.Item name="discountMoney" label="赠送金额"
                               rules={[{required: true, message: '赠送金额不能为空'}, {
                                   validator: (_, value) => Number(value) > 0
                                       ? Promise.resolve() : Promise.reject(new Error('金额不能为0或者为空！')),
                               }]}>
                        <InputNumber min={0} precision={2} style={{width: 220}}/>
                    </Form.Item>
                    <Form.Item name="sortOrder" label="排序" extra="默认值为50，数值越小，排序越靠前">
                        <InputNumber precision={0} style={{width: 220}}/>
                    </Form.Item>
                    <Form.Item name="isShow" label="是否显示">
                        <Radio.Group options={[{label: '是', value: 1}, {label: '否', value: 0}]}/>
                    </Form.Item>
                </Form>
            </Drawer>
        </ShopPage>
    );
}
