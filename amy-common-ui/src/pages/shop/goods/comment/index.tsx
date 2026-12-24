import {
    CloseOutlined,
    CommentOutlined,
    DeleteOutlined,
    EditOutlined,
    MessageOutlined,
    PlusOutlined,
    UploadOutlined
} from '@ant-design/icons';
import {App, Button, DatePicker, Drawer, Form, Image, Input, InputNumber, Modal, Radio, Select, Space, Switch, Tabs, Tag, Typography, Upload} from 'antd';
import type {InputRef} from 'antd';
import {ProTable} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import dayjs from 'dayjs';
import type {Dayjs} from 'dayjs';
import {useEffect, useMemo, useRef, useState} from 'react';
import {ImageUpload} from '@/components/ImageUpload';
import {PermissionButton} from '@/components/PermissionButton';
import {uploadFile} from '@/services/common/file';
import {formatUnixTime} from '@/services/shop/common';
import type {SelectOption} from '@/services/shop/common';
import {
    batchDeleteComments,
    createComment,
    deleteComment,
    getComment,
    listComments,
    replyComment,
    updateComment,
    updateCommentField
} from '@/services/shop/comment';
import type {CommentRecord, CommentShowPic} from '@/services/shop/comment';
import {listProducts} from '@/services/shop/product';
import {ShopPage} from '../../ShopPage';
import './index.less';

const RANK_OPTIONS = [1, 2, 3, 4, 5].map((value) => ({
    label: `${value}星`,
    value,
}));

const RANK_RADIO_OPTIONS = ['一', '二', '三', '四', '五'].map((name, index) => ({
    label: `${name}星`,
    value: index + 1,
}));

const YES_NO_RADIO_OPTIONS = [
    {label: '是', value: 1},
    {label: '否', value: 0},
];

interface CommentFormValues {
    productId?: number;
    username?: string;
    avatar?: string;
    commentRank?: number;
    tags?: string[];
    content?: string;
    addTime?: Dayjs;
    showPics?: CommentShowPic[];
    sortOrder?: number;
    isRecommend?: number;
    isTop?: number;
}

/** 标签编辑器（对齐原版：可删除已有标签，点「+ 新增标签」输入回车确认） */
function TagEditor({value = [], onChange}: {value?: string[]; onChange?: (value: string[]) => void}) {
    const [inputVisible, setInputVisible] = useState(false);
    const [inputValue, setInputValue] = useState('');
    const inputRef = useRef<InputRef>(null);

    useEffect(() => {
        if (inputVisible) inputRef.current?.focus();
    }, [inputVisible]);

    const confirm = () => {
        const next = inputValue.trim();
        if (next && !value.includes(next)) {
            onChange?.([...value, next]);
        }
        setInputValue('');
        setInputVisible(false);
    };

    return (
        <div className="comment-tag-editor">
            {value.map((tag) => (
                <Tag
                    key={tag}
                    closable
                    onClose={(e) => {
                        e.preventDefault();
                        onChange?.(value.filter((item) => item !== tag));
                    }}
                >
                    {tag}
                </Tag>
            ))}
            {inputVisible ? (
                <Input
                    ref={inputRef}
                    size="small"
                    style={{width: 120}}
                    value={inputValue}
                    onChange={(e) => setInputValue(e.target.value)}
                    onPressEnter={confirm}
                    onBlur={confirm}
                />
            ) : (
                <Button size="small" type="dashed" icon={<PlusOutlined/>} onClick={() => setInputVisible(true)}>
                    新增标签
                </Button>
            )}
        </div>
    );
}

/** 晒单多图上传（最多 9 张） */
function ShowPicsUploader({value = [], onChange}: {value?: CommentShowPic[]; onChange?: (value: CommentShowPic[]) => void}) {
    const {message} = App.useApp();
    const [uploading, setUploading] = useState(false);

    const handleUpload = async (file: File) => {
        setUploading(true);
        try {
            const res = await uploadFile(file);
            const url = res?.data?.url;
            if (url) {
                onChange?.([...value, {picThumb: url, picUrl: url}]);
            }
        } catch {
            message.error('图片上传失败');
        } finally {
            setUploading(false);
        }
    };

    return (
        <div className="comment-pics-editor">
            {value.map((pic, index) => (
                <div className="comment-pic-item" key={`${pic.picUrl || pic.picThumb}-${index}`}>
                    <Image
                        src={pic.picThumb || pic.picUrl}
                        width={84}
                        height={84}
                        style={{objectFit: 'cover', borderRadius: 6, border: '1px solid #f0f0f0'}}
                    />
                    <Button
                        className="comment-pic-remove"
                        type="primary"
                        danger
                        shape="circle"
                        size="small"
                        icon={<CloseOutlined/>}
                        onClick={() => onChange?.(value.filter((_, i) => i !== index))}
                    />
                </div>
            ))}
            {value.length < 9 ? (
                <Upload
                    accept="image/*"
                    showUploadList={false}
                    beforeUpload={(file) => {
                        void handleUpload(file);
                        return false;
                    }}
                >
                    <Button
                        className="comment-pic-add"
                        icon={<UploadOutlined/>}
                        loading={uploading}
                    >
                        上传晒单
                    </Button>
                </Upload>
            ) : null}
        </div>
    );
}

export default function CommentPage() {
    const {message, modal} = App.useApp();
    const actionRef = useRef<ActionType>();
    const [form] = Form.useForm<CommentFormValues>();
    const [replyForm] = Form.useForm<{content: string}>();

    const [selected, setSelected] = useState<React.Key[]>([]);
    const [isShowed, setIsShowed] = useState(-1);
    const [editing, setEditing] = useState<CommentRecord>();
    const [drawerOpen, setDrawerOpen] = useState(false);
    const [saving, setSaving] = useState(false);
    const [replyOpen, setReplyOpen] = useState(false);
    const [replying, setReplying] = useState(false);
    const [productOptions, setProductOptions] = useState<SelectOption<number>[]>([]);

    useEffect(() => {
        listProducts({pageNum: 1, pageSize: 200})
            .then((res) => {
                setProductOptions(res.rows.map((item) => ({
                    label: `${item.productName || '未命名商品'}${item.productSn ? ` (${item.productSn})` : ''} · #${item.productId}`,
                    value: item.productId!,
                })).filter((item) => item.value != null));
            })
            .catch(() => undefined);
    }, []);

    const productSelectOptions = useMemo(() => {
        const list = [...productOptions];
        if (editing?.productId && !list.some((item) => item.value === editing.productId)) {
            list.unshift({
                label: editing.productName
                    ? `${editing.productName}${editing.productSn ? ` (${editing.productSn})` : ''} · #${editing.productId}`
                    : `商品 #${editing.productId}`,
                value: editing.productId,
            });
        }
        return list;
    }, [editing, productOptions]);

    const openCreate = () => {
        setEditing(undefined);
        form.resetFields();
        form.setFieldsValue({
            commentRank: 5,
            isRecommend: 1,
            isTop: 0,
            sortOrder: 50,
            tags: [],
            showPics: [],
            addTime: dayjs(),
        });
        setDrawerOpen(true);
    };

    const openEdit = async (record: CommentRecord) => {
        if (!record.commentId) return;
        const detail = (await getComment(record.commentId)) || record;
        setEditing(detail);
        form.resetFields();
        form.setFieldsValue({
            productId: detail.productId || undefined,
            username: detail.username || '',
            avatar: detail.avatar || '',
            commentRank: detail.commentRank || 5,
            tags: detail.tags || [],
            content: detail.content || '',
            addTime: detail.addTime ? dayjs.unix(detail.addTime) : dayjs(),
            showPics: detail.showPics || [],
            sortOrder: detail.sortOrder ?? 50,
            isRecommend: detail.isRecommend ?? 0,
            isTop: detail.isTop ?? 0,
        });
        setDrawerOpen(true);
    };

    const handleSubmit = async () => {
        let values: CommentFormValues;
        try {
            values = await form.validateFields();
        } catch {
            return;
        }
        const payload: CommentRecord = {
            ...editing,
            productId: values.productId,
            username: values.username?.trim(),
            avatar: values.avatar || '',
            commentRank: values.commentRank ?? 5,
            tags: values.tags || [],
            content: values.content?.trim(),
            addTime: values.addTime ? values.addTime.unix() : undefined,
            showPics: values.showPics || [],
            sortOrder: values.sortOrder ?? 50,
            isRecommend: values.isRecommend ?? 0,
            isTop: values.isTop ?? 0,
        };
        setSaving(true);
        try {
            if (editing?.commentId) {
                await updateComment(payload);
            } else {
                await createComment(payload);
            }
            message.success(editing?.commentId ? '修改成功' : '新增成功');
            setDrawerOpen(false);
            setSelected([]);
            actionRef.current?.reload();
        } finally {
            setSaving(false);
        }
    };

    const patchField = async (record: CommentRecord, field: string, val: string, tip?: string) => {
        if (!record.commentId) return;
        await updateCommentField(record.commentId, field, val);
        message.success(tip || '更新成功');
        actionRef.current?.reload();
    };

    const handleDelete = (record: CommentRecord) => {
        modal.confirm({
            title: `确认删除「${record.username || '会员'}」的商品评价？`,
            content: record.content ? `评价内容：${record.content.slice(0, 60)}${record.content.length > 60 ? '...' : ''}` : undefined,
            okButtonProps: {danger: true},
            onOk: async () => {
                await deleteComment(record.commentId!);
                message.success('删除成功');
                actionRef.current?.reload();
            },
        });
    };

    const handleBatchDelete = () => {
        modal.confirm({
            title: `确认删除选中的 ${selected.length} 条商品评价？`,
            okButtonProps: {danger: true},
            onOk: async () => {
                await batchDeleteComments(selected);
                message.success('删除成功');
                setSelected([]);
                actionRef.current?.reload();
            },
        });
    };

    const openReply = () => {
        replyForm.setFieldsValue({content: editing?.reply?.content || ''});
        setReplyOpen(true);
    };

    const handleReply = async () => {
        let values: {content: string};
        try {
            values = await replyForm.validateFields();
        } catch {
            return;
        }
        if (!editing?.commentId) return;
        setReplying(true);
        try {
            await replyComment(editing.commentId, values.content.trim());
            message.success('回复成功');
            setReplyOpen(false);
            const fresh = await getComment(editing.commentId);
            if (fresh) setEditing(fresh);
            actionRef.current?.reload();
        } finally {
            setReplying(false);
        }
    };

    const columns: ProColumns<CommentRecord>[] = [
        {title: '关键词', dataIndex: 'keyword', hideInTable: true, fieldProps: {placeholder: '请输入评价内容'}},
        {
            title: '用户名称',
            dataIndex: 'username',
            search: false,
            width: 150,
            render: (_, record) => (
                <div className="comment-user-cell">
                    {record.avatar ? (
                        <Image
                            src={record.avatar}
                            width={30}
                            height={30}
                            alt=""
                            preview={false}
                            className="comment-avatar"
                        />
                    ) : (
                        <span className="comment-avatar comment-avatar--placeholder">
                            {(record.username || '?').slice(0, 1)}
                        </span>
                    )}
                    <Typography.Text ellipsis={{tooltip: record.username}} style={{maxWidth: 86}}>
                        {record.username || '-'}
                    </Typography.Text>
                </div>
            ),
        },
        {
            title: '评论对象',
            dataIndex: 'productName',
            search: false,
            width: 260,
            render: (_, record) => (
                <div className="comment-product-cell">
                    {record.picThumb ? (
                        <Image
                            src={record.picThumb}
                            width={50}
                            height={50}
                            alt=""
                            preview={false}
                            className="comment-product-thumb"
                        />
                    ) : (
                        <span className="comment-product-thumb comment-product-thumb--placeholder">无图</span>
                    )}
                    <Typography.Text ellipsis={{tooltip: record.productName || `商品 #${record.productId}`}} style={{width: 170}}>
                        {record.productName || (record.productId ? `商品 #${record.productId}` : '-')}
                    </Typography.Text>
                </div>
            ),
        },
        {
            title: '评价内容',
            dataIndex: 'content',
            search: false,
            width: 260,
            render: (_, record) => (
                <Typography.Paragraph
                    className="comment-content"
                    ellipsis={{rows: 2, tooltip: record.content}}
                >
                    {record.content || '-'}
                </Typography.Paragraph>
            ),
        },
        {
            title: '晒单',
            dataIndex: 'showPics',
            search: false,
            width: 240,
            render: (_, record) => {
                const pics = record.showPics || [];
                if (!pics.length) return '--';
                const visible = pics.slice(0, 4);
                return (
                    <Image.PreviewGroup items={pics.map((pic) => pic.picUrl || pic.picThumb || '')}>
                        <div className="comment-show-pics">
                            {visible.map((pic, index) => (
                                <Image
                                    key={`${pic.picUrl || pic.picThumb}-${index}`}
                                    src={pic.picThumb || pic.picUrl}
                                    width={46}
                                    height={46}
                                    alt=""
                                    className="comment-show-pic"
                                />
                            ))}
                            {pics.length > 4 ? (
                                <span className="comment-show-more">+{pics.length - 4}</span>
                            ) : null}
                        </div>
                    </Image.PreviewGroup>
                );
            },
        },
        {
            title: '评论等级',
            dataIndex: 'commentRank',
            search: false,
            width: 108,
            sorter: true,
            render: (_, record) => (
                <Select
                    size="small"
                    variant="borderless"
                    value={record.commentRank}
                    options={RANK_OPTIONS}
                    style={{width: 76}}
                    onChange={(value) => void patchField(record, 'comment_rank', String(value), '评论等级已更新')}
                />
            ),
        },
        {
            title: '评论日期',
            dataIndex: 'addTime',
            search: false,
            width: 170,
            sorter: true,
            render: (_, record) => formatUnixTime(record.addTime),
        },
        {
            title: '是否置顶',
            dataIndex: 'isTop',
            search: false,
            width: 100,
            sorter: true,
            render: (_, record) => (
                <Switch
                    size="small"
                    checked={record.isTop === 1}
                    onChange={(checked) => void patchField(record, 'is_top', checked ? '1' : '0', checked ? '已置顶' : '已取消置顶')}
                />
            ),
        },
        {
            title: '是否推荐',
            dataIndex: 'isRecommend',
            search: false,
            width: 100,
            sorter: true,
            render: (_, record) => (
                <Switch
                    size="small"
                    checked={record.isRecommend === 1}
                    onChange={(checked) => void patchField(record, 'is_recommend', checked ? '1' : '0', checked ? '已设为推荐' : '已取消推荐')}
                />
            ),
        },
        {
            title: '排序',
            dataIndex: 'sortOrder',
            search: false,
            width: 88,
            sorter: true,
            render: (_, record) => (
                <InputNumber
                    size="small"
                    variant="borderless"
                    min={0}
                    max={9999}
                    controls={false}
                    value={record.sortOrder}
                    style={{width: 64}}
                    onChange={(value) => {
                        if (value == null || value === record.sortOrder) return;
                        void patchField(record, 'sort_order', String(value), '排序已更新');
                    }}
                />
            ),
        },
        {
            title: '操作',
            valueType: 'option',
            width: 140,
            fixed: 'right',
            render: (_, record) => [
                <PermissionButton
                    key="edit"
                    type="link"
                    size="small"
                    icon={<EditOutlined/>}
                    permission="shop:comment:edit"
                    onClick={() => void openEdit(record)}
                >
                    编辑
                </PermissionButton>,
                <PermissionButton
                    key="del"
                    type="link"
                    danger
                    size="small"
                    icon={<DeleteOutlined/>}
                    permission="shop:comment:remove"
                    onClick={() => handleDelete(record)}
                >
                    删除
                </PermissionButton>,
            ],
        },
    ];

    return (
        <ShopPage
            title="商品评价"
            description="管理会员对商品的评价与晒单，支持回复、置顶、推荐与批量删除"
            icon={<CommentOutlined/>}
        >
            <div className="comment-tabs">
                <Tabs
                    activeKey={String(isShowed)}
                    onChange={(key) => {
                        setIsShowed(Number(key));
                        setSelected([]);
                    }}
                    items={[
                        {key: '-1', label: '全部评价'},
                        {key: '1', label: '有晒单'},
                    ]}
                />
            </div>
            <ProTable<CommentRecord>
                rowKey="commentId"
                actionRef={actionRef}
                columns={columns}
                scroll={{x: 1450}}
                rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                params={{isShowed}}
                pagination={{defaultPageSize: 10, showSizeChanger: true}}
                request={async (params, sort) => {
                    const {current, pageSize, keyword} = params;
                    const sortField = sort ? Object.keys(sort)[0] : undefined;
                    const sortValue = sortField && sort ? sort[sortField] : undefined;
                    const res = await listComments({
                        keyword: String(keyword ?? '').trim() || undefined,
                        isShowed: typeof params.isShowed === 'number' ? params.isShowed : Number(params.isShowed ?? -1),
                        pageNum: current,
                        pageSize,
                        sortField: sortField || undefined,
                        sortOrder: sortValue === 'ascend' ? 'asc' : sortValue === 'descend' ? 'desc' : undefined,
                    });
                    return {data: res.rows, total: res.total, success: true};
                }}
                toolBarRender={() => [
                    <PermissionButton
                        key="add"
                        type="primary"
                        icon={<PlusOutlined/>}
                        permission="shop:comment:add"
                        onClick={openCreate}
                    >
                        添加用户评论
                    </PermissionButton>,
                    <PermissionButton
                        key="batch"
                        danger
                        icon={<DeleteOutlined/>}
                        permission="shop:comment:remove"
                        disabled={!selected.length}
                        onClick={handleBatchDelete}
                    >
                        批量删除
                    </PermissionButton>,
                    selected.length > 0 ? (
                        <span key="tip" className="comment-selected-tip">
                            已选择：<b>{selected.length}</b> 项
                        </span>
                    ) : null,
                ]}
            />

            <Drawer
                title={editing?.commentId ? '编辑用户评论' : '添加用户评论'}
                open={drawerOpen}
                width={680}
                destroyOnHidden
                onClose={() => setDrawerOpen(false)}
                extra={(
                    <Space>
                        <Button onClick={() => setDrawerOpen(false)}>取消</Button>
                        <Button type="primary" loading={saving} onClick={() => void handleSubmit()}>提交</Button>
                    </Space>
                )}
            >
                <Form form={form} layout="vertical" className="comment-form">
                    <Form.Item
                        name="productId"
                        label="评论商品"
                        rules={[{required: true, message: '请选择评论商品'}]}
                    >
                        <Select
                            showSearch
                            optionFilterProp="label"
                            placeholder="请选择评论商品"
                            options={productSelectOptions}
                        />
                    </Form.Item>
                    <Form.Item
                        name="username"
                        label="会员名称"
                        rules={[{required: true, message: '会员名称不能为空！'}]}
                    >
                        <Input placeholder="请输入会员名称" maxLength={60}/>
                    </Form.Item>
                    <Form.Item
                        name="avatar"
                        label="会员头像"
                        extra="请统一上传比例为1:1的图片，宽100px，高100px（高清）"
                    >
                        <ImageUpload size={90} fit="cover" clearable/>
                    </Form.Item>
                    <Form.Item name="commentRank" label="评论星级">
                        <Radio.Group options={RANK_RADIO_OPTIONS}/>
                    </Form.Item>
                    <Form.Item name="tags" label="标签">
                        <TagEditor/>
                    </Form.Item>
                    <Form.Item
                        name="content"
                        label="评论内容"
                        rules={[{required: true, message: '评论内容不能为空！'}]}
                    >
                        <Input.TextArea rows={4} maxLength={500} showCount placeholder="请输入评论内容"/>
                    </Form.Item>
                    <Form.Item name="addTime" label="评论日期">
                        <DatePicker showTime format="YYYY-MM-DD HH:mm:ss" style={{width: '100%'}}/>
                    </Form.Item>
                    <Form.Item name="showPics" label="晒单">
                        <ShowPicsUploader/>
                    </Form.Item>
                    <Form.Item name="sortOrder" label="排序">
                        <InputNumber min={0} max={9999} style={{width: 180}}/>
                    </Form.Item>
                    <Form.Item name="isRecommend" label="是否推荐">
                        <Radio.Group options={YES_NO_RADIO_OPTIONS}/>
                    </Form.Item>
                    <Form.Item name="isTop" label="是否置顶">
                        <Radio.Group options={YES_NO_RADIO_OPTIONS}/>
                    </Form.Item>
                </Form>

                {editing?.commentId ? (
                    <div className="comment-reply-card">
                        <div className="comment-reply-card__header">
                            <span className="comment-reply-card__title">管理员回复</span>
                            <Button
                                type="link"
                                size="small"
                                icon={<MessageOutlined/>}
                                onClick={openReply}
                            >
                                回复评论
                            </Button>
                        </div>
                        {editing.reply?.content ? (
                            <div className="comment-reply-card__body">
                                <p>内容：{editing.reply.content}</p>
                                <p className="comment-reply-card__meta">
                                    {editing.reply.username || '管理员'}@{formatUnixTime(editing.reply.addTime)}
                                </p>
                            </div>
                        ) : (
                            <div className="comment-reply-card__empty">暂无回复！</div>
                        )}
                    </div>
                ) : null}
            </Drawer>

            <Modal
                title="回复评论"
                open={replyOpen}
                okText="提交"
                cancelText="取消"
                confirmLoading={replying}
                destroyOnHidden
                onOk={() => void handleReply()}
                onCancel={() => setReplyOpen(false)}
            >
                <Form form={replyForm} layout="vertical">
                    <Form.Item
                        name="content"
                        label="回复内容"
                        rules={[{required: true, message: '回复内容不能为空'}]}
                    >
                        <Input.TextArea rows={5} maxLength={500} showCount placeholder="请输入回复内容"/>
                    </Form.Item>
                </Form>
            </Modal>
        </ShopPage>
    );
}
