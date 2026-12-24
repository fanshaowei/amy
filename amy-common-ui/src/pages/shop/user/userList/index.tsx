import {EyeOutlined, PlusOutlined, ProfileOutlined, ShoppingOutlined, TeamOutlined} from '@ant-design/icons';
import {history} from '@umijs/max';
import AccountLog from './AccountLog';
import {ShopPage} from '../../ShopPage';
import {ProTable} from '@ant-design/pro-components';
import type {ProColumns} from '@ant-design/pro-components';
import {Avatar, Button, Drawer, Form, Image, Input, InputNumber, Modal, Select, Switch, Typography, message} from 'antd';
import {useRef, useState} from 'react';
import {formatUnixTime, toValueEnum} from '@/services/shop/common';
import {
    listUsers, createUser, updateUserField, batchUser,
} from '@/services/shop/user';
import type {UserRecord} from '@/services/shop/user';
import UserDetailDrawer, {UserFundModal} from './UserDetailDrawer';

const SOURCE_OPTIONS = [
    {label: '微信公众号', value: 1},
    {label: '微信小程序', value: 2},
    {label: 'H5', value: 3},
    {label: 'PC', value: 4},
    {label: 'APP', value: 5},
];

export default function UserListPage() {
    const actionRef = useRef<any>();
    const [form] = Form.useForm();
    const [editOpen, setEditOpen] = useState(false);
    /** 查看详情统一走 UserDetailDrawer（对齐原版 user/user/Detail） */
    const [detailId, setDetailId] = useState<number | null>(null);
    const [selectedIds, setSelectedIds] = useState<number[]>([]);
    const [rankId, setRankId] = useState<number>(0);
    const [accountLogUser, setAccountLogUser] = useState<UserRecord | null>(null);
    /** 对齐原版 AccountLog.vue 的 type：从资金信息进 1，从积分信息进 3 */
    const [accountLogType, setAccountLogType] = useState(1);
    const [logRefreshKey, setLogRefreshKey] = useState(0);
    const [fundOpen, setFundOpen] = useState(false);
    const [fundUser, setFundUser] = useState<UserRecord | null>(null);
    const [fundType, setFundType] = useState(1);

    const openCreate = () => {
        form.resetFields();
        setEditOpen(true);
    };
    const submitEdit = async () => {
        const values = await form.validateFields();
        const payload: Record<string, unknown> = {
            nickname: values.nickname,
            mobile: values.mobile,
            email: values.email,
            rank_id: values.rankId,
            wechat_img: values.wechatImg,
        };
        if (values.password) payload.password = values.password;
        const ok = await createUser({...payload, username: values.username});
        if (ok) { message.success('保存成功'); setEditOpen(false); actionRef.current?.reload(); }
        else message.error('保存失败');
    };
    const openDetail = (id: number) => setDetailId(id);
    /** 原版入口在 Detail.vue 的资金/积分信息卡片与 AccountLog.vue，不在列表操作列 */
    const openAccountLog = (row: UserRecord, type = 1) => {
        setAccountLogUser(row);
        setAccountLogType(type);
    };
    const batchSetRank = async () => {
        if (selectedIds.length === 0) { message.warning('请先选择会员'); return; }
        const ok = await batchUser('setRank', selectedIds, rankId);
        if (ok) { message.success('已批量修改等级'); actionRef.current?.reload(); }
    };

    const columns: ProColumns<UserRecord>[] = [
        {title: '会员 ID', dataIndex: 'userId', search: false, width: 90},
        {
            title: '会员名称', dataIndex: 'username', width: 200,
            render: (_, r) => (
                <div style={{display: 'flex', alignItems: 'center', gap: 8}}>
                    <Avatar src={r.avatar} size={30}>{r.username?.[0]}</Avatar>
                    <div>
                        <div>{r.username}</div>
                        <Typography.Text type="secondary" style={{fontSize: 12}}>{r.mobile}</Typography.Text>
                    </div>
                </div>
            ),
        },
        {title: '昵称', dataIndex: 'nickname', search: false, width: 120},
        {title: '来源', dataIndex: 'fromTag', valueType: 'select', valueEnum: toValueEnum(SOURCE_OPTIONS), width: 120},
        {title: '等级', dataIndex: 'rankName', search: false, width: 120,
            render: (_, r) => (<div style={{display: 'flex', alignItems: 'center', gap: 6}}>
                {r.rankLogo ? <Image src={r.rankLogo} width={24} height={24} preview={false} style={{objectFit: 'contain'}}/> : null}
                <span>{r.rankName || '-'}</span>
            </div>)},
        {title: '状态', dataIndex: 'status', valueType: 'select', width: 100,
            valueEnum: {1: {text: '正常', status: 'Success'}, 0: {text: '停用', status: 'Error'}},
            render: (_, r) => (
                <Switch
                    size="small"
                    checked={r.status === 1}
                    onChange={async (checked) => {
                        const ok = await updateUserField(r.userId, 'status', checked ? 1 : 0);
                        if (ok) actionRef.current?.reload(); else message.error('修改失败');
                    }}
                />
            ),
        },
        {title: '余额', dataIndex: 'balance', search: false, width: 110, render: (_, r) => (
            <div><div>{r.balance ?? 0}</div>{r.frozenBalance > 0 && <Typography.Text type="secondary" style={{fontSize: 12}}>冻结 {r.frozenBalance}</Typography.Text>}</div>
        )},
        {title: '积分', dataIndex: 'points', search: false, width: 90},
        {title: '消费次数', dataIndex: 'orderCount', search: false, width: 100},
        {title: '消费金额', dataIndex: 'orderAmount', search: false, width: 110},
        {title: '注册时间', dataIndex: 'regTime', search: false, width: 170, render: (_, r) => formatUnixTime(r.regTime)},
        {
            /** 对齐原版 List.vue 160-199 行：操作列仅 查看 / 查看订单 / 账目明细 */
            title: '操作', search: false, width: 260, fixed: 'right', render: (_, r) => (
                <div>
                    <Button type="link" icon={<EyeOutlined/>} onClick={() => openDetail(r.userId)}>查看</Button>
                    <Button type="link" icon={<ShoppingOutlined/>}
                            onClick={() => history.push(`/shop/trade/order?userId=${r.userId}`)}>查看订单</Button>
                    <Button type="link" icon={<ProfileOutlined/>} onClick={() => openAccountLog(r)}>账目明细</Button>
                </div>
            ),
        },
    ];

    return (
        <ShopPage title="会员列表" description="管理平台会员，查看资料、调整等级与资金、审核企业认证" icon={<TeamOutlined/>}>
            <ProTable<UserRecord>
                rowKey="userId"
                actionRef={actionRef}
                columns={columns}
                pagination={{defaultPageSize: 15}}
                search={{labelWidth: 'auto'}}
                toolBarRender={() => [
                    <Button key="add" type="primary" icon={<PlusOutlined/>} onClick={openCreate}>添加会员</Button>,
                    <Select key="rank" value={rankId} onChange={setRankId} style={{width: 140}} placeholder="选择等级"
                        options={[{label: '选择等级', value: 0}, ...Array.from({length: 8}, (_, i) => ({label: `等级 ${i + 1}`, value: i + 1}))]}/>,
                    <Button key="batchRank" disabled={selectedIds.length === 0} onClick={batchSetRank}>批量改等级</Button>,
                    <Typography.Text key="sel" type="secondary">已选 {selectedIds.length} 项</Typography.Text>,
                ]}
                rowSelection={{onChange: (keys) => setSelectedIds(keys.map((k) => Number(k)))}}
                request={async (params) => {
                    const res = await listUsers({
                        keyword: params.keyword,
                        fromTag: params.fromTag,
                        pageNum: params.current,
                        pageSize: params.pageSize,
                        sortField: params.sortField,
                        sortOrder: params.sortOrder,
                    });
                    return {data: res.rows, total: res.total, success: true};
                }}
            />
            <Drawer title={accountLogUser ? `会员 ${accountLogUser.username} 的账目明细` : '账目明细'}
                    open={!!accountLogUser} onClose={() => setAccountLogUser(null)} width={900} destroyOnClose>
                {accountLogUser && (
                    <AccountLog userId={accountLogUser.userId} username={accountLogUser.username}
                                refreshKey={logRefreshKey} initialFromTag={accountLogType}
                                onAdjust={() => { const u = accountLogUser; setAccountLogUser(null); setFundUser(u); setFundType(accountLogType < 3 ? 1 : 3); setFundOpen(true); }}/>
                )}
            </Drawer>
            <Modal title="添加会员" open={editOpen} onOk={submitEdit} onCancel={() => setEditOpen(false)} destroyOnClose width={560}>
                <Form form={form} layout="vertical">
                    <Form.Item name="username" label="用户名" rules={[{required: true, message: '请输入用户名'}]}>
                        <Input/>
                    </Form.Item>
                    <Form.Item name="nickname" label="昵称"><Input/></Form.Item>
                    <Form.Item name="mobile" label="手机号"><Input/></Form.Item>
                    <Form.Item name="email" label="邮箱"><Input/></Form.Item>
                    <Form.Item name="password" label="初始密码" extra="留空则默认为 123456">
                        <Input.Password/>
                    </Form.Item>
                    <Form.Item name="rankId" label="会员等级"><InputNumber style={{width: '100%'}} min={0}/></Form.Item>
                </Form>
            </Modal>
            <UserFundModal
                user={fundUser}
                type={fundType}
                open={fundOpen}
                onClose={() => setFundOpen(false)}
                onChanged={() => actionRef.current?.reload()}
            />
            {/* 严格对齐原版 Detail.vue 的五张 container-card：基本信息 / 会员资料 / 收货信息 / 资金信息 / 积分信息 */}
            <UserDetailDrawer
                userId={detailId}
                open={!!detailId}
                title="会员详情"
                width={800}
                onClose={() => setDetailId(null)}
                onChanged={() => actionRef.current?.reload()}
            />
        </ShopPage>
    );
}
