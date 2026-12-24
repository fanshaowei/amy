import {MoneyCollectOutlined, PlusOutlined, SearchOutlined} from '@ant-design/icons';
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
    batchDeleteUserRechargeOrder,
    createUserRechargeOrder,
    deleteUserRechargeOrder,
    getUserRechargeOrder,
    listUserRechargeOrder,
    updateUserRechargeOrder,
} from '@/services/shop/finance';
import type {UserRechargeOrderRecord} from '@/services/shop/finance';
import UserDetailDrawer from '../../../user/userList/UserDetailDrawer';
import {MemberSelect} from '../MemberSelect';
import '../funds.less';

const money = (value?: number | null) => `¥${Number(value ?? 0).toFixed(2)}`;

/**
 * 财务 → 会员资金管理 → 充值管理
 * 严格对齐 Tigshop view/finance/userRechargeOrder/List.vue & Info.vue。
 */
export default function RechargeOrderPage() {
    const {message} = App.useApp();
    const [form] = Form.useForm();

    const [loading, setLoading] = useState(true);
    const [records, setRecords] = useState<UserRechargeOrderRecord[]>([]);
    const [total, setTotal] = useState(0);
    const [page, setPage] = useState(1);
    const [size, setSize] = useState(15);
    const [filters, setFilters] = useState<{keyword: string; status?: number}>({keyword: ''});
    const [selectedIds, setSelectedIds] = useState<(string | number)[]>([]);

    const [drawerMode, setDrawerMode] = useState<'add' | 'detail' | null>(null);
    const [current, setCurrent] = useState<UserRechargeOrderRecord | null>(null);
    const [detailLoading, setDetailLoading] = useState(false);
    const [submitting, setSubmitting] = useState(false);

    /** 原版点击会员名打开 user/user/Detail 用户信息抽屉 */
    const [userDetailId, setUserDetailId] = useState<number | null>(null);

    const load = async (
        pageNo: number = page,
        pageSize: number = size,
        f: {keyword: string; status?: number} = filters,
    ) => {
        setLoading(true);
        try {
            const res = await listUserRechargeOrder({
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
            form.setFieldsValue({status: 0});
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

    const openDetail = async (row: UserRechargeOrderRecord) => {
        setCurrent(null);
        setDrawerMode('detail');
        setDetailLoading(true);
        try {
            const detail = await getUserRechargeOrder(row.orderId);
            setCurrent(detail);
        } catch {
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
                await createUserRechargeOrder({
                    userId: values.userId,
                    amount: Number(values.amount ?? 0),
                    postscript: values.postscript || '',
                    status: 0,
                });
                message.success('操作成功');
                closeDrawer();
                setPage(1);
                await load(1, size, filters);
            } else if (drawerMode === 'detail' && current) {
                await updateUserRechargeOrder({
                    id: current.orderId,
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
            await deleteUserRechargeOrder(id);
            setSelectedIds((prev) => prev.filter((k) => Number(k) !== id));
            await load(page, size, filters);
        } catch {
            // 全局拦截器已提示错误
        }
    };

    const onBatchDelete = async () => {
        if (selectedIds.length === 0) return;
        try {
            await batchDeleteUserRechargeOrder(selectedIds);
            setSelectedIds([]);
            await load(page, size, filters);
        } catch {
            // 全局拦截器已提示错误
        }
    };

    const columns: ColumnsType<UserRechargeOrderRecord> = [
        {
            title: '会员名称',
            dataIndex: 'username',
            render: (_, row) => {
                if (row.user?.username) {
                    return (
                        <a onClick={() => setUserDetailId(row.userId)}>
                            {row.user.username}
                        </a>
                    );
                }
                return '--';
            },
        },
        {
            title: '手机号',
            dataIndex: 'mobile',
            render: (_, row) => row.user?.mobile || '--',
        },
        {
            title: '金额',
            dataIndex: 'amount',
            render: (_, row) => money(row.amount),
        },
        {
            title: '赠送金额',
            dataIndex: 'discountMoney',
            render: (_, row) => money(row.discountMoney),
        },
        {
            title: '到款状态',
            dataIndex: 'statusType',
            render: (_, row) => row.statusType || '',
        },
        {
            title: '操作时间',
            dataIndex: 'addTime',
            render: (_, row) => formatUnixTime(row.addTime),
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
                        onConfirm={() => void onDelete(row.orderId)}
                    >
                        <Button type="link" danger>删除</Button>
                    </Popconfirm>
                </Space>
            ),
        },
    ];

    const isAdd = drawerMode === 'add';
    const isEdit = current?.status === 0;

    return (
        <ShopPage title="充值管理" icon={<MoneyCollectOutlined/>}>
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
                <Table<UserRechargeOrderRecord>
                    rowKey="orderId"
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
                width={560}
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
                            <Form.Item
                                label="金额"
                                name="amount"
                                rules={[{required: true, message: '充值金额不能为空!'}]}
                            >
                                <InputNumber style={{width: '100%'}} min={0} precision={2}/>
                            </Form.Item>
                            <Form.Item label="管理员备注" name="postscript">
                                <Input.TextArea rows={2}/>
                            </Form.Item>
                            <Form.Item label="到款状态" name="status">
                                <Radio.Group>
                                    <Radio value={0}>待支付</Radio>
                                </Radio.Group>
                            </Form.Item>
                        </>
                    ) : (
                        <>
                            <div className="funds-notice-warp">
                                <p>会员金额信息</p>
                                <hr/>
                                <p>会员名称：{current?.user?.username || ''}</p>
                                <p>金额：{money(current?.amount)}</p>
                                <p>赠送金额：{money(current?.discountMoney)}</p>
                                <p>操作日期：{formatUnixTime(current?.addTime)}</p>
                            </div>
                            <Form.Item
                                label="管理员备注"
                                name="postscript"
                                rules={[{required: true, message: '管理员备注不能为空!'}]}
                            >
                                <Input.TextArea rows={2} disabled={!isEdit}/>
                            </Form.Item>
                            <Form.Item label="到款状态" name="status">
                                <Radio.Group disabled={!isEdit}>
                                    <Radio value={1}>已支付</Radio>
                                    <Radio value={2}>无效</Radio>
                                </Radio.Group>
                            </Form.Item>
                        </>
                    )}
                </Form>
            </Drawer>

            <UserDetailDrawer
                userId={userDetailId}
                open={!!userDetailId}
                title="用户信息"
                width={600}
                onClose={() => setUserDetailId(null)}
                onChanged={() => void loadFilter()}
            />
        </ShopPage>
    );
}
