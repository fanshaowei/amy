import {BankOutlined, PlusOutlined, SearchOutlined} from '@ant-design/icons';
import {
    App,
    Button,
    Drawer,
    Form,
    Input,
    InputNumber,
    Popconfirm,
    Radio,
    Select,
    Space,
    Table,
} from 'antd';
import type {ColumnsType} from 'antd/es/table';
import {useEffect, useState} from 'react';
import {ShopPage} from '../../../ShopPage';
import {formatUnixTime} from '@/services/shop/common';
import {
    batchDeleteUserWithdrawApply,
    createUserWithdrawApply,
    deleteUserWithdrawApply,
    getUserWithdrawApply,
    listUserWithdrawApply,
    updateUserWithdrawApply,
} from '@/services/shop/finance';
import type {UserWithdrawApplyRecord} from '@/services/shop/finance';
import {MemberSelect} from '../MemberSelect';
import '../funds.less';

const money = (value?: number | null) => `¥${Number(value ?? 0).toFixed(2)}`;

const ACCOUNT_TYPE_TEXT = (type?: number) => {
    if (type === 1) return '银行卡';
    if (type === 2) return '支付宝';
    if (type === 3) return '微信';
    return 'N/A';
};

/**
 * 财务 → 会员资金管理 → 提现管理
 * 严格对齐 Tigshop view/finance/userWithdrawApply/List.vue & Info.vue。
 */
export default function WithdrawApplyPage() {
    const {message} = App.useApp();
    const [form] = Form.useForm();

    const [loading, setLoading] = useState(true);
    const [records, setRecords] = useState<UserWithdrawApplyRecord[]>([]);
    const [total, setTotal] = useState(0);
    const [page, setPage] = useState(1);
    const [size, setSize] = useState(15);
    const [filters, setFilters] = useState<{keyword: string; status?: number}>({keyword: ''});
    const [selectedIds, setSelectedIds] = useState<(string | number)[]>([]);

    const [drawerMode, setDrawerMode] = useState<'add' | 'detail' | null>(null);
    const [current, setCurrent] = useState<UserWithdrawApplyRecord | null>(null);
    const [detailLoading, setDetailLoading] = useState(false);
    const [submitting, setSubmitting] = useState(false);

    const load = async (
        pageNo: number = page,
        pageSize: number = size,
        f: {keyword: string; status?: number} = filters,
    ) => {
        setLoading(true);
        try {
            const res = await listUserWithdrawApply({
                keyword: f.keyword || undefined,
                status: f.status,
                page: pageNo,
                size: pageSize,
                sortField: '',
                sortOrder: '',
            });
            setRecords(res.rows || []);
            setTotal(res.total || 0);
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        void load(1, 15, {keyword: ''});
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []);

    const onSearch = (patch: Partial<{keyword: string; status?: number}>) => {
        const next = {...filters, ...patch};
        setFilters(next);
        setPage(1);
        setSelectedIds([]);
        void load(1, size, next);
    };

    const resetParams = () => {
        const next = {keyword: ''};
        setFilters(next);
        setPage(1);
        setSelectedIds([]);
        void load(1, size, next);
    };

    useEffect(() => {
        if (drawerMode === 'add') {
            form.resetFields();
            form.setFieldsValue({status: 0, accountData: {accountType: 1}});
        } else if (drawerMode === 'detail' && current) {
            form.setFieldsValue({
                postscript: current.postscript || '',
                status: current.status,
            });
        }
    }, [drawerMode, current, form]);

    const openAdd = () => {
        setCurrent(null);
        setDrawerMode('add');
    };

    const openDetail = async (row: UserWithdrawApplyRecord) => {
        setCurrent(null);
        setDrawerMode('detail');
        setDetailLoading(true);
        try {
            const detail = await getUserWithdrawApply(row.id);
            setCurrent(detail);
        } catch {
            // 错误提示已由全局拦截器处理
            setDrawerMode(null);
        } finally {
            setDetailLoading(false);
        }
    };

    const closeDrawer = () => {
        setDrawerMode(null);
        setCurrent(null);
    };

    const loadFilter = () => {
        void load(page, size, filters);
    };

    const onSubmit = async () => {
        let values: Record<string, any>;
        try {
            values = await form.validateFields();
        } catch {
            return;
        }
        setSubmitting(true);
        try {
            if (drawerMode === 'add') {
                await createUserWithdrawApply({
                    userId: values.userId,
                    amount: Number(values.amount ?? 0),
                    postscript: values.postscript || '',
                    status: 0,
                    accountData: values.accountData || {},
                });
                message.success('操作成功');
                closeDrawer();
                setPage(1);
                await load(1, size, filters);
            } else if (drawerMode === 'detail' && current) {
                await updateUserWithdrawApply({
                    id: current.id,
                    postscript: values.postscript || '',
                    status: Number(values.status),
                });
                message.success('操作成功');
                closeDrawer();
                await loadFilter();
            }
        } catch {
            // 全局拦截器已提示错误
        } finally {
            setSubmitting(false);
        }
    };

    const onDelete = async (id: number) => {
        try {
            await deleteUserWithdrawApply(id);
            setSelectedIds((prev) => prev.filter((k) => Number(k) !== id));
            await load(page, size, filters);
        } catch {
            // 全局拦截器已提示错误
        }
    };

    const onBatchDelete = async () => {
        if (selectedIds.length === 0) return;
        try {
            await batchDeleteUserWithdrawApply(selectedIds);
            setSelectedIds([]);
            await load(page, size, filters);
        } catch {
            // 全局拦截器已提示错误
        }
    };

    const columns: ColumnsType<UserWithdrawApplyRecord> = [
        {
            title: '会员名称',
            dataIndex: 'username',
            render: (_, row) => row.username || row.user?.username || '',
        },
        {
            title: '金额',
            dataIndex: 'amount',
            render: (_, row) => money(row.amount),
        },
        {
            title: '提现账号类型',
            dataIndex: 'accountData',
            render: (_, row) => ACCOUNT_TYPE_TEXT(row.accountData?.accountType),
        },
        {
            title: '操作时间',
            dataIndex: 'addTime',
            render: (_, row) => formatUnixTime(row.addTime),
        },
        {
            title: '到款状态',
            dataIndex: 'statusType',
            render: (_, row) => row.statusType || '',
        },
        {
            title: '操作',
            key: 'action',
            width: 150,
            fixed: 'right',
            render: (_, row) => (
                <Space size={0}>
                    <Button type="link" onClick={() => void openDetail(row)}>查看</Button>
                    <Popconfirm
                        title="您确认要删除该记录吗？"
                        onConfirm={() => void onDelete(row.id)}
                        disabled={row.status === 0}
                    >
                        <Button type="link" danger disabled={row.status === 0}>删除</Button>
                    </Popconfirm>
                </Space>
            ),
        },
    ];

    const isAdd = drawerMode === 'add';
    const accountType = current?.accountData?.accountType;

    return (
        <ShopPage title="提现管理" icon={<BankOutlined/>}>
            <div className="funds-search-warp">
                <Space wrap>
                    <div className="funds-search-field">
                        <Input.Search
                            allowClear
                            placeholder="输入会员名称"
                            style={{width: 260}}
                            enterButton={<SearchOutlined/>}
                            value={filters.keyword}
                            onChange={(e) => setFilters((prev) => ({...prev, keyword: e.target.value}))}
                            onSearch={(value) => onSearch({keyword: value})}
                        />
                    </div>
                    <div className="funds-search-field">
                        <span className="funds-search-label">到款状态：</span>
                        <Select
                            allowClear
                            placeholder="请选择状态"
                            style={{width: 160}}
                            value={filters.status}
                            onChange={(value) => onSearch({status: value as number | undefined})}
                            options={[
                                {value: 0, label: '待处理'},
                                {value: 1, label: '已完成'},
                                {value: 2, label: '拒绝申请'},
                            ]}
                        />
                    </div>
                    <Button type="primary" onClick={() => onSearch({})}>搜索</Button>
                    <Button onClick={resetParams}>重置</Button>
                </Space>
            </div>

            <div className="funds-table-toolbar">
                <Space>
                    <Button type="primary" icon={<PlusOutlined/>} onClick={openAdd}>添加申请</Button>
                    <Popconfirm
                        title="您确认要批量删除所选数据吗？"
                        onConfirm={() => void onBatchDelete()}
                        disabled={selectedIds.length === 0}
                    >
                        <Button disabled={selectedIds.length === 0}>批量删除</Button>
                    </Popconfirm>
                    {selectedIds.length > 0 && (
                        <span className="funds-selected-tip">
                            已选择：<b>{selectedIds.length}</b> 项
                        </span>
                    )}
                </Space>
            </div>

            <div className="funds-table-wrap">
                <Table<UserWithdrawApplyRecord>
                    rowKey="id"
                    loading={loading}
                    columns={columns}
                    dataSource={records}
                    scroll={{x: 'max-content'}}
                    rowSelection={{
                        selectedRowKeys: selectedIds,
                        onChange: (keys) => setSelectedIds(keys.map((k) => (typeof k === 'bigint' ? Number(k) : k)) as (string | number)[]),
                    }}
                    pagination={{
                        current: page,
                        pageSize: size,
                        total,
                        showSizeChanger: true,
                        hideOnSinglePage: false,
                        onChange: (p, s) => {
                            setPage(p);
                            setSize(s);
                            void load(p, s, filters);
                        },
                        showTotal: (t) => `共 ${t} 条`,
                    }}
                />
            </div>

            <Drawer
                title={isAdd ? '添加申请' : '查看申请'}
                open={drawerMode !== null}
                onClose={closeDrawer}
                width={600}
                destroyOnClose
                forceRender
                footer={
                    <div className="funds-drawer-footer">
                        <Button onClick={closeDrawer}>取消</Button>
                        <Button type="primary" loading={submitting} onClick={() => void onSubmit()}>确认</Button>
                    </div>
                }
            >
                <Form form={form} layout="vertical" disabled={detailLoading}>
                    {isAdd ? (
                        <>
                            <Form.Item
                                label="会员名称"
                                name="userId"
                                rules={[{required: true, message: '会员名称不能为空!'}]}
                            >
                                <MemberSelect/>
                            </Form.Item>
                            <Form.Item label="金额" name="amount">
                                <InputNumber style={{width: '100%'}} precision={2} min={0}/>
                            </Form.Item>
                            <Form.Item label="管理员备注" name="postscript">
                                <Input.TextArea rows={2} maxLength={80}/>
                            </Form.Item>
                            <Form.Item label="到款状态" name="status">
                                <Radio.Group>
                                    <Radio value={0}>待处理</Radio>
                                </Radio.Group>
                            </Form.Item>
                            <Form.Item label="支付方式" name={['accountData', 'accountType']}>
                                <Select
                                    style={{width: '100%'}}
                                    options={[
                                        {value: 1, label: '银行卡'},
                                        {value: 2, label: '支付宝'},
                                        {value: 3, label: '微信'},
                                    ]}
                                />
                            </Form.Item>
                            <Form.Item label="姓名" name={['accountData', 'accountName']}>
                                <Input/>
                            </Form.Item>
                            <Form.Item
                                label="银行卡号或账号"
                                name={['accountData', 'accountNo']}
                                rules={[{required: true, message: '银行卡号或账号不能为空!'}]}
                            >
                                <Input/>
                            </Form.Item>
                            <Form.Item label="身份证号" name={['accountData', 'identity']}>
                                <Input/>
                            </Form.Item>
                            <Form.Item label="银行名称" name={['accountData', 'bankName']}>
                                <Input/>
                            </Form.Item>
                        </>
                    ) : (
                        <>
                            <div className="funds-notice-warp">
                                <p>会员金额信息</p>
                                <hr/>
                                <p>会员名称：{current?.username || current?.user?.username || ''}</p>
                                <p>提现方式：{accountType === 1 ? '银行卡' : accountType === 2 ? '支付宝' : '微信'}</p>
                                <p>提现姓名：{current?.accountData?.accountName || ''}</p>
                                <p>提现账号：{current?.accountData?.accountNo || ''}</p>
                                {accountType === 1 ? (
                                    <p>开户行：{current?.accountData?.bankName || ''}</p>
                                ) : null}
                                <p>金额：{money(current?.amount)}</p>
                                <p>申请日期：{formatUnixTime(current?.addTime)}</p>
                            </div>
                            <Form.Item
                                label="管理员备注"
                                name="postscript"
                                rules={[{required: true, message: '管理员备注不能为空!'}]}
                            >
                                <Input.TextArea rows={2} maxLength={80}/>
                            </Form.Item>
                            <Form.Item label="到款状态" name="status">
                                <Radio.Group>
                                    <Radio value={1}>已完成</Radio>
                                    <Radio value={2}>拒绝申请</Radio>
                                </Radio.Group>
                            </Form.Item>
                        </>
                    )}
                </Form>
            </Drawer>
        </ShopPage>
    );
}
