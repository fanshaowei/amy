import {DeleteOutlined, EyeOutlined, MessageOutlined} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {ProTable} from '@ant-design/pro-components';
import type {ProColumns} from '@ant-design/pro-components';
import {Button, Descriptions, Drawer, Image, Modal, Tag, Typography, message} from 'antd';
import {useRef, useState} from 'react';
import {formatUnixTime} from '@/services/shop/common';
import {listFeedbacks, getFeedback, updateFeedback, deleteFeedback} from '@/services/shop/user';
import type {FeedbackRecord} from '@/services/shop/user';

export default function FeedbackPage() {
    const actionRef = useRef<any>();
    const [detail, setDetail] = useState<FeedbackRecord | null>(null);
    const [reply, setReply] = useState<FeedbackRecord | null>(null);
    const [replyText, setReplyText] = useState('');

    const openDetail = async (id: number) => setDetail(await getFeedback(id));

    const submitReply = async () => {
        if (!reply) return;
        const ok = await updateFeedback({id: reply.id, content: reply.content, status: 1, complaintInfo: replyText});
        if (ok) {
            message.success('回复成功');
            setReply(null);
            setReplyText('');
            actionRef.current?.reload();
        } else message.error('回复失败');
    };

    const remove = (id: number) => {
        Modal.confirm({
            title: '确认删除该留言？',
            onOk: async () => {
                const ok = await deleteFeedback(id);
                if (ok) { message.success('删除成功'); actionRef.current?.reload(); }
            },
        });
    };

    const columns: ProColumns<FeedbackRecord>[] = [
        {title: 'ID', dataIndex: 'id', search: false, width: 70},
        {title: '标题', dataIndex: 'title', ellipsis: true},
        {title: '留言人', dataIndex: 'username', search: false, width: 120},
        {title: '联系方式', search: false, width: 150, render: (_, r) => r.mobile || r.email || '-'},
        {title: '类型', dataIndex: 'type', search: false, width: 100, valueEnum: {0: {text: '留言'}, 1: {text: '投诉'}, 2: {text: '咨询'}}},
        {title: '状态', dataIndex: 'status', width: 100, valueEnum: {0: {text: '待处理', status: 'Error'}, 1: {text: '已处理', status: 'Success'}}},
        {title: '提交时间', dataIndex: 'addTime', search: false, width: 170, render: (_, r) => formatUnixTime(r.addTime)},
        {title: '操作', search: false, width: 150, render: (_, r) => (
            <div>
                <Button type="link" icon={<EyeOutlined/>} onClick={() => openDetail(r.id)}>查看</Button>
                <Button type="link" icon={<MessageOutlined/>} onClick={() => { setReply(r); setReplyText(r.complaintInfo ?? ''); }}>回复</Button>
                <Button type="link" danger icon={<DeleteOutlined/>} onClick={() => remove(r.id)}/>
            </div>
        )},
    ];

    return (
        <ShopPage title="会员留言" description="查看并回复会员留言、投诉与订单咨询" icon={<MessageOutlined/>}>
            <ProTable<FeedbackRecord>
                rowKey="id"
                actionRef={actionRef}
                columns={columns}
                pagination={{defaultPageSize: 15}}
                search={{labelWidth: 'auto'}}
                request={async (params) => {
                    const res = await listFeedbacks({
                        keyword: params.keyword,
                        type: params.type,
                        status: params.status,
                        pageNum: params.current,
                        pageSize: params.pageSize,
                    });
                    return {data: res.rows, total: res.total, success: true};
                }}
            />
            <Drawer title="留言详情" open={!!detail} onClose={() => setDetail(null)} width={560}>
                {detail && (
                    <Descriptions column={1} bordered size="small">
                        <Descriptions.Item label="标题">{detail.title}</Descriptions.Item>
                        <Descriptions.Item label="留言人">{detail.username || '-'}</Descriptions.Item>
                        <Descriptions.Item label="联系方式">{detail.mobile || detail.email || '-'}</Descriptions.Item>
                        <Descriptions.Item label="状态"><Tag color={detail.status === 1 ? 'success' : 'warning'}>{detail.status === 1 ? '已处理' : '待处理'}</Tag></Descriptions.Item>
                        <Descriptions.Item label="提交时间">{formatUnixTime(detail.addTime)}</Descriptions.Item>
                        <Descriptions.Item label="内容"><Typography.Paragraph>{detail.content}</Typography.Paragraph></Descriptions.Item>
                        {detail.feedbackPics && (
                            <Descriptions.Item label="图片">
                                {safePics(detail.feedbackPics).map((p, i) => <Image key={i} src={p} width={80} height={80} style={{objectFit: 'cover', marginRight: 8}}/>)}
                            </Descriptions.Item>
                        )}
                        <Descriptions.Item label="回复">{detail.complaintInfo || '-'}</Descriptions.Item>
                    </Descriptions>
                )}
            </Drawer>
            <Modal title="回复留言" open={!!reply} onOk={submitReply} onCancel={() => setReply(null)} destroyOnClose>
                <Typography.Paragraph type="secondary">原内容：{reply?.content}</Typography.Paragraph>
                <Typography.Text>回复内容：</Typography.Text>
                <textarea
                    value={replyText}
                    onChange={(e) => setReplyText(e.target.value)}
                    rows={4}
                    style={{width: '100%', marginTop: 8, padding: 8, borderRadius: 6, border: '1px solid #d9d9d9'}}
                />
            </Modal>
        </ShopPage>
    );
}

function safePics(json: string): string[] {
    try {
        const arr = JSON.parse(json);
        return Array.isArray(arr) ? arr.map((x) => (typeof x === 'string' ? x : x.pic_url || x.picUrl || '')) : [];
    } catch { return []; }
}
