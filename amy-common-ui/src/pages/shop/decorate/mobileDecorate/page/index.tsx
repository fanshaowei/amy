import {
    CopyOutlined,
    DeleteOutlined,
    EditOutlined,
    EllipsisOutlined,
    FileTextOutlined,
    ImportOutlined,
    PlusOutlined,
    ShareAltOutlined,
} from '@ant-design/icons';
import {ProTable} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import {
    App,
    Button,
    Drawer,
    Dropdown,
    Form,
    Input,
    Modal,
    Popconfirm,
    Space,
    Tag,
    Typography,
} from 'antd';
import {useRef, useState} from 'react';
import {PermissionButton} from '@/components/PermissionButton';
import {formatUnixTime} from '@/services/shop/common';
import {
    batchDeleteMobileDecoratePages,
    copyMobileDecoratePage,
    createMobileDecoratePage,
    deleteMobileDecoratePage,
    importMobileDecorate,
    listMobileDecoratePages,
    setMobileDecorateHome,
    shareMobileDecorate,
    updateMobileDecorateField,
    updateMobileDecoratePage,
} from '@/services/shop/decorate';
import type {MobileDecorateForm, MobileDecoratePage} from '@/services/shop/decorate';
import {ShopPage} from '../../../ShopPage';
import './index.less';

const EDIT_PERM = 'shop:mobileDecorate:edit';

/** 对齐原版 PopForm：点击页面名称行内修改 decorateTitle */
function InlineTitle({
    value,
    onSave,
}: {
    value: string;
    onSave: (next: string) => Promise<void>;
}) {
    const [editing, setEditing] = useState(false);
    const [draft, setDraft] = useState(value);
    const [saving, setSaving] = useState(false);

    const submit = async () => {
        const next = draft.trim();
        if (!next || next === value) {
            setEditing(false);
            setDraft(value);
            return;
        }
        setSaving(true);
        try {
            await onSave(next);
            setEditing(false);
        } finally {
            setSaving(false);
        }
    };

    if (editing) {
        return (
            <Space.Compact className="decorate-page-inline-title">
                <Input
                    size="small"
                    value={draft}
                    maxLength={50}
                    autoFocus
                    onChange={(e) => setDraft(e.target.value)}
                    onPressEnter={() => void submit()}
                />
                <Button size="small" type="primary" loading={saving} onClick={() => void submit()}>确定</Button>
                <Button size="small" onClick={() => { setEditing(false); setDraft(value); }}>取消</Button>
            </Space.Compact>
        );
    }
    return (
        <Typography.Link
            className="decorate-page-title-link"
            onClick={() => { setDraft(value); setEditing(true); }}
            title="点击修改页面名称"
        >
            {value}
        </Typography.Link>
    );
}

export default function MobileDecoratePageList() {
    const {message, modal} = App.useApp();
    const actionRef = useRef<ActionType>();
    const [form] = Form.useForm<MobileDecorateForm>();
    const [drawerOpen, setDrawerOpen] = useState(false);
    const [editing, setEditing] = useState<MobileDecoratePage | null>(null);
    const [submitting, setSubmitting] = useState(false);
    const [keyword, setKeyword] = useState('');
    const [selected, setSelected] = useState<React.Key[]>([]);
    const [importOpen, setImportOpen] = useState(false);
    const [importUrl, setImportUrl] = useState('');
    const [importing, setImporting] = useState(false);

    const openEditor = (row: MobileDecoratePage) => {
        const url = `${window.location.origin}${window.location.pathname}#/shop/decorate/editor?id=${row.decorateId}&title=${encodeURIComponent(row.decorateTitle || '')}`;
        window.open(url, '_blank');
    };

    const openForm = (record?: MobileDecoratePage) => {
        setEditing(record ?? null);
        form.resetFields();
        if (record) {
            form.setFieldsValue({id: record.decorateId, decorateTitle: record.decorateTitle, decorateType: record.decorateType});
        } else {
            form.setFieldsValue({decorateType: 1});
        }
        setDrawerOpen(true);
    };

    const submitForm = async () => {
        const values = await form.validateFields();
        setSubmitting(true);
        try {
            if (editing) {
                await updateMobileDecoratePage({...values, id: editing.decorateId});
            } else {
                await createMobileDecoratePage(values);
            }
            message.success('操作成功');
            setDrawerOpen(false);
            actionRef.current?.reload();
        } finally {
            setSubmitting(false);
        }
    };

    const onShare = async (row: MobileDecoratePage) => {
        try {
            const result = await shareMobileDecorate(row.decorateId);
            const link = `${window.location.protocol}//${window.location.host}${result.apiUrl}`;
            if (navigator.clipboard?.writeText) {
                await navigator.clipboard.writeText(link);
            }
            message.success('分享链接已经复制到剪贴板, 导入时可直接粘贴使用');
        } catch {
            message.error('分享失败');
        }
    };

    const onImport = async () => {
        const url = importUrl.trim();
        if (!url) {
            message.warning('请粘贴分享链接');
            return;
        }
        setImporting(true);
        try {
            await importMobileDecorate(url);
            message.success('操作成功');
            setImportOpen(false);
            setImportUrl('');
            actionRef.current?.reload();
        } finally {
            setImporting(false);
        }
    };

    const columns: ProColumns<MobileDecoratePage>[] = [
        {
            title: '页面名称',
            dataIndex: 'decorateTitle',
            width: 300,
            sorter: true,
            render: (_, row) => (
                <Space size={6} wrap>
                    <InlineTitle
                        value={row.decorateTitle || ''}
                        onSave={async (next) => {
                            await updateMobileDecorateField(row.decorateId, 'decorate_title', next);
                            message.success('操作成功');
                            actionRef.current?.reload();
                        }}
                    />
                    {row.isHome === 1 ? <Tag color="success" style={{marginInlineEnd: 0}}>首页</Tag> : null}
                </Space>
            ),
        },
        {
            title: '发布状态',
            dataIndex: 'status',
            width: 150,
            sorter: true,
            search: false,
            render: (_, row) => (row.status === 1 ? '已发布' : '未发布'),
        },
        {
            title: '更新时间',
            dataIndex: 'updateTime',
            sorter: true,
            search: false,
            render: (_, row) => formatUnixTime(row.updateTime),
        },
        {
            title: '操作',
            valueType: 'option',
            width: 220,
            fixed: 'right',
            render: (_, row) => [
                <PermissionButton
                    key="edit"
                    type="link"
                    size="small"
                    permission={EDIT_PERM}
                    onClick={() => openEditor(row)}
                >
                    编辑
                </PermissionButton>,
                <PermissionButton
                    key="setHome"
                    type="link"
                    size="small"
                    permission={EDIT_PERM}
                    onClick={async () => {
                        await setMobileDecorateHome(row.decorateId);
                        message.success('操作成功');
                        actionRef.current?.reload();
                    }}
                >
                    设为首页
                </PermissionButton>,
                <Dropdown
                    key="more"
                    menu={{
                        items: [
                            {
                                key: 'copy',
                                icon: <CopyOutlined/>,
                                label: '复制',
                            },
                            {
                                key: 'share',
                                icon: <ShareAltOutlined/>,
                                label: '分享',
                            },
                            ...(row.isHome === 1 ? [] : [{
                                key: 'del',
                                icon: <DeleteOutlined/>,
                                danger: true,
                                label: '删除',
                            }]),
                        ],
                        onClick: async ({key}) => {
                            if (key === 'copy') {
                                await copyMobileDecoratePage(row.decorateId);
                                message.success('操作成功');
                                actionRef.current?.reload();
                            } else if (key === 'share') {
                                await onShare(row);
                            } else if (key === 'del') {
                                modal.confirm({
                                    title: `确认删除页面「${row.decorateTitle}」？`,
                                    onOk: async () => {
                                        await deleteMobileDecoratePage(row.decorateId);
                                        message.success('操作成功');
                                        actionRef.current?.reload();
                                    },
                                });
                            }
                        },
                    }}
                >
                    <Button type="link" size="small" icon={<EllipsisOutlined/>}/>
                </Dropdown>,
            ],
        },
    ];

    return (
        <ShopPage
            title="页面管理"
            description="管理移动端装修页面模板；点击编辑进入装修工具，支持新增、设为首页、复制、分享与导入"
            icon={<FileTextOutlined/>}
        >
            <div className="decorate-page-toolbar">
                <Input.Search
                    placeholder="输入页面名称"
                    allowClear
                    style={{width: 240}}
                    value={keyword}
                    onChange={(e) => setKeyword(e.target.value)}
                    onSearch={() => actionRef.current?.reload()}
                    onPressEnter={() => actionRef.current?.reload()}
                />
                <PermissionButton
                    type="primary"
                    icon={<PlusOutlined/>}
                    permission={EDIT_PERM}
                    onClick={() => openForm()}
                >
                    添加页面
                </PermissionButton>
                <Button icon={<ImportOutlined/>} onClick={() => setImportOpen(true)}>导入装修模板</Button>
                <Popconfirm
                    title="您确认要批量删除所选数据吗？"
                    onConfirm={async () => {
                        await batchDeleteMobileDecoratePages(selected);
                        message.success('批量操作执行成功！');
                        setSelected([]);
                        actionRef.current?.reload();
                    }}
                >
                    <PermissionButton danger icon={<DeleteOutlined/>} permission={EDIT_PERM} disabled={!selected.length}>
                        批量删除
                    </PermissionButton>
                </Popconfirm>
                {selected.length > 0 ? (
                    <Typography.Text type="secondary">已选择：<b>{selected.length}</b> 项</Typography.Text>
                ) : null}
            </div>
            <ProTable<MobileDecoratePage>
                rowKey="decorateId"
                actionRef={actionRef}
                columns={columns}
                search={false}
                options={false}
                pagination={{defaultPageSize: 15, showSizeChanger: true}}
                rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                request={async (params, sort) => {
                    const entry = Object.entries(sort ?? {})[0];
                    const res = await listMobileDecoratePages({
                        keyword: keyword.trim() || undefined,
                        decorate_type: 1,
                        page: params.current ?? 1,
                        size: params.pageSize ?? 15,
                        sort_field: entry?.[0],
                        sort_order: entry?.[1] === 'ascend' ? 'asc' : entry?.[1] === 'descend' ? 'desc' : undefined,
                    });
                    return {data: res.rows, total: res.total, success: true};
                }}
            />
            <Modal
                title="导入装修链接"
                open={importOpen}
                okText="确定"
                cancelText="取消"
                confirmLoading={importing}
                onCancel={() => setImportOpen(false)}
                onOk={() => void onImport()}
            >
                <Input
                    placeholder="请把分享链接粘贴在此处"
                    value={importUrl}
                    onChange={(e) => setImportUrl(e.target.value)}
                />
            </Modal>
            <Drawer
                title={editing ? '编辑页面' : '添加页面'}
                width={600}
                open={drawerOpen}
                onClose={() => setDrawerOpen(false)}
                footer={
                    <Space>
                        <Button type="primary" loading={submitting} onClick={() => void submitForm()}>提交</Button>
                        <Button onClick={() => setDrawerOpen(false)}>取消</Button>
                    </Space>
                }
            >
                <Form form={form} layout="vertical" labelCol={{style: {fontWeight: 500}}}>
                    <Form.Item
                        label="首页装修模板名称"
                        name="decorateTitle"
                        rules={[
                            {required: true, message: '首页装修模板名称不能为空!'},
                            {max: 50, message: '首页装修模板名称不能超过50个字符'},
                        ]}
                    >
                        <Input placeholder="请输入页面名称" maxLength={50}/>
                    </Form.Item>
                </Form>
            </Drawer>
        </ShopPage>
    );
}
