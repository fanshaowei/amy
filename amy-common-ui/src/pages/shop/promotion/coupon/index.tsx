import {CreditCardOutlined, DeleteOutlined, EditOutlined, PlusOutlined} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {ProTable} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import {App, Button, Card, DatePicker, Drawer, Form, Input, InputNumber, Popover, Radio, Select, Space, Switch, Tag, Typography} from 'antd';
import dayjs from 'dayjs';
import {useCallback, useEffect, useRef, useState} from 'react';
import {PermissionButton} from '@/components/PermissionButton';
import {
    batchCoupon,
    createCoupon,
    deleteCoupon,
    getCoupon,
    getCouponConfig,
    listCoupons,
    updateCoupon,
    updateCouponField,
} from '@/services/shop/coupon';
import type {CouponForm, CouponRank, CouponRecord} from '@/services/shop/coupon';
import {listProducts} from '@/services/shop/product';
import type {SelectOption} from '@/services/shop/common';

const TIME_FORMAT = 'YYYY-MM-DD HH:mm:ss';

/** 对齐原版 List.vue 顶部「按使用场景快速创建」的两张卡片 */
const QUICK_CARDS = [
    {couponType: 1, title: '满减券', desc: '例：满100元减20元\n便于合理控制活动成本'},
    {couponType: 2, title: '折扣券', desc: '例：满100元打9折\n提高店铺销量和客单价'},
];

/** 对齐原版 SelectGoodsRange.vue 的 range 单选文案 */
const RANGE_OPTIONS: SelectOption[] = [
    {label: '全部商品', value: 0},
    {label: '以下商品', value: 3},
    {label: '不含以下商品', value: 4},
];

/** 对齐 Info.vue 的 formState 初始值（编辑时由 detail 返回覆盖） */
function emptyForm(couponType = 1, isNewUser = 0): CouponForm {
    return {
        couponType,
        sendRange: 0,
        sendRangeData: [],
        isGlobal: 0,
        isShow: 1,
        isNewUser,
        couponUnit: 1,
        reduceType: 1,
        sendType: 1,
        limitUserRank: [],
        useStartDate: dayjs().format(TIME_FORMAT),
        useEndDate: dayjs().add(1, 'day').format(TIME_FORMAT),
        delayDay: 0,
        useDay: 0,
        sendNum: 1000,
        couponMoney: 20,
        couponDiscount: 8,
        minOrderAmount: 100,
        maxOrderAmount: 0,
        limitNum: isNewUser === 1 ? 1 : 0,
    };
}

/** 原版 Coupon::requestData 接受的字段（提交时按此裁剪，避免带入列表计算列） */
function buildPayload(values: Record<string, unknown>, editing?: CouponForm): CouponForm {
    const src = {...editing, ...values};
    const payload: CouponForm = {
        couponName: src.couponName,
        couponDesc: src.couponDesc,
        couponMoney: src.couponMoney,
        minOrderAmount: src.minOrderAmount,
        maxOrderAmount: src.maxOrderAmount,
        sendRange: src.sendRange,
        sendRangeData: src.sendRangeData,
        isGlobal: src.isGlobal,
        isNewUser: src.isNewUser,
        isShow: src.isShow,
        couponType: src.couponType,
        enabledClickGet: src.enabledClickGet,
        limitUserRank: src.limitUserRank,
        useStartDate: src.useStartDate,
        useEndDate: src.useEndDate,
        sendType: src.sendType,
        delayDay: src.delayDay,
        useDay: src.useDay,
        sendNum: src.sendNum,
        couponUnit: src.couponUnit,
        reduceType: src.reduceType,
        limitNum: src.limitNum,
        shopId: src.shopId,
    };
    // 原版 requestData：满减券 unset coupon_discount（落库默认 10.0）
    if (src.couponType === 2) payload.couponDiscount = src.couponDiscount;
    if (editing?.couponId) payload.couponId = editing.couponId;
    return payload;
}

/** 对齐原版 PopForm：点击单元格弹出小输入框，确认后调用 updateField */
function EditableField({record, field, value, suffix = '', numeric = false, onDone}: {
    record: CouponRecord;
    field: string;
    value?: number | string;
    suffix?: string;
    numeric?: boolean;
    onDone: () => void;
}) {
    const {message} = App.useApp();
    const [open, setOpen] = useState(false);
    const [input, setInput] = useState(String(value ?? ''));
    const text = value === undefined || value === null || value === '' ? '0' : String(value);
    const commit = async () => {
        if (numeric && (input.trim() === '' || Number.isNaN(Number(input)))) {
            message.warning('请输入数字');
            return;
        }
        if (input === text) {
            setOpen(false);
            return;
        }
        await updateCouponField(record.couponId!, field, input);
        setOpen(false);
        message.success('修改成功');
        onDone();
    };
    return (
        <Popover
            open={open}
            onOpenChange={(v) => {
                setOpen(v);
                if (v) setInput(text);
            }}
            trigger="click"
            content={
                <Space>
                    <Input size="small" style={{width: 160}} value={input} autoFocus
                           onChange={(e) => setInput(e.target.value)}
                           onPressEnter={() => void commit()}/>
                    <Button size="small" type="primary" onClick={() => void commit()}>确定</Button>
                </Space>
            }
        >
            <Typography.Text style={{cursor: 'pointer', borderBottom: '1px dashed #d9d9d9'}}>
                {text}{suffix}
            </Typography.Text>
        </Popover>
    );
}

export default function CouponPage() {
    const {message, modal} = App.useApp();
    const actionRef = useRef<ActionType>();
    const [form] = Form.useForm();
    const [selected, setSelected] = useState<React.Key[]>([]);
    const [open, setOpen] = useState(false);
    const [editing, setEditing] = useState<CouponForm | undefined>();
    const [ranks, setRanks] = useState<CouponRank[]>([]);
    const [products, setProducts] = useState<SelectOption[]>([]);
    const [submitting, setSubmitting] = useState(false);
    /** 对齐 Info.vue 的 isProduct：适用商品为指定范围却未选商品时显示红字 */
    const [productError, setProductError] = useState(false);
    /** 对齐 Info.vue 的 dateType：1天/7天/15天快捷按钮，-1 表示自定义日期 */
    const [dateType, setDateType] = useState<number | undefined>(0);

    // 表单字段联动（原版 el-form 的 v-model 直接绑定 formState）
    const reduceType = Form.useWatch('reduceType', form);
    const sendType = Form.useWatch('sendType', form);
    const sendRange = Form.useWatch('sendRange', form);
    const sendRangeData = Form.useWatch('sendRangeData', form);
    const couponType = Form.useWatch('couponType', form);
    const isNewUser = Form.useWatch('isNewUser', form);
    const couponMoney = Form.useWatch('couponMoney', form);
    const couponDiscount = Form.useWatch('couponDiscount', form);
    const minOrderAmount = Form.useWatch('minOrderAmount', form);
    const couponUnit = Form.useWatch('couponUnit', form);
    const delayDay = Form.useWatch('delayDay', form);
    const useDay = Form.useWatch('useDay', form);

    const setField = (name: string, value: unknown) => form.setFieldsValue({[name]: value});

    const loadOptions = useCallback(async () => {
        try {
            const [rankList, productPage] = await Promise.all([getCouponConfig(), listProducts({page: 1, size: 200})]);
            setRanks(rankList ?? []);
            setProducts((productPage.rows ?? []).map((p) => ({label: p.productName || `#${p.productId}`, value: p.productId as number})));
        } catch {
            // 失败提示由全局错误处理统一弹出
        }
    }, []);

    useEffect(() => {
        void loadOptions();
    }, [loadOptions]);

    /** 对齐原版 List.vue 的 DialogForm：新增带 couponType，编辑传 id 走 detail */
    const openForm = async (couponTypeFromCard?: number, record?: CouponRecord) => {
        const values: CouponForm = record?.couponId
            ? await getCoupon(record.couponId)
            : emptyForm(couponTypeFromCard);
        setEditing(values);
        setProductError(false);
        setDateType(values.useStartDate && values.useEndDate ? -1 : 0);
        setOpen(true);
        form.resetFields();
        form.setFieldsValue({
            ...values,
            dateRange: values.useStartDate && values.useEndDate
                ? [dayjs(values.useStartDate), dayjs(values.useEndDate)]
                : undefined,
        });
    };

    /** 对齐 Info.vue 的 changeDateType：0/1/2 分别 1/7/15 天，手动选日期时置 -1 */
    const changeDateType = (value: number) => {
        if (value === -1) {
            setDateType(-1);
            return;
        }
        setDateType(value);
        const days = [1, 7, 15][value] ?? 1;
        const start = dayjs();
        setField('dateRange', [start, start.add(days, 'day')]);
    };

    /** 对齐 Info.vue 的 validateProduct */
    const validateProduct = () => {
        const invalid = Number(sendRange) > 0 && (!sendRangeData || sendRangeData.length === 0);
        setProductError(invalid);
        return !invalid;
    };

    const submit = async () => {
        if (!validateProduct()) return;
        const values = await form.validateFields();
        setSubmitting(true);
        try {
            const range = values.dateRange as [dayjs.Dayjs, dayjs.Dayjs] | undefined;
            const payload = buildPayload({
                ...values,
                dateRange: undefined,
                useStartDate: range?.[0]?.format(TIME_FORMAT) ?? '',
                useEndDate: range?.[1]?.format(TIME_FORMAT) ?? '',
            }, editing);
            if (editing?.couponId) {
                await updateCoupon(payload);
            } else {
                await createCoupon(payload);
            }
            message.success('操作成功');
            setOpen(false);
            actionRef.current?.reload();
        } finally {
            setSubmitting(false);
        }
    };

    /** 原版 validateReduce：按 reduceType 与 couponType 校验优惠内容必填且 > 0 */
    const validateReduce = () => {
        const num = (name: string) => Number(form.getFieldValue(name) ?? 0);
        const reduceOK = num('couponType') === 2 ? num('couponDiscount') > 0 : num('couponMoney') > 0;
        if (num('reduceType') === 1) {
            if (num('minOrderAmount') <= 0 || !reduceOK) return Promise.reject(new Error('请填写'));
        } else if (!reduceOK) {
            return Promise.reject(new Error('请填写'));
        }
        return Promise.resolve();
    };

    /** 原版 validateSendTime：两种方式分别校验 */
    const validateSendTime = () => {
        const num = (name: string) => Number(form.getFieldValue(name) ?? 0);
        if (num('sendType') === 1) {
            const range = form.getFieldValue('dateRange');
            if (!range?.[0] || !range?.[1]) return Promise.reject(new Error('请输入用券时间'));
        } else if (!num('delayDay') && !num('useDay')) {
            return Promise.reject(new Error('请输入用券时间'));
        }
        return Promise.resolve();
    };

    const columns: ProColumns<CouponRecord>[] = [
        {title: '关键词', dataIndex: 'keyword', hideInTable: true},
        {
            title: '优惠券名称', dataIndex: 'couponName', search: false, width: 200,
            render: (_, record) => (
                <EditableField record={record} field="coupon_name" value={record.couponName}
                               onDone={() => actionRef.current?.reload()}/>
            ),
        },
        {
            title: '发放类型', search: false, width: 180,
            render: (_, record) => (
                <Space size={4} wrap>
                    <span>{record.couponType === 2 ? '折扣券' : '满减券'}</span>
                    {record.isNewUser === 1 && <Tag color="green">新人专享</Tag>}
                    {record.isNewUser === 2 && <Tag color="green">会员专享</Tag>}
                </Space>
            ),
        },
        {
            title: '优惠券金额(折扣)', dataIndex: 'couponMoney', search: false, sorter: true, width: 160,
            render: (_, record) => record.couponType === 2
                ? <EditableField record={record} field="coupon_discount" value={record.couponDiscount}
                                 suffix="折" numeric onDone={() => actionRef.current?.reload()}/>
                : <EditableField record={record} field="coupon_money" value={record.couponMoney}
                                 numeric onDone={() => actionRef.current?.reload()}/>,
        },
        {
            title: '优惠门槛', dataIndex: 'minOrderAmount', search: false, sorter: true, width: 150,
            render: (_, record) => record.reduceType === 2
                ? '无门槛券'
                : <EditableField record={record} field="min_order_amount" value={record.minOrderAmount}
                                 suffix={record.couponUnit === 2 ? '件' : '元'} numeric
                                 onDone={() => actionRef.current?.reload()}/>,
        },
        {
            title: '是否展示', dataIndex: 'isShow', search: false, sorter: true, width: 110,
            render: (_, record) => (
                <Switch checked={record.isShow === 1}
                        onChange={async (checked) => {
                            await updateCouponField(record.couponId!, 'is_show', checked ? 1 : 0);
                            actionRef.current?.reload();
                        }}/>
            ),
        },
        {title: '活动时间', dataIndex: 'timeText', search: false, width: 320,
            render: (_, record) => record.timeText || '-'},
        {
            title: '操作', valueType: 'option', width: 130, fixed: 'right',
            render: (_, record) => [
                <PermissionButton key="edit" type="link" size="small" icon={<EditOutlined/>}
                                  permission="shop:coupon:edit"
                                  onClick={() => void openForm(undefined, record)}>编辑</PermissionButton>,
                <PermissionButton key="del" type="link" danger size="small" icon={<DeleteOutlined/>}
                                  permission="shop:coupon:remove"
                                  onClick={() => modal.confirm({
                                      title: `确认删除优惠券「${record.couponName}」？`,
                                      onOk: async () => {
                                          await deleteCoupon(record.couponId!);
                                          message.success('删除成功');
                                          actionRef.current?.reload();
                                      },
                                  })}>删除</PermissionButton>,
            ],
        },
    ];

    /** 原版 RadioType：两张带说明的单选卡片，仅 isNewUser != 0 时展示 */
    const couponTypeCards = (
        <Form.Item name="couponType" label="优惠券类型">
            <Radio.Group style={{display: 'flex', gap: 12, width: '100%'}}>
                {[
                    {key: 1, title: '满减券', desc: '例：满100减20'},
                    {key: 2, title: '折扣券', desc: '例：满100打8折'},
                ].map((item) => (
                    <Card key={item.key} size="small" hoverable style={{width: 220}}
                          styles={{body: {padding: 12}}}
                          onClick={() => setField('couponType', item.key)}>
                        <Radio value={item.key} style={{fontWeight: 500}}>{item.title}</Radio>
                        <div style={{fontSize: 12, color: '#888', marginTop: 6}}>{item.desc}</div>
                    </Card>
                ))}
            </Radio.Group>
        </Form.Item>
    );

    /** 优惠内容两行共用的减/打输入框（活动行受控绑定 store，禁用行只展示同值） */
    const reduceInput = (disabled: boolean) => couponType === 2
        ? <InputNumber size="small" style={{width: 180}} min={0.1} max={9.9} precision={1}
                       addonAfter="折" disabled={disabled} value={couponDiscount}
                       onChange={(v) => setField('couponDiscount', v)}/>
        : <InputNumber size="small" style={{width: 180}} min={0} precision={2}
                       addonAfter="元" disabled={disabled} value={couponMoney}
                       onChange={(v) => setField('couponMoney', v)}/>;

    return (
        <ShopPage title="优惠券" description="按使用场景创建满减券与折扣券，管理发放与使用规则" icon={<CreditCardOutlined/>}>
            {/* 对齐原版 List.vue：按使用场景快速创建 */}
            <div style={{marginBottom: 24}}>
                <Typography.Text strong style={{display: 'block', marginBottom: 16}}>按使用场景快速创建</Typography.Text>
                <div style={{display: 'flex', gap: 15, flexWrap: 'wrap'}}>
                    {QUICK_CARDS.map((card) => (
                        <Card key={card.couponType} size="small" style={{width: 170, textAlign: 'center'}}>
                            <div style={{fontSize: 16, marginBottom: 10}}>{card.title}</div>
                            <Typography.Text type="secondary" style={{fontSize: 12, whiteSpace: 'pre-line', display: 'block', minHeight: 36}}>
                                {card.desc}
                            </Typography.Text>
                            <PermissionButton type="primary" icon={<PlusOutlined/>} permission="shop:coupon:add"
                                              style={{marginTop: 12}}
                                              onClick={() => void openForm(card.couponType)}>立即新建</PermissionButton>
                        </Card>
                    ))}
                </div>
            </div>

            <ProTable<CouponRecord>
                rowKey="couponId"
                actionRef={actionRef}
                columns={columns}
                search={{labelWidth: 'auto'}}
                pagination={{defaultPageSize: 15, showSizeChanger: true}}
                rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                request={async (params, sort) => {
                    const entry = Object.entries(sort ?? {})[0];
                    const res = await listCoupons({
                        keyword: String(params.keyword ?? '').trim() || undefined,
                        page: params.current ?? 1,
                        size: params.pageSize ?? 15,
                        sort_field: entry?.[0],
                        sort_order: entry?.[1] === 'ascend' ? 'asc' : entry?.[1] === 'descend' ? 'desc' : undefined,
                    });
                    return {data: res.rows, total: res.total, success: true};
                }}
                toolBarRender={() => [
                    <PermissionButton key="batch" danger icon={<DeleteOutlined/>} permission="shop:coupon:remove"
                                      disabled={!selected.length}
                                      onClick={() => modal.confirm({
                                          title: `您确认要批量删除所选 ${selected.length} 项数据吗？`,
                                          onOk: async () => {
                                              await batchCoupon(selected);
                                              message.success('删除成功');
                                              setSelected([]);
                                              actionRef.current?.reload();
                                          },
                                      })}>批量删除</PermissionButton>,
                ]}
            />

            {/* 对齐原版 List.vue 的 DialogForm(isDrawer, width=800px, path=promotion/coupon/Info) */}
            <Drawer title={editing?.couponId ? '编辑优惠券' : couponType === 2 ? '添加折扣券' : '添加满减券'}
                    width={800} open={open}
                    onClose={() => setOpen(false)} destroyOnHidden
                    extra={<Button type="primary" loading={submitting} onClick={() => void submit()}>提交</Button>}>
                <Form form={form} layout="vertical">
                    {/* 内联输入共用的隐藏字段注册，保证 useWatch / validateFields 能取到 store 中的值 */}
                    {['couponMoney', 'couponDiscount', 'minOrderAmount', 'couponUnit', 'delayDay', 'useDay',
                        'sendRangeData', 'isNewUser'].map((name) => (
                        <Form.Item key={name} name={name} noStyle><Input style={{display: 'none'}}/></Form.Item>
                    ))}

                    {Number(isNewUser) !== 0
                        ? couponTypeCards
                        : <Form.Item name="couponType" noStyle><Input style={{display: 'none'}}/></Form.Item>}

                    <Form.Item name="couponName" label="优惠券名称" rules={[{required: true, message: '请输入优惠券名称'}]}>
                        <Input maxLength={60} placeholder="请输入优惠券名称"/>
                    </Form.Item>

                    {/* 对齐 Info.vue 的「优惠内容」：两行 radio + 内联输入，非选中行禁用 */}
                    <Form.Item name="reduceType" label="优惠内容"
                               rules={[{required: true, message: '请选择优惠内容'}, {validator: validateReduce}]}>
                        <Radio.Group style={{display: 'block'}}>
                            <div style={{marginBottom: 16, display: 'flex', alignItems: 'center', gap: 10}}>
                                <Radio value={1}/>
                                <span>满</span>
                                <InputNumber size="small" style={{width: 240}} min={0}
                                             precision={Number(couponUnit) === 1 ? 2 : 0}
                                             disabled={reduceType === 2} value={minOrderAmount}
                                             onChange={(v) => setField('minOrderAmount', v)}
                                             addonAfter={
                                                 <Radio.Group size="small" value={couponUnit}
                                                              options={[{label: '元', value: 1}, {label: '件', value: 2}]}
                                                              onChange={(e) => setField('couponUnit', e.target.value)}/>
                                             }/>
                                <span>, {couponType === 2 ? '打' : '减'}</span>
                                {reduceInput(reduceType === 2)}
                            </div>
                            <div style={{display: 'flex', alignItems: 'center', gap: 10}}>
                                <Radio value={2}/>
                                <span>无门槛, {couponType === 2 ? '打' : '减'}</span>
                                {reduceInput(reduceType === 1)}
                            </div>
                        </Radio.Group>
                    </Form.Item>

                    {couponType === 2 && (
                        <Form.Item name="maxOrderAmount" label="优惠上限" extra="最多可打折的金额, 默认 0 表示无限制">
                            <InputNumber min={0} precision={2} style={{width: 180}} addonAfter="元"/>
                        </Form.Item>
                    )}

                    {/* 对齐 Info.vue 的「用券时间」：固定时间范围 / 领券后 N 天 两行 */}
                    <Form.Item name="sendType" label="用券时间"
                               rules={[{required: true, message: '请选择用券时间'}, {validator: validateSendTime}]}>
                        <Radio.Group style={{display: 'block'}}>
                            <div style={{marginBottom: 16}}>
                                <div style={{display: 'flex', alignItems: 'center', gap: 10}}>
                                    <Radio value={1}/>
                                    <Form.Item name="dateRange" noStyle>
                                        <DatePicker.RangePicker showTime format={TIME_FORMAT} style={{width: 400}}
                                                                disabled={sendType === 0}
                                                                onCalendarChange={() => changeDateType(-1)}/>
                                    </Form.Item>
                                    <Radio.Group size="small" optionType="button" value={dateType}
                                                 disabled={sendType === 0}
                                                 options={[{label: '1天', value: 0}, {label: '7天', value: 1}, {label: '15天', value: 2}]}
                                                 onChange={(e) => changeDateType(e.target.value)}/>
                                </div>
                            </div>
                            <div style={{display: 'flex', alignItems: 'center', gap: 10}}>
                                <Radio value={0}/>
                                <span>领券后</span>
                                <InputNumber size="small" style={{width: 100}} min={0} precision={0}
                                             disabled={sendType === 1} value={delayDay}
                                             onChange={(v) => setField('delayDay', v)}/>
                                <span>, 有效期</span>
                                <InputNumber size="small" style={{width: 180}} min={0} precision={0} addonAfter="天"
                                             disabled={sendType === 1} value={useDay}
                                             onChange={(v) => setField('useDay', v)}/>
                            </div>
                        </Radio.Group>
                    </Form.Item>
                    {sendType === 0 && (
                        <div style={{marginTop: -16, marginBottom: 16, color: '#888', fontSize: 12}}>
                            领券后默认0天生效, 表示立即生效
                        </div>
                    )}

                    <Form.Item name="sendNum" label="发放总量" extra="修改优惠券总量时只能增加不能减少，请谨慎设置。"
                               rules={[{required: true, message: '请填写发放总量'}]}>
                        <InputNumber min={0} precision={0} style={{width: 180}} addonAfter="张"/>
                    </Form.Item>
                    <Form.Item name="limitNum" label="领取次数限制"
                               extra={isNewUser === 1 ? '新人专享券仅限领取一次' : '限制每个用户最多可领次数, 默认 0 表示无领取限制'}
                               rules={[{required: true, message: '请设置领取次数'}]}>
                        <InputNumber min={0} precision={0} disabled={isNewUser === 1} style={{width: 180}} addonAfter="次"/>
                    </Form.Item>

                    {isNewUser === 1 && <Form.Item label="领取客户限制">新人专享</Form.Item>}
                    {isNewUser === 2 && (
                        <Form.Item name="limitUserRank" label="领取客户限制"
                                   rules={[{required: true, message: '请选择可用会员等级'}]}>
                            <Select mode="multiple" style={{width: 300}} placeholder="请选择"
                                    options={ranks.map((r) => ({label: r.rankName, value: r.rankId}))}/>
                        </Form.Item>
                    )}

                    {/* 对齐 SelectGoodsRange.vue：范围单选 + 商品选择 + 未选商品的红字提示 */}
                    <Form.Item name="sendRange" label="适用商品">
                        <Radio.Group options={RANGE_OPTIONS}
                                     onChange={(e) => {
                                         setField('sendRangeData', []);
                                         if (Number(e.target.value) === 0) setProductError(false);
                                     }}/>
                    </Form.Item>
                    {Number(sendRange) > 0 && (
                        <Form.Item label="选择商品" validateStatus={productError ? 'error' : undefined}
                                   help={productError ? '请选择商品' : undefined}>
                            <Select mode="multiple" showSearch optionFilterProp="label" placeholder="请选择商品"
                                    value={sendRangeData ?? []} style={{width: '100%'}}
                                    options={products}
                                    onChange={(v) => {
                                        setField('sendRangeData', v);
                                        if (v.length) setProductError(false);
                                    }}/>
                        </Form.Item>
                    )}

                    <Form.Item name="isShow" label="是否展示">
                        <Radio.Group options={[{label: '是', value: 1}, {label: '否', value: 0}]}/>
                    </Form.Item>
                    <Form.Item name="couponDesc" label="券使用说明">
                        <Input.TextArea rows={6}/>
                    </Form.Item>
                </Form>
            </Drawer>
        </ShopPage>
    );
}
