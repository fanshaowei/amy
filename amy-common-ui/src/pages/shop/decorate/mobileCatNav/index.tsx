import {
    DeleteOutlined,
    EditOutlined,
    HolderOutlined,
    MenuOutlined,
    PlusOutlined,
} from '@ant-design/icons';
import {
    ProTable,
} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import {
    App,
    Button,
    Drawer,
    Form,
    Input,
    InputNumber,
    Popconfirm,
    Radio,
    Space,
    Switch,
    TreeSelect,
    Typography,
} from 'antd';
import {useEffect, useRef, useState} from 'react';
import {BrandSelect} from './BrandSelect';
import {ImageUpload} from '@/components/ImageUpload';
import {PermissionButton} from '@/components/PermissionButton';
import {getAllCategories} from '@/services/shop/category';
import {searchBrands} from '@/services/shop/brand';
import type {BrandRecord} from '@/services/shop/brand';
import {buildTree} from '@/utils/tree';
import type {CategoryTreeOption} from '../../shared';
import {toCategoryTreeOptions} from '../../shared';
import {ShopPage} from '../../ShopPage';
import {
    batchDeleteMobileCatNav,
    createMobileCatNav,
    deleteMobileCatNav,
    getMobileCatNav,
    listMobileCatNav,
    updateMobileCatNav,
    updateMobileCatNavField,
} from '@/services/shop/decorate';
import type {MobileCatNavForm, MobileCatNavRecord} from '@/services/shop/decorate';

/** 原版 SelectColor 的 predefineColors（含 rgba/rgb/hsv/hsl 透明度色） */
const PRESET_COLORS = [
    '#ff4500', '#ff8c00', '#ffd700', '#90ee90', '#00ced1', '#1e90ff', '#c71585',
    'rgba(255, 69, 0, 0.68)', 'rgb(255, 120, 0)', 'hsv(51, 100%, 98%)',
    'hsva(120, 40%, 94%, 0.5)', 'hsl(181, 100%, 37%)', 'hsla(209, 100%, 56%, 0.73)', '#c7158577',
];

const normalizeColor = (color?: string) => (color || '').replace(/\s+/g, '').toLowerCase();

/** 原版 SelectColor：支持任意 CSS 颜色（含 rgba 透明度）+ 原版预定义色板 */
function ColorField({value, onChange}: {value?: string; onChange?: (value: string) => void}) {
    const color = value || '#db6969';
    const pickerValue = /^#[0-9a-fA-F]{6}$/.test(color) ? color : '#db6969';
    return (
        <Space wrap align="center">
            <span
                title="当前颜色预览"
                style={{
                    display: 'inline-block',
                    width: 32,
                    height: 32,
                    borderRadius: 4,
                    border: '1px solid #d9d9d9',
                    background: 'repeating-conic-gradient(#eee 0% 25%, #fff 0% 50%) 50% / 8px 8px',
                }}
            >
                <span style={{display: 'block', width: '100%', height: '100%', borderRadius: 3, background: color}}/>
            </span>
            <input
                type="color"
                aria-label="选择颜色"
                value={pickerValue}
                onChange={(e) => onChange?.(e.target.value)}
                style={{
                    width: 36,
                    height: 32,
                    padding: 2,
                    border: '1px solid #d9d9d9',
                    borderRadius: 4,
                    cursor: 'pointer',
                    background: '#fff',
                }}
            />
            <Input
                value={value}
                placeholder="如 #db6969 或 rgba(...)"
                style={{width: 180}}
                onChange={(e) => onChange?.(e.target.value)}
            />
            <Space size={6} wrap>
                {PRESET_COLORS.map((item) => (
                    <span
                        key={item}
                        title={item}
                        onClick={() => onChange?.(item)}
                        style={{
                            display: 'inline-block',
                            width: 22,
                            height: 22,
                            borderRadius: 4,
                            background: item,
                            cursor: 'pointer',
                            border: normalizeColor(color) === normalizeColor(item)
                                ? '2px solid #1677ff' : '1px solid #eee',
                        }}
                    />
                ))}
            </Space>
        </Space>
    );
}

/** 行内排序输入：失去焦点或回车时提交 updateField */
function SortOrderField({value, onCommit}: {value?: number; onCommit: (value: number) => Promise<void>}) {
    const [val, setVal] = useState<number | null>(value ?? 50);
    const [saving, setSaving] = useState(false);
    useEffect(() => {
        setVal(value ?? 50);
    }, [value]);

    const commit = async () => {
        const next = val ?? 0;
        if (next === (value ?? 0)) return;
        setSaving(true);
        try {
            await onCommit(next);
        } finally {
            setSaving(false);
        }
    };

    return (
        <InputNumber
            size="small"
            min={0}
            precision={0}
            value={val}
            disabled={saving}
            style={{width: 76}}
            onChange={(v) => setVal(v === null ? null : Number(v))}
            onBlur={() => void commit()}
            onPressEnter={() => void commit()}
        />
    );
}

function emptyForm(): MobileCatNavForm {
    return {
        categoryId: undefined,
        catColor: '#db6969',
        imgUrl: [],
        childCatIds: [],
        brandIds: [],
        isShow: 1,
        sortOrder: 50,
    };
}

export default function MobileCatNavPage() {
    const {message, modal} = App.useApp();
    const actionRef = useRef<ActionType>();
    const [form] = Form.useForm<MobileCatNavForm>();
    const [selected, setSelected] = useState<React.Key[]>([]);
    const [open, setOpen] = useState(false);
    const [editing, setEditing] = useState<MobileCatNavRecord>();
    const [submitting, setSubmitting] = useState(false);
    const [categoryOptions, setCategoryOptions] = useState<CategoryTreeOption[]>([]);
    const [brands, setBrands] = useState<BrandRecord[]>([]);
    const [firstWords, setFirstWords] = useState<string[]>([]);
    const [brandLoading, setBrandLoading] = useState(false);
    const [dragIndex, setDragIndex] = useState<number | null>(null);

    useEffect(() => {
        void (async () => {
            try {
                const rows = await getAllCategories();
                setCategoryOptions(toCategoryTreeOptions(buildTree(rows, 'categoryId', 'parentId')));
            } catch {
                // 全局错误处理已提示
            }
        })();
    }, []);

    const loadBrands = async () => {
        if (brands.length || brandLoading) return;
        setBrandLoading(true);
        try {
            const result = await searchBrands();
            setBrands(result.brandList);
            setFirstWords(result.firstWordList);
        } finally {
            setBrandLoading(false);
        }
    };

    const openForm = async (record?: MobileCatNavRecord) => {
        form.resetFields();
        if (record?.mobileCatNavId) {
            const detail = await getMobileCatNav(record.mobileCatNavId);
            setEditing(detail ?? record);
            form.setFieldsValue({
                id: record.mobileCatNavId,
                categoryId: detail?.categoryId ?? record.categoryId,
                catColor: detail?.catColor || '#db6969',
                imgUrl: (detail?.imgUrl ?? []).map((item) => ({
                    ...item,
                    picUrl: item.picUrl || '',
                })),
                childCatIds: detail?.childCatIds ?? [],
                brandIds: detail?.brandIds ?? [],
                isShow: detail?.isShow ?? 1,
                sortOrder: detail?.sortOrder ?? 50,
            });
        } else {
            setEditing(undefined);
            form.setFieldsValue(emptyForm());
        }
        setOpen(true);
        void loadBrands();
    };

    const submit = async () => {
        const values = await form.validateFields();
        setSubmitting(true);
        try {
            const payload: MobileCatNavForm = {
                ...emptyForm(),
                ...values,
                id: editing?.mobileCatNavId,
                imgUrl: (values.imgUrl ?? []).filter((item) => item.picUrl),
            };
            if (editing?.mobileCatNavId) {
                await updateMobileCatNav(payload);
            } else {
                await createMobileCatNav(payload);
            }
            message.success('操作成功');
            setOpen(false);
            actionRef.current?.reload();
        } finally {
            setSubmitting(false);
        }
    };

    const columns: ProColumns<MobileCatNavRecord>[] = [
        {title: '关键词', dataIndex: 'keyword', hideInTable: true, fieldProps: {placeholder: '分类别名关键词'}},
        {
            title: '是否显示',
            dataIndex: 'isShow',
            hideInTable: true,
            valueType: 'select',
            valueEnum: {
                '1': {text: '显示'},
                '0': {text: '隐藏'},
            },
        },
        {
            title: '首页分类栏名称',
            dataIndex: 'categoryName',
            search: false,
            width: 200,
            render: (_, record) => record.categoryName || '-',
        },
        {
            title: '分类颜色',
            dataIndex: 'catColor',
            search: false,
            width: 110,
            render: (_, record) => (
                <span
                    style={{
                        display: 'inline-block',
                        width: 20,
                        height: 20,
                        borderRadius: 3,
                        border: '1px solid #eee',
                        background: record.catColor || 'transparent',
                    }}
                />
            ),
        },
        {
            title: '是否显示',
            dataIndex: 'isShow',
            search: false,
            width: 110,
            render: (_, record) => (
                <Switch
                    checked={record.isShow === 1}
                    onChange={async (checked) => {
                        await updateMobileCatNavField(record.mobileCatNavId!, 'is_show', checked ? 1 : 0);
                        message.success(checked ? '已显示' : '已隐藏');
                        actionRef.current?.reload();
                    }}
                />
            ),
        },
        {
            title: '排序',
            dataIndex: 'sortOrder',
            search: false,
            width: 140,
            render: (_, record) => (
                <Space>
                    <SortOrderField
                        value={record.sortOrder}
                        onCommit={async (value) => {
                            await updateMobileCatNavField(record.mobileCatNavId!, 'sort_order', value);
                            message.success('排序已更新');
                            actionRef.current?.reload();
                        }}
                    />
                    <Typography.Text type="secondary" style={{fontSize: 12}}>越小越靠前</Typography.Text>
                </Space>
            ),
        },
        {
            title: '操作',
            valueType: 'option',
            width: 150,
            fixed: 'right',
            render: (_, record) => [
                <PermissionButton
                    key="edit"
                    type="link"
                    size="small"
                    icon={<EditOutlined/>}
                    permission="shop:mobileCatNav:edit"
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
                    permission="shop:mobileCatNav:remove"
                    onClick={() => modal.confirm({
                        title: `确认删除分类导航「${record.categoryName || record.mobileCatNavId}」？`,
                        onOk: async () => {
                            await deleteMobileCatNav(record.mobileCatNavId!);
                            message.success('删除成功');
                            actionRef.current?.reload();
                        },
                    })}
                >
                    删除
                </PermissionButton>,
            ],
        },
    ];

    return (
        <ShopPage
            title="分类导航"
            description="配置首页分类栏的分类、颜色、banner、推荐子分类与品牌"
            icon={<MenuOutlined/>}
        >
            <ProTable<MobileCatNavRecord>
                rowKey="mobileCatNavId"
                actionRef={actionRef}
                columns={columns}
                search={{labelWidth: 'auto'}}
                pagination={{defaultPageSize: 15, showSizeChanger: true}}
                rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                request={async (params, sort) => {
                    const entry = Object.entries(sort ?? {})[0];
                    const res = await listMobileCatNav({
                        keyword: String(params.keyword ?? '').trim() || undefined,
                        is_show: params.isShow !== undefined && params.isShow !== ''
                            ? Number(params.isShow) : undefined,
                        page: params.current ?? 1,
                        size: params.pageSize ?? 15,
                        sort_field: entry?.[0],
                        sort_order: entry?.[1] === 'ascend' ? 'asc' : entry?.[1] === 'descend' ? 'desc' : undefined,
                    });
                    return {data: res.rows, total: res.total, success: true};
                }}
                toolBarRender={() => [
                    <PermissionButton
                        key="add"
                        type="primary"
                        icon={<PlusOutlined/>}
                        permission="shop:mobileCatNav:add"
                        onClick={() => void openForm()}
                    >
                        添加首页分类栏
                    </PermissionButton>,
                    <PermissionButton
                        key="batch"
                        danger
                        icon={<DeleteOutlined/>}
                        permission="shop:mobileCatNav:remove"
                        disabled={!selected.length}
                        onClick={() => modal.confirm({
                            title: `您确认要批量删除所选 ${selected.length} 项数据吗？`,
                            onOk: async () => {
                                await batchDeleteMobileCatNav(selected);
                                message.success('批量操作执行成功！');
                                setSelected([]);
                                actionRef.current?.reload();
                            },
                        })}
                    >
                        批量删除
                    </PermissionButton>,
                ]}
            />

            <Drawer
                title={editing?.mobileCatNavId ? '编辑首页分类栏' : '添加首页分类栏'}
                width={600}
                open={open}
                onClose={() => setOpen(false)}
                destroyOnHidden
                extra={(
                    <PermissionButton
                        permission={editing?.mobileCatNavId ? 'shop:mobileCatNav:edit' : 'shop:mobileCatNav:add'}
                        type="primary"
                        loading={submitting}
                        onClick={() => void submit()}
                    >
                        提交
                    </PermissionButton>
                )}
            >
                <Form form={form} layout="vertical" initialValues={emptyForm()}>
                    <Form.Item
                        label="选择分类"
                        name="categoryId"
                        rules={[{required: true, message: '请选择分类'}]}
                    >
                        <TreeSelect
                            treeData={categoryOptions}
                            placeholder="请选择分类"
                            allowClear
                            showSearch
                            treeNodeFilterProp="label"
                        />
                    </Form.Item>
                    <Form.Item label="分类颜色" name="catColor">
                        <ColorField/>
                    </Form.Item>
                    <Form.Item label="分类banner">
                        <div style={{marginBottom: 8}}>
                            <Typography.Text type="secondary" style={{fontSize: 12}}>
                                提示：您可以通过拖拽来调整相册图片顺序，请统一上传比例为2:1的图片
                            </Typography.Text>
                        </div>
                        <Form.List name="imgUrl">
                            {(fields, {add, remove, move}) => (
                                <Space direction="vertical" style={{width: '100%'}} size={12}>
                                    {fields.map((field, index) => (
                                        <div
                                            key={field.key}
                                            style={{
                                                display: 'flex',
                                                alignItems: 'flex-start',
                                                gap: 8,
                                                opacity: dragIndex === index ? 0.6 : 1,
                                            }}
                                            onDragOver={(e) => e.preventDefault()}
                                            onDrop={() => {
                                                if (dragIndex !== null && dragIndex !== index) {
                                                    move(dragIndex, index);
                                                }
                                                setDragIndex(null);
                                            }}
                                        >
                                            <span
                                                draggable
                                                title="拖拽调整图片顺序"
                                                onDragStart={() => setDragIndex(index)}
                                                onDragEnd={() => setDragIndex(null)}
                                                style={{marginTop: 12, color: '#999', cursor: 'grab'}}
                                            >
                                                <HolderOutlined/>
                                            </span>
                                            <Form.Item name={[field.name, 'picUrl']} noStyle>
                                                <ImageUpload size={96} fit="cover" clearable/>
                                            </Form.Item>
                                            <Popconfirm title="删除这张图片？" onConfirm={() => remove(field.name)}>
                                                <Button danger type="text" icon={<DeleteOutlined/>}>删除</Button>
                                            </Popconfirm>
                                        </div>
                                    ))}
                                    <Button
                                        type="dashed"
                                        icon={<PlusOutlined/>}
                                        onClick={() => add({picUrl: ''})}
                                    >
                                        添加图片
                                    </Button>
                                </Space>
                            )}
                        </Form.List>
                    </Form.Item>
                    <Form.Item label="推荐子分类" name="childCatIds">
                        <TreeSelect
                            treeData={categoryOptions}
                            multiple
                            allowClear
                            placeholder="选择推荐子分类"
                            maxTagCount="responsive"
                            showSearch
                            treeNodeFilterProp="label"
                        />
                    </Form.Item>
                    <Form.Item label="推荐品牌" name="brandIds">
                        <BrandSelect
                            brands={brands}
                            firstWords={firstWords}
                            loading={brandLoading}
                        />
                    </Form.Item>
                    <Form.Item label="排序" name="sortOrder" extra="默认值为50，数值越小，排序越靠前">
                        <InputNumber min={0} precision={0} style={{width: 192}}/>
                    </Form.Item>
                    <Form.Item label="是否显示" name="isShow">
                        <Radio.Group
                            options={[
                                {label: '是', value: 1},
                                {label: '否', value: 0},
                            ]}
                        />
                    </Form.Item>
                </Form>
            </Drawer>
        </ShopPage>
    );
}
