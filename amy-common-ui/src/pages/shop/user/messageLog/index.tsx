import {DeleteOutlined, EditOutlined, MailOutlined, PlusOutlined, RollbackOutlined} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {ProTable} from '@ant-design/pro-components';
import type {ProColumns} from '@ant-design/pro-components';
import {Button, Form, Input, InputNumber, Modal, Tag, Typography, message} from 'antd';
import {useRef, useState} from 'react';
import {formatUnixTime} from '@/services/shop/common';
import {listMessageLogs, getMessageLog, createMessageLog, updateMessageLog, recallMessageLog, deleteMessageLog} from '@/services/shop/user';
import type {MessageLogRecord} from '@/services/shop/user';

export default function MessageLogPage() {
    const actionRef = useRef<any>();
    const [form] = Form.useForm();
    const [open, setOpen] = useState(false);
    const [editing, setEditing] = useState<MessageLogRecord | null>(null);

    const openCreate = () => {
        setEditing(null);
        form.resetFields();
        setOpen(true);
    };
    const openEdit = async (id: number) => {
        const item = await getMessageLog(id);
        setEditing(item);
        form.setFieldsValue({
            messageTitle: item.messageTitle,
            messageContent: item.messageContent,
            messageLink: item.messageLink,
            userIds: item.userIds,
            userRank: item.userRank,
            messageType: item.messageType,
        });
        setOpen(true);
    };
    const submit = async () => {
        const values = await form.validateFields();
        const ok = editing
            ? await updateMessageLog({...editing, ...values})
            : await createMessageLog({...values, sendUserType: 0});
        if (ok) { message.success('保存成功'); setOpen(false); actionRef.current?.reload(); }
        else message.error('保存失败');
    };
    const recall = (id: number) => {
        Modal.confirm({
            title: '确认撤回该站内信？撤回后将删除已投递给会员的消息。',
            onOk: async () => {
                const ok = await recallMessageLog(id);
                if (ok) { message.success('已撤回'); actionRef.current?.reload(); }
            },
        });
    };
    const remove = (id: number) => {
        Modal.confirm({
            title: '确认删除该站内信？',
            onOk: async () => {
                const ok = await deleteMessageLog(id);
                if (ok) { message.success('删除成功'); actionRef.current?.reload(); }
            },
        });
    };

    const columns: ProColumns<MessageLogRecord>[] = [
        {title: 'ID', dataIndex: 'messageLogId', search: false, width: 80},
        {title: '标题', dataIndex: 'messageTitle', ellipsis: true},
        {title: '内容', dataIndex: 'messageContent', search: false, ellipsis: true},
        {title: '接收用户 ID', dataIndex: 'userIds', search: false, width: 150, render: (_, r) => r.userIds || '按等级群发'},
        {title: '等级', dataIndex: 'userRank', search: false, width: 90},
        {title: '状态', dataIndex: 'isRecall', search: false, width: 90, render: (_, r) => (
            <Tag color={r.isRecall === 1 ? 'default' : 'success'}>{r.isRecall === 1 ? '已撤回' : '正常'}</Tag>
        )},
        {title: '发送时间', dataIndex: 'sendTime', search: false, width: 170, render: (_, r) => formatUnixTime(r.sendTime)},
        {title: '操作', search: false, width: 200, render: (_, r) => (
            <div>
                <Button type="link" icon={<EditOutlined/>} onClick={() => openEdit(r.messageLogId)}>编辑</Button>
                {r.isRecall !== 1 && <Button type="link" icon={<RollbackOutlined/>} onClick={() => recall(r.messageLogId)}>撤回</Button>}
                <Button type="link" danger icon={<DeleteOutlined/>} onClick={() => remove(r.messageLogId)}/>
            </div>
        )},
    ];

    return (
        <ShopPage title="站内信" description="向指定会员或会员等级群发站内消息，可撤回已投递消息" icon={<MailOutlined/>}>
            <ProTable<MessageLogRecord>
                rowKey="messageLogId"
                actionRef={actionRef}
                columns={columns}
                pagination={{defaultPageSize: 15}}
                search={{labelWidth: 'auto'}}
                toolBarRender={() => [<Button key="create" type="primary" icon={<PlusOutlined/>} onClick={openCreate}>发送站内信</Button>]}
                request={async (params) => {
                    const res = await listMessageLogs({keyword: params.keyword, pageNum: params.current, pageSize: params.pageSize});
                    return {data: res.rows, total: res.total, success: true};
                }}
            />
            <Modal title={editing ? '编辑站内信' : '发送站内信'} open={open} onOk={submit} onCancel={() => setOpen(false)} destroyOnClose width={600}>
                <Form form={form} layout="vertical">
                    <Form.Item name="messageTitle" label="标题" rules={[{required: true, message: '请输入标题'}]}>
                        <Input/>
                    </Form.Item>
                    <Form.Item name="messageContent" label="内容" rules={[{required: true, message: '请输入内容'}]}>
                        <Input.TextArea rows={4}/>
                    </Form.Item>
                    <Form.Item name="messageLink" label="跳转链接">
                        <Input placeholder="可选"/>
                    </Form.Item>
                    <Form.Item name="userIds" label="接收会员 ID" extra="多个用逗号分隔，留空则按会员等级群发">
                        <Input placeholder="如 1,2,3"/>
                    </Form.Item>
                    <Form.Item name="userRank" label="会员等级 ID" extra="留接收用户 ID 时此项无效">
                        <InputNumber style={{width: '100%'}} min={0}/>
                    </Form.Item>
                    <Form.Item name="messageType" label="消息类型">
                        <InputNumber style={{width: '100%'}} min={0}/>
                    </Form.Item>
                </Form>
                <Typography.Text type="secondary">提示：按等级群发需会员筛选投递，当前版本先支持按会员 ID 精确发送。</Typography.Text>
            </Modal>
        </ShopPage>
    );
}
