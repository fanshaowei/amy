import {Button, Input, Select, Space, Table, Typography, message} from 'antd';
import type {ColumnsType} from 'antd/es/table';
import {useCallback, useEffect, useState} from 'react';
import {formatUnixTime} from '@/services/shop/common';
import {fundDetail} from '@/services/shop/user';
import type {FundLogRecord, UserRecord} from '@/services/shop/user';

/** 对齐原版 Tigshop-Admin user/user/AccountLog.vue 的账目明细 */
const ACCOUNT_TYPES = [
    {label: '可用资金账户', value: 1},
    {label: '冻结资金账户', value: 2},
    {label: '成长积分账户', value: 3},
    {label: '消费积分账户', value: 4},
];

const amount = (v: unknown) => (v == null ? 0 : Number(v));

/** 原版按 change_type 决定正负号显示：1 增加（蓝 +），2 减少（红 -） */
const renderAmount = (v: unknown, changeType: number) => {
    const n = amount(v);
    if (n === 0) return '-';
    if (changeType === 1) return <span style={{color: '#0000ff'}}>+{n}</span>;
    if (changeType === 2) return <span style={{color: '#ff0000'}}>-{n}</span>;
    return String(n);
};

export interface AccountLogProps {
    userId: number;
    username: string;
    refreshKey?: number;
    /** 对齐原版 AccountLog.vue 的 type：1 资金账户 / 3 积分账户 */
    initialFromTag?: number;
    onAdjust?: () => void;
}

export default function AccountLog({userId, username, refreshKey = 0, initialFromTag = 1, onAdjust}: AccountLogProps) {
    const [rows, setRows] = useState<FundLogRecord[]>([]);
    const [user, setUser] = useState<UserRecord | null>(null);
    const [total, setTotal] = useState(0);
    const [loading, setLoading] = useState(false);
    const [fromTag, setFromTag] = useState(initialFromTag);
    const [keyword, setKeyword] = useState('');
    const [submittedKeyword, setSubmittedKeyword] = useState('');
    const [page, setPage] = useState(1);
    const [size, setSize] = useState(15);
    const [sortField, setSortField] = useState('log_id');
    const [sortOrder, setSortOrder] = useState('desc');

    const load = useCallback(async () => {
        setLoading(true);
        try {
            const res = await fundDetail({
                id: userId, page, size, from_tag: fromTag,
                keyword: submittedKeyword, sort_field: sortField, sort_order: sortOrder,
            });
            setRows(res.records ?? []);
            setTotal(res.total ?? 0);
            setUser(res.user ?? null);
        } catch (e) {
            message.error('账目明细加载失败');
            setRows([]);
            setTotal(0);
        } finally {
            setLoading(false);
        }
    }, [userId, page, size, fromTag, submittedKeyword, sortField, sortOrder, refreshKey]);

    useEffect(() => { void load(); }, [load]);

    const columns: ColumnsType<FundLogRecord> = [
        {
            title: '变动时间', dataIndex: 'changeTime', width: 165, sorter: true,
            render: (v: number) => formatUnixTime(v),
        },
        {title: '变动原因', dataIndex: 'changeDesc', ellipsis: true},
        {
            title: fromTag === 3 ? '成长积分' : fromTag === 4 ? '消费积分' : fromTag === 2 ? '冻结资金' : '可用资金',
            width: 120,
            render: (_, r) => {
                const v = fromTag === 1 ? r.balance : fromTag === 2 ? r.frozenBalance : r.points;
                return renderAmount(v, r.changeType);
            },
        },
        {
            title: '变动后余额', width: 130,
            render: (_, r) => {
                const v = fromTag === 2 ? r.newFrozenBalance : r.afterBalance ?? r.newBalance;
                return v == null ? '-' : amount(v).toFixed(2);
            },
        },
    ];

    return (
        <div>
            <div style={{background: 'var(--ant-color-fill-quaternary, #fafafa)', padding: '10px 14px', borderRadius: 6, marginBottom: 14}}>
                <Space size={28} wrap>
                    <Typography.Text>当前会员：<strong>{username}</strong></Typography.Text>
                    <Typography.Text>可用资金：{amount(user?.balance).toFixed(2)}</Typography.Text>
                    <Typography.Text>冻结资金：{amount(user?.frozenBalance).toFixed(2)}</Typography.Text>
                    <Typography.Text>成长积分：{user?.growthPoints ?? 0}</Typography.Text>
                    <Typography.Text>消费积分：{user?.points ?? 0}</Typography.Text>
                </Space>
            </div>
            {/* 对齐原版 AccountLog.vue 的 list-table-tool-row：左列筛选、右列「调节会员账户」 */}
            <div style={{display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 12, marginBottom: 14, flexWrap: 'wrap'}}>
                <Space wrap>
                    <Select value={fromTag} style={{width: 160}} options={ACCOUNT_TYPES}
                            onChange={(v) => { setFromTag(v); setPage(1); }}/>
                    <Input.Search placeholder="输入账户变动原因" allowClear style={{width: 240}}
                                  value={keyword} onChange={(e) => setKeyword(e.target.value)}
                                  onSearch={(v) => { setSubmittedKeyword(v); setPage(1); }}/>
                </Space>
                {onAdjust && <Button onClick={onAdjust}>调节会员账户</Button>}
            </div>
            <Table<FundLogRecord>
                rowKey="logId"
                size="small"
                loading={loading}
                dataSource={rows}
                columns={columns}
                onChange={(_p, _f, sorter: any) => {
                    setSortOrder(sorter.order === 'ascend' ? 'asc' : 'desc');
                    setSortField(sorter.field === 'changeTime' ? 'change_time' : 'log_id');
                    setPage(1);
                }}
                pagination={{
                    current: page, pageSize: size, total, showSizeChanger: true,
                    onChange: (p, s) => { setPage(p); setSize(s); },
                }}
            />
        </div>
    );
}
