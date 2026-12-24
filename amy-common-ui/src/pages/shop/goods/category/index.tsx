import {ApartmentOutlined} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {DeleteOutlined, EditOutlined, MoreOutlined, PlusOutlined, SwapOutlined} from '@ant-design/icons';
import {useAccess} from '@umijs/max';
import {
    ModalForm,
    ProFormDigit,
    ProFormItem,
    ProFormRadio,
    ProFormSelect,
    ProFormText,
    ProFormTextArea,
    ProFormTreeSelect,
    ProTable
} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import {App, Button, Dropdown, Image, Input, InputNumber, Switch} from 'antd';
import {useEffect, useRef, useState} from 'react';
import {ImageUpload} from '@/components/ImageUpload';
import {PermissionButton} from '@/components/PermissionButton';
import {buildTree} from '@/utils/tree';
import {
    batchDeleteCategories,
    createCategory,
    deleteCategory,
    getAllCategories,
    getCategory,
    listCategories,
    moveCategoryProducts,
    updateCategory,
    updateCategoryField
} from '@/services/shop/category';
import type {CategoryRecord} from '@/services/shop/category';
import {YES_NO_OPTIONS} from '@/services/shop/common';
import {toCategoryTreeOptions} from '../../shared';
import type {CategoryTreeOption} from '../../shared';

const SHOW_OPTIONS = [
    {label: '显示', value: 1},
    {label: '隐藏', value: 0},
];

/** 行内可编辑单元格（对应原版 PopForm 点击弹出编辑） */
function InlineField({value, type = 'text', editable, onSave, width}: {
    value?: string | number;
    type?: 'text' | 'number';
    editable: boolean;
    onSave: (val: string) => Promise<void>;
    width?: number;
}) {
    const [editing, setEditing] = useState(false);
    const [text, setText] = useState('');
    const [num, setNum] = useState<number | null>(null);
    const saving = useRef(false);

    const start = () => {
        if (!editable) return;
        setText(value == null ? '' : String(value));
        setNum(typeof value === 'number' ? value : (value == null || value === '' ? null : Number(value)));
        setEditing(true);
    };

    const commit = async () => {
        if (saving.current) return;
        const next = type === 'number' ? (num == null ? '' : String(num)) : text.trim();
        if (type === 'text' && !next) {
            setEditing(false);
            return;
        }
        if (next === String(value ?? '')) {
            setEditing(false);
            return;
        }
        saving.current = true;
        setEditing(false);
        try {
            await onSave(next);
        } finally {
            saving.current = false;
        }
    };

    if (!editing) {
        return (
            <span style={editable ? {cursor: 'pointer'} : undefined} onClick={start}>
                {value === '' || value == null ? '-' : value}
                {editable ? <EditOutlined style={{marginLeft: 6, fontSize: 12, color: '#bfbfbf'}}/> : null}
            </span>
        );
    }

    return type === 'number' ? (
        <InputNumber
            size="small"
            autoFocus
            min={0}
            precision={0}
            value={num}
            onChange={setNum}
            style={{width: width ?? 80}}
            onPressEnter={() => void commit()}
            onBlur={() => void commit()}
        />
    ) : (
        <Input
            size="small"
            autoFocus
            value={text}
            onChange={(e) => setText(e.target.value)}
            style={{width: width ?? 160}}
            onPressEnter={() => void commit()}
            onBlur={() => void commit()}
        />
    );
}

export default function CategoryPage() {
    const {message, modal} = App.useApp();
    const access = useAccess();
    const canEdit = access.hasPermission('shop:category:edit');
    const canRemove = access.hasPermission('shop:category:remove');
    const actionRef = useRef<ActionType>();
    const [selected, setSelected] = useState<React.Key[]>([]);
    const [expandedKeys, setExpandedKeys] = useState<React.Key[]>([]);
    const lastKeyword = useRef('');
    const [options, setOptions] = useState<CategoryTreeOption[]>([]);
    const [editing, setEditing] = useState<CategoryRecord>();
    const [open, setOpen] = useState(false);
    const [moving, setMoving] = useState<CategoryRecord>();

    const refreshOptions = async () => {
        const rows = await getAllCategories();
        setOptions(toCategoryTreeOptions(buildTree(rows, 'categoryId', 'parentId')));
    };

    useEffect(() => {
        void refreshOptions();
    }, []);

    const openForm = async (record?: CategoryRecord, parentId?: number) => {
        if (record?.categoryId) {
            const detail = await getCategory(record.categoryId);
            setEditing(detail || record);
        } else {
            setEditing({
                categoryName: '',
                parentId: parentId ?? 0,
                sortOrder: 50,
                isShow: 1,
                isHot: 0,
            });
        }
        setOpen(true);
    };

    const saveField = (record: CategoryRecord, field: string) => async (val: string) => {
        await updateCategoryField(record.categoryId!, field, val);
        message.success('修改成功');
        actionRef.current?.reload();
    };

    const removeCategory = (record: CategoryRecord) => {
        modal.confirm({
            title: `确认删除分类「${record.categoryName}」？`,
            content: '分类下存在子分类或商品时无法删除。',
            onOk: async () => {
                await deleteCategory(record.categoryId!);
                message.success('删除成功');
                await refreshOptions();
                actionRef.current?.reload();
            },
        });
    };

    const columns: ProColumns<CategoryRecord>[] = [
        {title: '关键词', dataIndex: 'keyword', hideInTable: true, fieldProps: {placeholder: '请输入分类名称'}},
        {
            title: '分类名称',
            dataIndex: 'categoryName',
            search: false,
            width: 200,
            render: (_, record) => (
                <InlineField
                    value={record.categoryName}
                    editable={canEdit}
                    width={180}
                    onSave={saveField(record, 'category_name')}
                />
            ),
        },
        {
            title: '分类图片',
            dataIndex: 'categoryPic',
            search: false,
            width: 120,
            render: (_, record) => record.categoryPic ? (
                <Image
                    src={record.categoryPic}
                    width={30}
                    height={30}
                    alt=""
                    preview={false}
                    style={{objectFit: 'contain'}}
                />
            ) : null,
        },
        {
            title: '单位',
            dataIndex: 'measureUnit',
            search: false,
            render: (_, record) => (
                <InlineField
                    value={record.measureUnit}
                    editable={canEdit}
                    onSave={saveField(record, 'measure_unit')}
                />
            ),
        },
        {
            title: '是否热门',
            dataIndex: 'isHot',
            search: false,
            width: 100,
            render: (_, record) => (
                <Switch
                    checked={record.isHot === 1}
                    disabled={!canEdit}
                    onChange={async (checked) => {
                        await updateCategoryField(record.categoryId!, 'is_hot', checked ? '1' : '0');
                        message.success(checked ? '已设为热门' : '已取消热门');
                        actionRef.current?.reload();
                    }}
                />
            ),
        },
        {
            title: '是否显示',
            dataIndex: 'isShow',
            search: false,
            width: 100,
            render: (_, record) => (
                <Switch
                    checked={record.isShow === 1}
                    disabled={!canEdit}
                    onChange={async (checked) => {
                        await updateCategoryField(record.categoryId!, 'is_show', checked ? '1' : '0');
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
            width: 90,
            render: (_, record) => (
                <InlineField
                    value={record.sortOrder}
                    type="number"
                    editable={canEdit}
                    onSave={saveField(record, 'sort_order')}
                />
            ),
        },
        {
            title: '操作',
            valueType: 'option',
            width: 180,
            fixed: 'right',
            render: (_, record) => {
                const moreItems = [
                    canEdit ? {
                        key: 'move',
                        label: '商品转移',
                        icon: <SwapOutlined/>,
                        onClick: () => setMoving(record),
                    } : null,
                    canRemove ? {
                        key: 'del',
                        label: '删除',
                        danger: true,
                        icon: <DeleteOutlined/>,
                        onClick: () => removeCategory(record),
                    } : null,
                ].filter(Boolean);
                return [
                    <PermissionButton key="edit" type="link" size="small" style={{paddingInline: 4}}
                                      permission="shop:category:edit"
                                      onClick={() => void openForm(record)}>编辑</PermissionButton>,
                    <PermissionButton key="add" type="link" size="small" style={{paddingInline: 4}}
                                      permission="shop:category:add"
                                      onClick={() => void openForm(undefined, record.categoryId)}>添加子分类</PermissionButton>,
                    moreItems.length > 0 ? (
                        <Dropdown key="more" trigger={['hover']} menu={{items: moreItems as never[]}}>
                            <Button type="link" size="small" style={{paddingInline: 4}} icon={<MoreOutlined/>}/>
                        </Dropdown>
                    ) : null,
                ];
            },
        },
    ];

    return (
        <ShopPage title="商品分类" description="维护多级分类树、分类展示图与排序，支持行内直接编辑与商品转移" icon={<ApartmentOutlined/>}>
            <ProTable<CategoryRecord>
                rowKey="categoryId"
                actionRef={actionRef}
                columns={columns}
                pagination={false}
                expandable={{
                    expandedRowKeys: expandedKeys,
                    onExpandedRowsChange: (keys) => setExpandedKeys([...keys]),
                }}
                search={{labelWidth: 'auto'}}
                request={async (params) => {
                    const page = await listCategories({});
                    const keyword = String(params.keyword ?? '').trim();
                    let rows = page.rows;
                    if (keyword) {
                        const byId = new Map(rows.map((r) => [r.categoryId!, r]));
                        const keep = new Set<number>();
                        rows.forEach((r) => {
                            if (!r.categoryName.includes(keyword)) return;
                            let cur: CategoryRecord | undefined = r;
                            while (cur?.categoryId) {
                                keep.add(cur.categoryId);
                                cur = cur.parentId ? byId.get(cur.parentId) : undefined;
                            }
                        });
                        rows = rows.filter((r) => keep.has(r.categoryId!));
                    }
                    const data = buildTree(rows, 'categoryId', 'parentId');
                    // 与原版一致：默认全部收起，不自动展开所有父子节点；
                    // 仅在关键词搜索时展开命中项的祖先路径，便于看到搜索结果。
                    if (keyword) {
                        const parentIds: React.Key[] = [];
                        const collect = (nodes: CategoryRecord[]) => nodes.forEach((n) => {
                            if (n.children?.length) {
                                parentIds.push(n.categoryId!);
                                collect(n.children);
                            }
                        });
                        collect(data);
                        setExpandedKeys(parentIds);
                    } else if (lastKeyword.current) {
                        setExpandedKeys([]);
                    }
                    lastKeyword.current = keyword;
                    return {data, total: 0, success: true};
                }}
                rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                toolBarRender={() => [
                    <PermissionButton key="add" type="primary" icon={<PlusOutlined/>} permission="shop:category:add"
                                      onClick={() => void openForm()}>添加分类</PermissionButton>,
                    <PermissionButton key="batch" danger icon={<DeleteOutlined/>} permission="shop:category:remove"
                                      disabled={!selected.length}
                                      onClick={() => modal.confirm({
                                          title: `确认删除选中的 ${selected.length} 个分类？`,
                                          content: '存在子分类或已关联商品时，该分类无法删除。',
                                          onOk: async () => {
                                              await batchDeleteCategories(selected);
                                              message.success('删除成功');
                                              setSelected([]);
                                              await refreshOptions();
                                              actionRef.current?.reload();
                                          },
                                      })}>批量删除</PermissionButton>,
                    selected.length > 0 ? (
                        <span key="count" style={{color: 'rgba(0,0,0,0.65)'}}>
                            已选择：<b>{selected.length}</b> 项
                        </span>
                    ) : null,
                ]}
            />

            <ModalForm<CategoryRecord>
                title={editing?.categoryId ? '编辑分类' : '添加分类'}
                open={open}
                initialValues={editing}
                grid
                modalProps={{destroyOnHidden: true, width: 760, onCancel: () => setOpen(false)}}
                onFinish={async (values) => {
                    const payload: CategoryRecord = {
                        ...editing,
                        ...values,
                        parentId: values.parentId ?? 0,
                    };
                    if (editing?.categoryId) {
                        await updateCategory(payload);
                    } else {
                        await createCategory(payload);
                    }
                    message.success('操作成功');
                    setOpen(false);
                    await refreshOptions();
                    actionRef.current?.reload();
                    return true;
                }}
            >
                <ProFormText name="categoryName" label="分类名称" colProps={{span: 12}}
                             placeholder="请输入分类名称"
                             rules={[{required: true, message: '分类名称不能为空'}]}/>
                <ProFormText name="shortName" label="分类短名" colProps={{span: 12}}/>
                <ProFormTreeSelect name="parentId" label="上级分类" colProps={{span: 12}}
                                   placeholder="不选则为顶级分类"
                                   fieldProps={{treeData: options, allowClear: true}}/>
                <ProFormDigit name="sortOrder" label="排序" colProps={{span: 12}} min={0}/>
                <ProFormText name="measureUnit" label="数量单位" colProps={{span: 12}} placeholder="如：件、套"/>
                <ProFormText name="seoTitle" label="SEO 标题" colProps={{span: 12}}
                             placeholder="不填则显示默认标题"/>
                <ProFormText name="keywords" label="关键字" colProps={{span: 24}}/>
                <ProFormTextArea name="categoryDesc" label="分类描述" colProps={{span: 24}} fieldProps={{rows: 2}}/>
                <ProFormRadio.Group name="isHot" label="是否热门" colProps={{span: 12}} options={YES_NO_OPTIONS}/>
                <ProFormRadio.Group name="isShow" label="是否显示" colProps={{span: 12}} options={SHOW_OPTIONS}/>
                <ProFormItem name="categoryPic" label="分类图片"
                             extra="请统一上传比例为2:1的图片，宽200px，高100px（高清）">
                    <ImageUpload size={100} fit="cover" clearable/>
                </ProFormItem>
            </ModalForm>

            <ModalForm<{ targetCatId: number }>
                title={`转移「${moving?.categoryName || ''}」下的商品`}
                open={Boolean(moving)}
                modalProps={{destroyOnHidden: true, onCancel: () => setMoving(undefined)}}
                onFinish={async (values) => {
                    await moveCategoryProducts(moving!.categoryId!, values.targetCatId);
                    message.success('商品已转移');
                    setMoving(undefined);
                    actionRef.current?.reload();
                    return true;
                }}
            >
                <ProFormSelect
                    name="targetCatId"
                    label="目标分类"
                    rules={[{required: true, message: '请选择目标分类'}]}
                    options={options.filter((item) => item.value !== moving?.categoryId)}
                />
                <ProFormText label="说明" initialValue={`将「${moving?.categoryName || ''}」下的全部商品迁移到所选分类`}
                             fieldProps={{disabled: true}}/>
            </ModalForm>
        </ShopPage>
    );
}
