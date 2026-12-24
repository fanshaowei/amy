import {DeleteOutlined, EditOutlined, PlusOutlined, ThunderboltOutlined} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {ProTable} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import {App, Button, DatePicker, Drawer, Form, Input, InputNumber, Modal, Select, Space, Typography} from 'antd';
import dayjs from 'dayjs';
import {useCallback, useEffect, useRef, useState} from 'react';
import {PermissionButton} from '@/components/PermissionButton';
import {resolveFileSrc} from '@/utils/fileUrl';
import {
    batchSeckill,
    createSeckill,
    deleteSeckill,
    getSeckill,
    listSeckills,
    updateSeckill,
} from '@/services/shop/seckill';
import type {SeckillForm, SeckillProductItem, SeckillRecord} from '@/services/shop/seckill';
import {getProductDetail, listProducts} from '@/services/shop/product';
import type {SelectOption} from '@/services/shop/common';

const TIME_FORMAT = 'YYYY-MM-DD HH:mm:ss';

/** SKU 的 sku_data 在原版为 [{name,value}] JSON 串 */
function parseSkuData(raw?: string): {name?: string; value?: string}[] {
    if (!raw) return [];
    try {
        const parsed = JSON.parse(raw);
        return Array.isArray(parsed) ? parsed : [];
    } catch {
        return [];
    }
}

/** 对齐 Info.vue 的 formState 初始值 */
function emptyForm(): SeckillForm {
    return {seckillItem: [], seckillLimitNum: 0, shopId: 0};
}

/** 对齐 Info.vue 的商品选择结果表格（含秒杀价/库存输入与批量设置） */
function ProductSkuEditor({items, onChange, readOnly}: {
    items: SeckillProductItem[];
    onChange: (items: SeckillProductItem[]) => void;
    readOnly: boolean;
}) {
    const [batchPrice, setBatchPrice] = useState(false);
    const [batchStock, setBatchStock] = useState(false);
    const [price, setPrice] = useState('');
    const [stock, setStock] = useState('');

    const patch = (index: number, values: Partial<SeckillProductItem>) => {
        onChange(items.map((it, i) => i === index ? {...it, ...values} : it));
    };

    if (!items.length) return null;
    return (
        <div style={{border: '1px solid #f0f0f0'}}>
            <div style={{display: 'flex', background: '#f5f6fa', fontWeight: 600, padding: '10px 0'}}>
                <div style={{flex: 1, padding: '0 10px'}}>商品信息</div>
                <div style={{width: 110, padding: '0 10px'}}>秒杀价</div>
                <div style={{width: 110, padding: '0 10px'}}>秒杀库存</div>
                {!readOnly && items.length > 1 && <div style={{width: 90, padding: '0 10px'}}>操作</div>}
            </div>
            {items.map((item, index) => (
                <div key={item.skuId ?? index}
                     style={{display: 'flex', alignItems: 'center', borderTop: '1px solid #f0f0f0', padding: '10px 0'}}>
                    <div style={{flex: 1, padding: '0 10px', display: 'flex', gap: 10, alignItems: 'center'}}>
                        {item.picThumb && <img src={resolveFileSrc(item.picThumb)} width={50} height={50} alt=""/>}
                        <div>
                            <div>{item.productName}</div>
                            {(item.skuData ?? []).map((s, i) => (
                                <Typography.Text key={i} type="secondary" style={{fontSize: 12, display: 'block'}}>
                                    <b>{s.name}：</b>{s.value}
                                </Typography.Text>
                            ))}
                            {!item.skuData?.length && item.skuValue && (
                                <Typography.Text type="secondary" style={{fontSize: 12}}>{item.skuValue}</Typography.Text>
                            )}
                        </div>
                    </div>
                    <div style={{width: 110, padding: '0 10px'}}>
                        <InputNumber size="small" min={0} precision={2} disabled={readOnly}
                                     value={item.seckillPrice === '' || item.seckillPrice === undefined ? undefined : Number(item.seckillPrice)}
                                     onChange={(v) => patch(index, {seckillPrice: v ?? ''})}/>
                        <div style={{fontSize: 12, color: '#999'}}>价格(元)：{item.skuPrice ?? item.productPrice ?? ''}</div>
                    </div>
                    <div style={{width: 110, padding: '0 10px'}}>
                        <InputNumber size="small" min={0} precision={0} disabled={readOnly}
                                     value={item.seckillStock === '' || item.seckillStock === undefined ? undefined : Number(item.seckillStock)}
                                     onChange={(v) => patch(index, {seckillStock: v ?? ''})}/>
                        <div style={{fontSize: 12, color: '#999'}}>现有库存：{item.skuStock ?? item.productStock ?? ''}</div>
                    </div>
                    {!readOnly && items.length > 1 && (
                        <div style={{width: 90, padding: '0 10px'}}>
                            <Button type="link" size="small" danger={!!item.secondsSeckill}
                                    onClick={() => patch(index, {secondsSeckill: item.secondsSeckill ? 0 : 1})}>
                                {item.secondsSeckill ? '已参加' : '参加秒杀'}
                            </Button>
                        </div>
                    )}
                </div>
            ))}
            {!readOnly && (
                <div style={{display: 'flex', alignItems: 'center', gap: 10, padding: 10, borderTop: '1px solid #f0f0f0'}}>
                    <span>批量设置：</span>
                    {batchPrice ? (
                        <Space size={4}>
                            <InputNumber size="small" min={0} precision={2} placeholder="请输入秒杀价格" value={price === '' ? undefined : Number(price)}
                                         onChange={(v) => setPrice(v === null || v === undefined ? '' : String(v))}/>
                            <Button type="link" size="small" onClick={() => {
                                onChange(items.map((it) => it.secondsSeckill ? {...it, seckillPrice: price} : it));
                                setPrice('');
                                setBatchPrice(false);
                            }}>保存</Button>
                            <Button type="link" size="small" onClick={() => setBatchPrice(false)}>取消</Button>
                        </Space>
                    ) : <Button type="link" size="small" onClick={() => setBatchPrice(true)}>秒杀价格</Button>}
                    {batchStock ? (
                        <Space size={4}>
                            <InputNumber size="small" min={0} precision={0} placeholder="请输入秒杀库存" value={stock === '' ? undefined : Number(stock)}
                                         onChange={(v) => setStock(v === null || v === undefined ? '' : String(v))}/>
                            <Button type="link" size="small" onClick={() => {
                                onChange(items.map((it) => it.secondsSeckill ? {...it, seckillStock: stock} : it));
                                setStock('');
                                setBatchStock(false);
                            }}>保存</Button>
                            <Button type="link" size="small" onClick={() => setBatchStock(false)}>取消</Button>
                        </Space>
                    ) : <Button type="link" size="small" onClick={() => setBatchStock(true)}>秒杀库存</Button>}
                </div>
            )}
        </div>
    );
}

/** 限时秒杀：对齐 Tigshop promotion/seckill/List.vue + Info.vue + SelectProduct 选商品 */
export default function SeckillPage() {
    const {message, modal} = App.useApp();
    const actionRef = useRef<ActionType>();
    const [form] = Form.useForm();
    const [selected, setSelected] = useState<React.Key[]>([]);
    const [open, setOpen] = useState(false);
    const [editing, setEditing] = useState<SeckillForm | undefined>();
    const [items, setItems] = useState<SeckillProductItem[]>([]);
    const [submitting, setSubmitting] = useState(false);
    const [pickerOpen, setPickerOpen] = useState(false);
    const [pickedId, setPickedId] = useState<number | undefined>();
    const [products, setProducts] = useState<SelectOption[]>([]);

    const loadProducts = useCallback(async () => {
        try {
            const page = await listProducts({page: 1, size: 200});
            setProducts((page.rows ?? []).map((p) => ({label: p.productName || `#${p.productId}`, value: p.productId as number})));
        } catch {
            // 失败提示由全局错误处理统一弹出
        }
    }, []);

    useEffect(() => {
        void loadProducts();
    }, [loadProducts]);

    const openForm = async (record?: SeckillRecord) => {
        const values: SeckillForm = record?.seckillId ? await getSeckill(record.seckillId) : emptyForm();
        setEditing(values);
        setItems(values.seckillItem ?? []);
        setOpen(true);
        form.resetFields();
        form.setFieldsValue({
            ...values,
            dateRange: values.seckillStartTime && values.seckillEndTime
                ? [dayjs(values.seckillStartTime), dayjs(values.seckillEndTime)] : undefined,
        });
    };

    /** 对齐 Info.vue 的 loadList：选中商品后加载 SKU 明细填充 seckillItem */
    const confirmProduct = async () => {
        if (!pickedId) {
            message.warning('请选择商品');
            return;
        }
        const detail = await getProductDetail(pickedId);
        const product = detail?.item;
        const skus = detail?.product_list ?? [];
        const base = {
            productId: pickedId,
            productName: product?.productName,
            picThumb: product?.picThumb,
            secondsSeckill: 1,
            tipValue: '已参加',
            seckillPrice: '',
            seckillStock: '',
        };
        const rows: SeckillProductItem[] = skus.length
            ? skus.map((sku) => ({
                ...base,
                skuId: sku.skuId,
                skuData: parseSkuData(sku.skuData),
                skuValue: sku.skuValue,
                skuSn: sku.skuSn,
                skuTsn: sku.skuTsn,
                skuPrice: sku.skuPrice,
                skuStock: sku.skuStock,
            }))
            : [{...base, skuId: 0, skuPrice: product?.productPrice, skuStock: product?.productStock}];
        setItems(rows);
        setEditing((prev) => ({...(prev ?? emptyForm()), productId: pickedId}));
        setPickerOpen(false);
        setPickedId(undefined);
    };

    const submit = async () => {
        const values = await form.validateFields();
        const active = items.filter((it) => it.secondsSeckill);
        if (!active.length) {
            message.error('请至少设置一项参加秒杀的商品!');
            return;
        }
        if (active.some((it) => it.seckillPrice === '' || it.seckillPrice === undefined
            || it.seckillStock === '' || it.seckillStock === undefined)) {
            message.error('请设置秒杀价格和秒杀库存!');
            return;
        }
        const range = values.dateRange as [dayjs.Dayjs, dayjs.Dayjs] | undefined;
        if (!range?.[0] || !range?.[1]) {
            message.error('活动时间不能为空');
            return;
        }
        setSubmitting(true);
        try {
            const payload: SeckillForm = {
                seckillId: editing?.seckillId,
                seckillName: values.seckillName,
                seckillStartTime: range[0].format(TIME_FORMAT),
                seckillEndTime: range[1].format(TIME_FORMAT),
                seckillLimitNum: editing?.seckillLimitNum ?? 0,
                productId: editing?.productId,
                shopId: editing?.shopId ?? 0,
                seckillItem: active.map((it) => ({
                    skuId: it.skuId ?? 0,
                    secondsSeckill: 1,
                    seckillPrice: it.seckillPrice,
                    seckillStock: it.seckillStock,
                })),
            };
            if (editing?.seckillId) await updateSeckill(payload);
            else await createSeckill(payload);
            message.success('操作成功');
            setOpen(false);
            actionRef.current?.reload();
        } finally {
            setSubmitting(false);
        }
    };

    const columns: ProColumns<SeckillRecord>[] = [
        {title: '关键词', dataIndex: 'keyword', hideInTable: true,
            renderFormItem: () => <Input placeholder="输入秒杀名称" allowClear/>},
        {title: '秒杀名称', dataIndex: 'seckillName', search: false, sorter: true},
        {title: '商品名称', dataIndex: 'productName', search: false},
        {title: '秒杀开始时间', dataIndex: 'seckillStartTime', search: false, sorter: true, width: 170},
        {title: '秒杀结束时间', dataIndex: 'seckillEndTime', search: false, sorter: true, width: 170},
        {title: '秒杀状态', dataIndex: 'statusName', search: false, width: 100,
            render: (_, record) => (
                <span style={{color: record.statusName === '已结束' ? 'red'
                    : record.statusName === '进行中' ? 'green' : undefined}}>{record.statusName}</span>
            )},
        {title: '操作', valueType: 'option', width: 130, fixed: 'right',
            render: (_, record) => [
                <PermissionButton key="edit" type="link" size="small" icon={<EditOutlined/>}
                                  permission="shop:seckill:edit"
                                  onClick={() => void openForm(record)}>编辑</PermissionButton>,
                <PermissionButton key="del" type="link" danger size="small" icon={<DeleteOutlined/>}
                                  permission="shop:seckill:remove"
                                  onClick={() => modal.confirm({
                                      title: `确认删除秒杀活动「${record.seckillName}」？`,
                                      onOk: async () => {
                                          await deleteSeckill(record.seckillId!);
                                          message.success('删除成功');
                                          actionRef.current?.reload();
                                      },
                                  })}>删除</PermissionButton>,
            ]},
    ];

    return (
        <ShopPage title="限时秒杀" description="为单件商品配置秒杀价与活动库存，支持按规格单独设置" icon={<ThunderboltOutlined/>}>
            <ProTable<SeckillRecord>
                rowKey="seckillId"
                actionRef={actionRef}
                columns={columns}
                search={{labelWidth: 'auto'}}
                pagination={{defaultPageSize: 15, showSizeChanger: true}}
                rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                request={async (params, sort) => {
                    const entry = Object.entries(sort ?? {})[0];
                    const res = await listSeckills({
                        keyword: String(params.keyword ?? '').trim() || undefined,
                        page: params.current ?? 1,
                        size: params.pageSize ?? 15,
                        sort_field: entry?.[0],
                        sort_order: entry?.[1] === 'ascend' ? 'asc' : entry?.[1] === 'descend' ? 'desc' : undefined,
                    });
                    return {data: res.rows, total: res.total, success: true};
                }}
                toolBarRender={() => [
                    <PermissionButton key="add" type="primary" icon={<PlusOutlined/>}
                                      permission="shop:seckill:add" onClick={() => void openForm()}>添加限时秒杀</PermissionButton>,
                    <PermissionButton key="batch" danger icon={<DeleteOutlined/>}
                                      permission="shop:seckill:remove" disabled={!selected.length}
                                      onClick={() => modal.confirm({
                                          title: `您确认要批量删除所选 ${selected.length} 项数据吗？`,
                                          onOk: async () => {
                                              await batchSeckill(selected);
                                              message.success('删除成功');
                                              setSelected([]);
                                              actionRef.current?.reload();
                                          },
                                      })}>批量删除</PermissionButton>,
                    selected.length > 0
                        ? <span key="selected">已选择：<b>{selected.length}</b> 项</span>
                        : <span key="selected-empty"/>,
                ]}
            />

            <Drawer title={editing?.seckillId ? '编辑限时秒杀' : '添加限时秒杀'} width={800} open={open}
                    onClose={() => setOpen(false)} destroyOnHidden
                    extra={<Button type="primary" loading={submitting} onClick={() => void submit()}>提交</Button>}>
                <Form form={form} layout="vertical">
                    <Form.Item label="秒杀商品" required>
                        {!editing?.seckillId && (
                            <Space style={{marginBottom: 15}}>
                                <Button type="primary" disabled={items.length > 0}
                                        onClick={() => setPickerOpen(true)}>选择商品</Button>
                                {items.length > 0 && <Button onClick={() => setItems([])}>清空</Button>}
                            </Space>
                        )}
                        <ProductSkuEditor items={items} onChange={setItems} readOnly={!!editing?.seckillId}/>
                        <Typography.Text type="secondary" style={{fontSize: 12}}>
                            只能添加一件商品参与秒杀活动（支持对不同规格进行单独设置）
                        </Typography.Text>
                    </Form.Item>
                    <Form.Item name="seckillName" label="活动名称" rules={[{required: true, message: '活动名称不能为空!'}]}>
                        <Input maxLength={100} style={{width: 432}}/>
                    </Form.Item>
                    <Form.Item name="dateRange" label="活动日期" rules={[{required: true, message: '活动时间不能为空'}]}>
                        <DatePicker.RangePicker showTime format={TIME_FORMAT} style={{width: '100%'}}/>
                    </Form.Item>
                </Form>
            </Drawer>

            <Modal title="选择商品" open={pickerOpen} onCancel={() => setPickerOpen(false)}
                   onOk={() => void confirmProduct()} okText="确定" cancelText="取消" destroyOnHidden>
                <Select style={{width: '100%'}} showSearch optionFilterProp="label" placeholder="请选择商品"
                        value={pickedId} onChange={setPickedId} options={products}/>
                <Typography.Text type="secondary" style={{fontSize: 12, display: 'block', marginTop: 8}}>
                    只能选择一件商品，选择后可对不同规格单独设置秒杀价与库存
                </Typography.Text>
            </Modal>
        </ShopPage>
    );
}
