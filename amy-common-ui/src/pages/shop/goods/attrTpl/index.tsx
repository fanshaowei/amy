import {
    CheckOutlined,
    DeleteOutlined,
    EditOutlined,
    FileTextOutlined,
    PlusOutlined,
    QuestionCircleOutlined
} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {ProTable} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import {useAccess} from '@umijs/max';
import {App, Button, Drawer, Form, Input, Popover, Tag, Tooltip} from 'antd';
import {useEffect, useMemo, useRef, useState} from 'react';
import {PermissionButton} from '@/components/PermissionButton';
import {
    batchDeleteAttrTpls,
    createAttrTpl,
    deleteAttrTpl,
    getAttrTpl,
    listAttrTpls,
    parseAttrTplData,
    serializeAttrTplData,
    updateAttrTpl,
    updateAttrTplField
} from '@/services/shop/attributes';
import type {AttrTplItem, AttrTplRecord} from '@/services/shop/attributes';
import './index.less';

type AttrGroupKey = 'normal' | 'spe' | 'extra';

interface AttrGroupMeta {
    key: AttrGroupKey;
    /** 列表摘要中的简写 */
    label: string;
    /** 表单分组标题 */
    title: string;
    color: string;
    hint: string;
    addText: string;
    placeholder: string;
}

const GROUP_META: AttrGroupMeta[] = [
    {
        key: 'normal',
        label: '属性',
        title: '属性名称',
        color: 'blue',
        hint: '商品的固有参数，展示在商品详情页的参数区域，如产地、材质、屏幕尺寸',
        addText: '增加新属性',
        placeholder: '请输入属性名称',
    },
    {
        key: 'spe',
        label: '规格',
        title: '规格名称',
        color: 'green',
        hint: '用于生成商品的销售规格，如颜色、尺码，购买时可选择',
        addText: '增加新规格',
        placeholder: '请输入规格名称',
    },
    {
        key: 'extra',
        label: '附加规格',
        title: '附加规格',
        color: 'orange',
        hint: '附加在规格上的扩展项，如套餐类型、延保服务',
        addText: '增加附加规格',
        placeholder: '请输入附加规格',
    },
];

/** 列表摘要中每组最多直接展示的标签数，超出折叠为 +N */
const MAX_VISIBLE_TAGS = 4;

interface TplFormValues {
    tplName: string;
    normal: AttrTplItem[];
    spe: AttrTplItem[];
    extra: AttrTplItem[];
}

const buildFormValues = (record?: AttrTplRecord): TplFormValues => {
    const parsed = parseAttrTplData(record?.tplData);
    return {
        tplName: record?.tplName ?? '',
        normal: parsed.normal,
        spe: parsed.spe,
        extra: parsed.extra,
    };
};

/** 属性模板名称：点击文字弹出编辑框行内修改（对应原版 PopForm） */
function EditableTplName({record, canEdit, onSaved}: {
    record: AttrTplRecord;
    canEdit: boolean;
    onSaved: () => void;
}) {
    const {message} = App.useApp();
    const [open, setOpen] = useState(false);
    const [value, setValue] = useState(record.tplName ?? '');
    const [saving, setSaving] = useState(false);

    if (!canEdit) return <span className="attr-tpl-name">{record.tplName || '-'}</span>;

    const submit = async () => {
        if (saving) return;
        const next = value.trim();
        if (!next) {
            message.warning('属性模板名称不能为空');
            return;
        }
        if (next === (record.tplName ?? '')) {
            setOpen(false);
            return;
        }
        setSaving(true);
        try {
            await updateAttrTplField(record.tplId!, 'tpl_name', next);
            message.success('修改成功');
            setOpen(false);
            onSaved();
        } catch {
            // 业务错误（如名称重复）由全局请求拦截器统一提示
        } finally {
            setSaving(false);
        }
    };

    return (
        <Popover
            open={open}
            trigger="click"
            placement="bottomLeft"
            onOpenChange={(next) => {
                setOpen(next);
                if (next) setValue(record.tplName ?? '');
            }}
            title="修改属性模板名称"
            content={(
                <div className="attr-tpl-name-pop">
                    <Input
                        value={value}
                        maxLength={50}
                        showCount
                        allowClear
                        autoFocus
                        onChange={(e) => setValue(e.target.value)}
                        onPressEnter={() => void submit()}
                        placeholder="请输入属性模板名称"
                    />
                    <div className="attr-tpl-name-pop__foot">
                        <Button size="small" onClick={() => setOpen(false)}>取消</Button>
                        <Button size="small" type="primary" loading={saving} onClick={() => void submit()}>确定</Button>
                    </div>
                </div>
            )}
        >
            <span className="attr-tpl-name is-editable" title="点击修改属性模板名称">
                <span className="attr-tpl-name__text">{record.tplName || '-'}</span>
                <EditOutlined className="attr-tpl-name__edit"/>
            </span>
        </Popover>
    );
}

/** 列表「属性名称列表」列：按属性 / 规格 / 附加规格分组展示标签 */
function AttrTplSummary({raw}: {raw?: string}) {
    const parsed = useMemo(() => parseAttrTplData(raw), [raw]);
    const groups = useMemo(
        () => GROUP_META
            .map((meta) => ({
                ...meta,
                items: parsed[meta.key].map((item) => item.attrName).filter(Boolean),
            }))
            .filter((group) => group.items.length > 0),
        [parsed],
    );

    if (!groups.length) {
        return <span className="attr-tpl-summary__empty">暂无属性</span>;
    }

    return (
        <div className="attr-tpl-summary">
            {groups.map((group) => {
                const visible = group.items.slice(0, MAX_VISIBLE_TAGS);
                const rest = group.items.slice(MAX_VISIBLE_TAGS);
                return (
                    <div className="attr-tpl-summary__row" key={group.key}>
                        <span className={`attr-tpl-summary__label is-${group.key}`}>{group.label}</span>
                        <span className="attr-tpl-summary__tags">
                            {visible.map((name, index) => (
                                <Tag
                                    key={`${group.key}-${name}-${index}`}
                                    color={group.color}
                                    bordered={false}
                                >
                                    {name}
                                </Tag>
                            ))}
                            {rest.length > 0 ? (
                                <Tooltip title={rest.join('，')}>
                                    <Tag bordered={false} className="attr-tpl-summary__more">+{rest.length}</Tag>
                                </Tooltip>
                            ) : null}
                        </span>
                    </div>
                );
            })}
        </div>
    );
}

/** 抽屉内单个属性分组编辑区（Form.List 定制为紧凑行 + 删除按钮） */
function AttrGroupField({meta}: {meta: AttrGroupMeta}) {
    const {key, title, hint, addText, placeholder} = meta;
    const [focusIndex, setFocusIndex] = useState<number | null>(null);
    const append = (
        add: (defaultValue?: Partial<AttrTplItem>, index?: number) => void,
        nextIndex: number,
    ) => {
        setFocusIndex(nextIndex);
        add({attrName: ''});
    };
    return (
        <Form.List
            name={key}
            rules={[{
                validator: async (_, list?: AttrTplItem[]) => {
                    const names = (list ?? [])
                        .map((item) => String(item?.attrName ?? '').trim())
                        .filter(Boolean);
                    const seen = new Set<string>();
                    const duplicate = names.find((name) => {
                        if (seen.has(name)) return true;
                        seen.add(name);
                        return false;
                    });
                    if (duplicate) {
                        throw new Error(`「${title}」中存在重复项：${duplicate}`);
                    }
                },
            }]}
        >
            {(fields, {add, remove}, {errors}) => (
                <div className="attr-tpl-group">
                    <div className="attr-tpl-group__head">
                        <div className="attr-tpl-group__title">
                            <span className="attr-tpl-group__name">{title}</span>
                            <span className="attr-tpl-group__count">{fields.length}</span>
                            <Tooltip title={hint}>
                                <QuestionCircleOutlined className="attr-tpl-group__hint"/>
                            </Tooltip>
                        </div>
                        <Button
                            type="link"
                            size="small"
                            icon={<PlusOutlined/>}
                            onClick={() => append(add, fields.length)}
                        >
                            {addText}
                        </Button>
                    </div>

                    {fields.length === 0 ? (
                        <button
                            type="button"
                            className="attr-tpl-group__empty"
                            onClick={() => append(add, fields.length)}
                        >
                            暂未添加{title}，点击此处或右上角按钮添加
                        </button>
                    ) : (
                        <div className="attr-tpl-group__list">
                            {fields.map((field, index) => (
                                <div className="attr-tpl-group__row" key={field.key}>
                                    <span className="attr-tpl-group__index">{index + 1}</span>
                                    <Form.Item
                                        className="attr-tpl-group__item"
                                        name={[field.name, 'attrName']}
                                        rules={[{required: true, whitespace: true, message: `请输入${title}`}]}
                                    >
                                        <Input
                                            placeholder={placeholder}
                                            maxLength={50}
                                            autoFocus={focusIndex === index}
                                        />
                                    </Form.Item>
                                    <Tooltip title="删除">
                                        <Button
                                            type="text"
                                            danger
                                            className="attr-tpl-group__remove"
                                            icon={<DeleteOutlined/>}
                                            onClick={() => remove(field.name)}
                                        />
                                    </Tooltip>
                                </div>
                            ))}
                        </div>
                    )}
                    <Form.ErrorList errors={errors}/>
                </div>
            )}
        </Form.List>
    );
}

export default function AttrTplPage() {
    const {message, modal} = App.useApp();
    const access = useAccess();
    const canEdit = access.hasPermission('shop:productAttributesTpl:edit');
    const actionRef = useRef<ActionType>();
    const [form] = Form.useForm<TplFormValues>();
    const [selected, setSelected] = useState<React.Key[]>([]);
    const [editing, setEditing] = useState<AttrTplRecord>();
    const [formValues, setFormValues] = useState<TplFormValues>(() => buildFormValues());
    const [formKey, setFormKey] = useState(0);
    const [open, setOpen] = useState(false);
    const [saving, setSaving] = useState(false);
    const [loadingId, setLoadingId] = useState<number>();

    useEffect(() => {
        if (!open) return;
        // 编辑/新增复用同一个表单实例，打开时重置以避免上次输入或校验错误残留
        form.resetFields();
        form.setFieldsValue(formValues);
    }, [open, formKey, formValues, form]);

    const openForm = async (record?: AttrTplRecord) => {
        if (record?.tplId) {
            setLoadingId(record.tplId);
            try {
                const detail = (await getAttrTpl(record.tplId)) || record;
                setEditing(detail);
                setFormValues(buildFormValues(detail));
            } catch {
                return;
            } finally {
                setLoadingId(undefined);
            }
        } else {
            setEditing(undefined);
            setFormValues(buildFormValues());
        }
        setFormKey((k) => k + 1);
        setOpen(true);
    };

    const closeForm = () => {
        if (saving) return;
        setOpen(false);
    };

    const submitForm = async () => {
        let values: TplFormValues;
        try {
            values = await form.validateFields();
        } catch {
            return;
        }
        const payload: AttrTplRecord = {
            tplId: editing?.tplId,
            tplName: values.tplName.trim(),
            tplData: serializeAttrTplData({
                normal: values.normal,
                spe: values.spe,
                extra: values.extra,
            }),
            shopId: editing?.shopId ?? 0,
        };
        setSaving(true);
        try {
            if (editing?.tplId) {
                await updateAttrTpl(payload);
            } else {
                await createAttrTpl(payload);
            }
            message.success(editing?.tplId ? '修改成功' : '添加成功');
            setOpen(false);
            actionRef.current?.reload();
        } catch {
            // 失败提示由全局请求拦截器统一弹出，抽屉保持打开便于修改
        } finally {
            setSaving(false);
        }
    };

    const handleDelete = (record: AttrTplRecord) => {
        modal.confirm({
            title: `确认删除属性模板「${record.tplName || record.tplId}」？`,
            content: '删除后不可恢复，使用该模板的商品属性不会自动删除。',
            okButtonProps: {danger: true},
            onOk: async () => {
                try {
                    await deleteAttrTpl(record.tplId!);
                } catch {
                    return;
                }
                message.success('删除成功');
                setSelected((keys) => keys.filter((key) => String(key) !== String(record.tplId)));
                actionRef.current?.reload();
            },
        });
    };

    const handleBatchDelete = () => {
        if (!selected.length) return;
        modal.confirm({
            title: `确认删除选中的 ${selected.length} 个属性模板？`,
            content: '删除后不可恢复，使用这些模板的商品属性不会自动删除。',
            okButtonProps: {danger: true},
            onOk: async () => {
                try {
                    await batchDeleteAttrTpls(selected);
                } catch {
                    return;
                }
                message.success('删除成功');
                setSelected([]);
                actionRef.current?.reload();
            },
        });
    };

    const columns: ProColumns<AttrTplRecord>[] = [
        {
            title: '关键词',
            dataIndex: 'keyword',
            hideInTable: true,
            fieldProps: {placeholder: '输入属性模板名称', allowClear: true},
        },
        {
            title: '属性模板名称',
            dataIndex: 'tplName',
            search: false,
            width: 220,
            sorter: true,
            render: (_, record) => (
                <EditableTplName record={record} canEdit={canEdit} onSaved={() => actionRef.current?.reload()}/>
            ),
        },
        {
            title: '属性名称列表',
            dataIndex: 'tplData',
            search: false,
            render: (_, record) => <AttrTplSummary raw={record.tplData}/>,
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
                    permission="shop:productAttributesTpl:edit"
                    loading={loadingId === record.tplId}
                    onClick={() => void openForm(record)}
                >
                    编辑
                </PermissionButton>,
                <PermissionButton
                    key="del"
                    type="link"
                    danger
                    size="small"
                    icon={<DeleteOutlined/>}
                    permission="shop:productAttributesTpl:remove"
                    onClick={() => handleDelete(record)}
                >
                    删除
                </PermissionButton>,
            ],
        },
    ];

    return (
        <ShopPage title="属性模板" description="将常用属性名称组合成模板，编辑商品时可一键导入复用" icon={<FileTextOutlined/>}>
            <ProTable<AttrTplRecord>
                rowKey="tplId"
                actionRef={actionRef}
                columns={columns}
                search={{labelWidth: 'auto'}}
                pagination={{defaultPageSize: 10, showSizeChanger: true}}
                rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                options={{reload: true, density: true, setting: true}}
                request={async (params, sort) => {
                    const sortField = sort ? Object.keys(sort)[0] : undefined;
                    const sortValue = sortField ? sort[sortField] : undefined;
                    const res = await listAttrTpls({
                        keyword: String(params.keyword ?? '').trim() || undefined,
                        pageNum: Number(params.current) || 1,
                        pageSize: Number(params.pageSize) || 10,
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
                        permission="shop:productAttributesTpl:add"
                        onClick={() => void openForm()}
                    >
                        添加属性模板
                    </PermissionButton>,
                    <PermissionButton
                        key="batch"
                        danger
                        icon={<DeleteOutlined/>}
                        permission="shop:productAttributesTpl:remove"
                        disabled={!selected.length}
                        onClick={handleBatchDelete}
                    >
                        批量删除
                    </PermissionButton>,
                    selected.length > 0 ? (
                        <span key="selected" className="attr-tpl-selected-tip">
                            已选择 <b>{selected.length}</b> 项
                        </span>
                    ) : null,
                ]}
            />

            <Drawer
                className="attr-tpl-drawer"
                title={editing?.tplId ? '编辑属性模板' : '添加属性模板'}
                open={open}
                width={620}
                destroyOnHidden
                maskClosable={!saving}
                onClose={closeForm}
                footer={(
                    <div className="attr-tpl-drawer__footer">
                        <Button onClick={closeForm} disabled={saving}>取消</Button>
                        <Button
                            type="primary"
                            icon={<CheckOutlined/>}
                            loading={saving}
                            onClick={() => void submitForm()}
                        >
                            保存
                        </Button>
                    </div>
                )}
            >
                <Form<TplFormValues>
                    form={form}
                    layout="vertical"
                    className="attr-tpl-form"
                    initialValues={formValues}
                >
                    <div className="attr-tpl-form__card">
                        <div className="attr-tpl-form__title">基本信息</div>
                        <Form.Item
                            className="attr-tpl-form__name-item"
                            name="tplName"
                            label="属性模板名称"
                            rules={[
                                {required: true, whitespace: true, message: '属性模板名称不能为空'},
                                {max: 50, message: '属性模板名称最多 50 个字符'},
                            ]}
                        >
                            <Input
                                placeholder="请输入属性模板名称，最多 50 个字符"
                                maxLength={50}
                                showCount
                                allowClear
                                autoFocus
                            />
                        </Form.Item>
                    </div>
                    {GROUP_META.map((group) => (
                        <AttrGroupField key={group.key} meta={group}/>
                    ))}
                </Form>
            </Drawer>
        </ShopPage>
    );
}
