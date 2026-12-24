import {EditOutlined} from '@ant-design/icons';
import {Avatar, Button, Drawer, Form, Input, InputNumber, Modal, Select, Space, Typography, message} from 'antd';
import {useEffect, useState} from 'react';
import {formatUnixTime} from '@/services/shop/common';
import {fundManagement, getUser, updateUser} from '@/services/shop/user';
import type {UserRecord} from '@/services/shop/user';
import AccountLog from './AccountLog';
import './UserDetailDrawer.less';

/** 对齐原版 MobileCard.vue：手机号保留前 3 后 4，中间以 * 脱敏 */
const maskMobile = (v?: string) => v ? v.replace(/(\d{3})\d{4}(\d{4})/, '$1****$2') : '--';
/** 对齐原版 UserCard.vue：用户名若是手机号同样脱敏 */
const maskUser = (v?: string) => /^1[3-9]\d{9}$/.test(v ?? '') ? maskMobile(v) : (v ?? '');
/** 对齐原版 priceFormat：¥ + 两位小数 */
const priceFormat = (v?: number) => `¥${Number(v ?? 0).toFixed(2)}`;

export interface UserDetailDrawerProps {
    userId: number | null;
    open: boolean;
    onClose: () => void;
    /** 原版各入口 DialogForm 标题：用户信息 */
    title?: string;
    width?: number;
    onChanged?: () => void;
}

/**
 * 严格对齐原版 Tigshop-Admin user/user/Detail.vue 的五张 container-card：
 * 基本信息 / 会员资料 / 收货信息 / 资金信息 / 积分信息，
 * 以及卡片上的编辑（user/user/Info）、管理（user/user/EditAccount）、明细（user/user/AccountLog）。
 */
export default function UserDetailDrawer({
    userId,
    open,
    onClose,
    title = '用户信息',
    width = 600,
    onChanged,
}: UserDetailDrawerProps) {
    const [detail, setDetail] = useState<UserRecord | null>(null);
    const [loading, setLoading] = useState(false);

    const [editOpen, setEditOpen] = useState(false);
    const [editForm] = Form.useForm();

    /** 对齐原版 EditAccount.vue 的 type：1 资金账户（余额/冻结），3 积分账户（成长/消费积分） */
    const [fundOpen, setFundOpen] = useState(false);
    const [fundType, setFundType] = useState(1);

    const [accountLogOpen, setAccountLogOpen] = useState(false);
    const [accountLogType, setAccountLogType] = useState(1);
    const [logRefreshKey, setLogRefreshKey] = useState(0);

    const fetchDetail = async (id: number) => {
        setLoading(true);
        try {
            setDetail(await getUser(id));
        } catch {
            // 全局拦截器已提示错误
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        if (!open || !userId) return;
        setDetail(null);
        void fetchDetail(userId);
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [open, userId]);

    const openEdit = () => {
        if (!detail) return;
        editForm.setFieldsValue({
            username: detail.username,
            nickname: detail.nickname,
            mobile: detail.mobile,
            email: detail.email,
            rankId: detail.rankId,
            wechatImg: detail.wechatImg,
        });
        setEditOpen(true);
    };

    const submitEdit = async () => {
        if (!detail) return;
        const values = await editForm.validateFields();
        const payload: Record<string, unknown> = {
            user_id: detail.userId,
            nickname: values.nickname,
            mobile: values.mobile,
            email: values.email,
            rank_id: values.rankId,
            wechat_img: values.wechatImg,
        };
        if (values.password) payload.password = values.password;
        try {
            const ok = await updateUser(payload);
            if (ok) {
                message.success('保存成功');
                setEditOpen(false);
                await fetchDetail(detail.userId);
                onChanged?.();
            } else {
                message.error('保存失败');
            }
        } catch {
            // 全局拦截器已提示错误
        }
    };

    const openFund = (type: number) => {
        setFundType(type);
        setFundOpen(true);
    };

    return (
        <>
            <Drawer
                title={title}
                open={open}
                onClose={onClose}
                width={width}
                destroyOnClose
                rootClassName="user-detail-drawer"
            >
                {!detail && loading && <div className="user-detail-loading">加载中...</div>}
                {detail && (
                    <div className="user-detail">
                        <div className="user-detail-card">
                            <div className="user-detail-card-head">
                                <span className="user-detail-card-title">基本信息</span>
                                <Button type="link" size="small" icon={<EditOutlined/>} onClick={openEdit}>编辑</Button>
                            </div>
                            <div className="user-detail-basic">
                                <Avatar src={detail.avatar} size={64}>{detail.username?.[0]}</Avatar>
                                <div className="user-detail-basic-info">
                                    <div className="user-detail-name">{maskUser(detail.username)}</div>
                                    <div className="user-detail-rank">等级：{detail.rankName || '--'}</div>
                                    <div className="user-detail-meta">
                                        <span><span className="user-detail-label">昵称：</span>{detail.nickname || '--'}</span>
                                        <span><span className="user-detail-label">手机号：</span>{maskMobile(detail.mobile)}</span>
                                        <span><span className="user-detail-label">邮箱地址：</span>{detail.email || '--'}</span>
                                    </div>
                                </div>
                            </div>
                        </div>
                        <div className="user-detail-card">
                            <div className="user-detail-card-head">
                                <span className="user-detail-card-title">会员资料</span>
                            </div>
                            <div className="user-detail-grid is-two">
                                <span className="user-detail-field"><span className="user-detail-label">生日：</span>{detail.birthday || '--'}</span>
                                <span className="user-detail-field"><span className="user-detail-label">注册时间：</span>{formatUnixTime(detail.regTime)}</span>
                            </div>
                        </div>
                        <div className="user-detail-card">
                            <div className="user-detail-card-head">
                                <span className="user-detail-card-title">收货信息</span>
                            </div>
                            <div className="user-detail-grid">
                                <span className="user-detail-field"><span className="user-detail-label">收货人：</span>{detail.userAddress?.consignee || '--'}</span>
                                <span className="user-detail-field"><span className="user-detail-label">联系方式：</span>{detail.userAddress?.mobile || '--'}</span>
                                <span className="user-detail-field"><span className="user-detail-label">邮箱地址：</span>{detail.userAddress?.email || '--'}</span>
                                <span className="user-detail-field is-full">
                                    <span className="user-detail-label">所在地区：</span>
                                    {[...(detail.userAddress?.regionNames ?? []), detail.userAddress?.address].filter(Boolean).join(' ') || '--'}
                                </span>
                            </div>
                        </div>
                        <div className="user-detail-card">
                            <div className="user-detail-card-head">
                                <span className="user-detail-card-title">资金信息</span>
                                <Space size={4}>
                                    <Button type="link" size="small" onClick={() => openFund(1)}>管理</Button>
                                    <Button type="link" size="small" onClick={() => { setAccountLogType(1); setAccountLogOpen(true); }}>明细</Button>
                                </Space>
                            </div>
                            <div className="user-detail-stats">
                                <div className="user-detail-stat">
                                    <div className="user-detail-stat-label">可用资金</div>
                                    <div className="user-detail-stat-value">{priceFormat(detail.balance)}</div>
                                </div>
                                <div className="user-detail-stat">
                                    <div className="user-detail-stat-label">冻结资金</div>
                                    <div className="user-detail-stat-value">{priceFormat(detail.frozenBalance)}</div>
                                </div>
                            </div>
                        </div>
                        <div className="user-detail-card">
                            <div className="user-detail-card-head">
                                <span className="user-detail-card-title">积分信息</span>
                                <Space size={4}>
                                    <Button type="link" size="small" onClick={() => openFund(3)}>管理</Button>
                                    <Button type="link" size="small" onClick={() => { setAccountLogType(3); setAccountLogOpen(true); }}>明细</Button>
                                </Space>
                            </div>
                            <div className="user-detail-stats">
                                <div className="user-detail-stat">
                                    <div className="user-detail-stat-label">成长积分</div>
                                    <div className="user-detail-stat-value">{detail.growthPoints ?? 0}</div>
                                </div>
                                <div className="user-detail-stat">
                                    <div className="user-detail-stat-label">消费积分</div>
                                    <div className="user-detail-stat-value">{detail.points ?? 0}</div>
                                </div>
                            </div>
                        </div>
                    </div>
                )}
            </Drawer>

            <Modal title="编辑会员" open={editOpen} onOk={submitEdit} onCancel={() => setEditOpen(false)} destroyOnClose width={560}>
                <Form form={editForm} layout="vertical">
                    <Form.Item name="username" label="用户名">
                        <Input disabled/>
                    </Form.Item>
                    <Form.Item name="nickname" label="昵称"><Input/></Form.Item>
                    <Form.Item name="mobile" label="手机号"><Input/></Form.Item>
                    <Form.Item name="email" label="邮箱"><Input/></Form.Item>
                    <Form.Item name="rankId" label="会员等级"><InputNumber style={{width: '100%'}} min={0}/></Form.Item>
                </Form>
            </Modal>

            <UserFundModal
                user={detail}
                type={fundType}
                open={fundOpen}
                onClose={() => setFundOpen(false)}
                onChanged={async () => {
                    setLogRefreshKey((k) => k + 1);
                    if (detail) await fetchDetail(detail.userId);
                    onChanged?.();
                }}
            />

            <Drawer
                title={detail ? `会员 ${detail.username} 的账目明细` : '账目明细'}
                open={accountLogOpen}
                onClose={() => setAccountLogOpen(false)}
                width={900}
                destroyOnClose
            >
                {detail && (
                    <AccountLog
                        userId={detail.userId}
                        username={detail.username}
                        refreshKey={logRefreshKey}
                        initialFromTag={accountLogType}
                        onAdjust={() => {
                            setAccountLogOpen(false);
                            openFund(accountLogType < 3 ? 1 : 3);
                        }}
                    />
                )}
            </Drawer>
        </>
    );
}


export interface UserFundModalProps {
    user: UserRecord | null;
    /** 1 资金账户（余额/冻结），3 积分账户（成长/消费积分） */
    type: number;
    open: boolean;
    onClose: () => void;
    onChanged?: () => void;
}

/** 对齐原版 Tigshop-Admin user/user/EditAccount.vue 的资金/积分调整弹窗 */
export function UserFundModal({user, type, open, onClose, onChanged}: UserFundModalProps) {
    const [form] = Form.useForm();

    useEffect(() => {
        if (open) form.resetFields();
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [open, type]);

    const submit = async () => {
        if (!user) return;
        const values = await form.validateFields();
        try {
            const ok = await fundManagement(user.userId, values);
            if (ok) {
                message.success('调整成功');
                onClose();
                onChanged?.();
            } else {
                message.error('调整失败');
            }
        } catch {
            // 全局拦截器已提示错误
        }
    };

    return (
        <Modal title="资金管理" open={open} onOk={submit} onCancel={onClose} destroyOnClose width={600}>
            <Form form={form} layout="vertical" initialValues={{
                typeBalance: 1, balance: 0,
                typeFrozenBalance: 1, frozenBalance: 0,
                typePoints: 1, points: 0,
                typeGrowthPoints: 1, growthPoints: 0,
            }}>
                <Form.Item label="当前会员"><span>{user?.username}</span></Form.Item>
                <Form.Item name="changeDesc" label="帐户变动原因" rules={[{required: true, message: '请填写资金变动说明'}]}>
                    <Input placeholder="如：后台补偿"/>
                </Form.Item>
                {type < 3 && (
                    <>
                        <Form.Item label="可用资金帐户">
                            <Space.Compact style={{width: '100%'}}>
                                <Form.Item name="typeBalance" noStyle>
                                    <Select style={{width: 90}} options={[{label: '增加', value: 1}, {label: '减少', value: 2}]}/>
                                </Form.Item>
                                <Form.Item name="balance" noStyle>
                                    <InputNumber style={{width: '100%'}} min={0} precision={2}/>
                                </Form.Item>
                            </Space.Compact>
                            <Typography.Text type="secondary">当前值：¥{user?.balance ?? 0}</Typography.Text>
                        </Form.Item>
                        <Form.Item label="冻结资金帐户">
                            <Space.Compact style={{width: '100%'}}>
                                <Form.Item name="typeFrozenBalance" noStyle>
                                    <Select style={{width: 90}} options={[{label: '增加', value: 1}, {label: '减少', value: 2}]}/>
                                </Form.Item>
                                <Form.Item name="frozenBalance" noStyle>
                                    <InputNumber style={{width: '100%'}} min={0} precision={2}/>
                                </Form.Item>
                            </Space.Compact>
                            <Typography.Text type="secondary">当前值：¥{user?.frozenBalance ?? 0}</Typography.Text>
                        </Form.Item>
                    </>
                )}
                {type > 2 && (
                    <>
                        <Form.Item label="成长积分帐户">
                            <Space.Compact style={{width: '100%'}}>
                                <Form.Item name="typeGrowthPoints" noStyle>
                                    <Select style={{width: 90}} options={[{label: '增加', value: 1}, {label: '减少', value: 2}]}/>
                                </Form.Item>
                                <Form.Item name="growthPoints" noStyle>
                                    <InputNumber style={{width: '100%'}} min={0}/>
                                </Form.Item>
                            </Space.Compact>
                            <Typography.Text type="secondary">当前值：{user?.growthPoints ?? 0}</Typography.Text>
                        </Form.Item>
                        <Form.Item label="消费积分帐户">
                            <Space.Compact style={{width: '100%'}}>
                                <Form.Item name="typePoints" noStyle>
                                    <Select style={{width: 90}} options={[{label: '增加', value: 1}, {label: '减少', value: 2}]}/>
                                </Form.Item>
                                <Form.Item name="points" noStyle>
                                    <InputNumber style={{width: '100%'}} min={0}/>
                                </Form.Item>
                            </Space.Compact>
                            <Typography.Text type="secondary">当前值：{user?.points ?? 0}</Typography.Text>
                        </Form.Item>
                    </>
                )}
            </Form>
        </Modal>
    );
}
