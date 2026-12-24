import {CrownOutlined, EditOutlined} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {ProTable} from '@ant-design/pro-components';
import type {ProColumns} from '@ant-design/pro-components';
import {Button, Image, Modal, Form, InputNumber, Input, message, Tag} from 'antd';
import {useRef, useState} from 'react';
import {listUserRanks, getUserRank, updateUserRank} from '@/services/shop/user';
import type {UserRankRecord} from '@/services/shop/user';

export default function LevelPage() {
    const [form] = Form.useForm();
    const [open, setOpen] = useState(false);
    const [editing, setEditing] = useState<UserRankRecord | null>(null);
    const actionRef = useRef<any>();

    const openEdit = async (id: number) => {
        const rank = await getUserRank(id);
        setEditing(rank);
        form.setFieldsValue({
            rankName: rank.rankName,
            minGrowthPoints: rank.minGrowthPoints,
            maxGrowthPoints: rank.maxGrowthPoints,
            discount: rank.discount,
            rankPoint: rank.rankPoint,
            freeShipping: rank.freeShipping,
            showPrice: rank.showPrice,
            rankLevel: rank.rankLevel,
        });
        setOpen(true);
    };

    const submit = async () => {
        const values = await form.validateFields();
        const ok = await updateUserRank({...(editing ?? {}), ...values});
        if (ok) {
            message.success('保存成功');
            setOpen(false);
            actionRef.current?.reload();
        } else {
            message.error('保存失败');
        }
    };

    const columns: ProColumns<UserRankRecord>[] = [
        {title: '等级 ID', dataIndex: 'rankId', search: false, width: 90},
        {title: '等级名称', dataIndex: 'rankName', search: false, width: 140,
            render: (_, r) => (<div style={{display: 'flex', alignItems: 'center', gap: 8}}>
                {r.rankIco ? <Image src={r.rankIco} width={28} height={28} style={{objectFit: 'contain'}} preview={false}/> : null}
                <span>{r.rankName}</span>
            </div>)},
        {title: '成长值区间', search: false, width: 180, render: (_, r) => `${r.minGrowthPoints ?? 0} ~ ${r.maxGrowthPoints ?? 0}`},
        {title: '折扣', dataIndex: 'discount', search: false, width: 90, render: (_, r) => <Tag color="blue">{r.discount ?? 0} 折</Tag>},
        {title: '等级积分', dataIndex: 'rankPoint', search: false, width: 100},
        {title: '免运费', dataIndex: 'freeShipping', search: false, width: 90, valueEnum: {0: {text: '否'}, 1: {text: '是'}}},
        {title: '显示价格', dataIndex: 'showPrice', search: false, width: 100, valueEnum: {0: {text: '否'}, 1: {text: '是'}}},
        {title: '操作', search: false, width: 90, render: (_, r) => (
            <Button type="link" icon={<EditOutlined/>} onClick={() => openEdit(r.rankId)}>编辑</Button>
        )},
    ];

    return (
        <ShopPage title="会员等级" description="会员等级体系与折扣权益设置，等级由成长值自动匹配" icon={<CrownOutlined/>}>
            <ProTable<UserRankRecord>
                rowKey="rankId"
                actionRef={actionRef}
                columns={columns}
                pagination={{defaultPageSize: 15}}
                search={false}
                request={async () => {
                    const res = await listUserRanks();
                    return {data: res.rows, total: res.total, success: true};
                }}
            />
            <Modal title="编辑会员等级" open={open} onOk={submit} onCancel={() => setOpen(false)} destroyOnClose>
                <Form form={form} layout="vertical">
                    <Form.Item name="rankName" label="等级名称" rules={[{required: true, message: '请输入等级名称'}]}>
                        <Input/>
                    </Form.Item>
                    <Form.Item name="rankLevel" label="等级标识">
                        <Input placeholder="如 VIP1"/>
                    </Form.Item>
                    <Form.Item name="minGrowthPoints" label="最小成长值">
                        <InputNumber style={{width: '100%'}} min={0}/>
                    </Form.Item>
                    <Form.Item name="maxGrowthPoints" label="最大成长值">
                        <InputNumber style={{width: '100%'}} min={0}/>
                    </Form.Item>
                    <Form.Item name="discount" label="折扣">
                        <InputNumber style={{width: '100%'}} min={0} max={10} step={0.1}/>
                    </Form.Item>
                    <Form.Item name="rankPoint" label="等级积分">
                        <Input/>
                    </Form.Item>
                    <Form.Item name="freeShipping" label="免运费">
                        <InputNumber style={{width: '100%'}} min={0} max={1}/>
                    </Form.Item>
                    <Form.Item name="showPrice" label="显示会员价">
                        <InputNumber style={{width: '100%'}} min={0} max={1}/>
                    </Form.Item>
                </Form>
            </Modal>
        </ShopPage>
    );
}
