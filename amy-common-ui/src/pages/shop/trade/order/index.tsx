import {
    CaretDownOutlined,
    CaretUpOutlined,
    DownOutlined,
    EyeInvisibleOutlined,
    EyeOutlined,
    ProfileOutlined,
    SearchOutlined,
    StarFilled,
} from '@ant-design/icons';
import {history, useAccess, useLocation} from '@umijs/max';
import {
    App,
    Button,
    Checkbox,
    DatePicker,
    Dropdown,
    Empty,
    Input,
    Pagination,
    Select,
    Spin,
    Tag,
    Tooltip,
} from 'antd';
import type {MenuProps} from 'antd';
import type {Dayjs} from 'dayjs';
import {useCallback, useEffect, useMemo, useState} from 'react';
import type {ReactNode} from 'react';
import {formatUnixTime} from '@/services/shop/common';
import {
    cancelOrder,
    confirmOrderReceipt,
    deleteOrder,
    getOrderDetail,
    listOrders,
    setOrderConfirm,
    setOrderMark,
    setOrderPaid,
    splitStoreOrder,
} from '@/services/shop/order';
import type {OrderDetail, OrderItemRecord, OrderRecord} from '@/services/shop/order';
import {getAllLogistics} from '@/services/shop/shipping';
import type {LogisticsCompanyRecord} from '@/services/shop/shipping';
import {resolveFileSrc} from '@/utils/fileUrl';
import {ShopPage} from '../../ShopPage';
import {OrderActionModal} from './OrderActionModal';
import type {OrderAction} from './OrderActionModal';
import {OrderDetailDrawer} from './OrderDetailDrawer';
import {
    ORDER_MARK_COLORS,
    ORDER_MARK_OPTIONS,
    ORDER_STATUS_OPTIONS,
    ORDER_STATUS_TABS,
    PAY_CODE_OPTIONS,
    PAY_CODE_TEXT,
    PAY_STATUS_OPTIONS,
    PAY_TYPE_ID_TEXT,
    SHIPPING_STATUS_OPTIONS,
    optionText,
} from './constants';
import './order.less';

const money = (value?: number | null) => (value == null ? '-' : `¥${Number(value).toFixed(2)}`);

/** 字符串脱敏：保留前 front 位与后 end 位，中间以 * 替代（对齐原版 maskString） */
const maskString = (value: string | undefined | null, front = 1, end = 0) => {
    const str = value || '';
    if (!str) return '-';
    if (front + end >= str.length) return str;
    return str.slice(0, front) + '*'.repeat(str.length - front - end) + (end > 0 ? str.slice(-end) : '');
};

/** 手机号脱敏：保留前 3 后 4；座机保留区号与主号前后 2 位（对齐原版 MobileCard） */
const maskMobile = (mobile: string) => {
    if (!mobile) return '-';
    const digits = mobile.replace(/\D/g, '');
    if (digits.length <= 6) return mobile;
    if (/^0\d{2,3}-\d{7,8}$/.test(mobile)) {
        const [areaCode, mainNumber] = mobile.split('-');
        if (mainNumber && mainNumber.length > 4) {
            return `${areaCode}-${mainNumber.slice(0, 2)}${'*'.repeat(mainNumber.length - 4)}${mainNumber.slice(-2)}`;
        }
        return mobile;
    }
    let digitCount = 0;
    let out = '';
    for (const ch of mobile) {
        if (/\d/.test(ch)) {
            digitCount += 1;
            out += digitCount > 3 && digitCount <= digits.length - 4 ? '*' : ch;
        } else {
            out += ch;
        }
    }
    return out;
};

/** sku_data（[{sku_id, sku_value: "米白色;M", sku_name: "颜色;尺码"}]）拆成 名称:值 对 */
const parseSkuPairs = (raw?: string): {name: string; value: string}[] => {
    if (!raw) return [];
    const text = raw.trim();
    if (!text) return [];
    try {
        const parsed = JSON.parse(text);
        const list = Array.isArray(parsed) ? parsed : [parsed];
        const pairs: {name: string; value: string}[] = [];
        for (const item of list) {
            if (!item || typeof item !== 'object') continue;
            const names = String(item.sku_name ?? item.skuName ?? item.name ?? '')
                .split(/[;；]/)
                .map((s) => s.trim())
                .filter(Boolean);
            const values = String(item.sku_value ?? item.skuValue ?? item.value ?? '')
                .split(/[;；]/)
                .map((s) => s.trim())
                .filter(Boolean);
            if (names.length && values.length) {
                names.forEach((name, i) => pairs.push({name, value: values[i] ?? ''}));
            } else if (item.name || item.value) {
                pairs.push({name: String(item.name ?? ''), value: String(item.value ?? '')});
            }
        }
        return pairs;
    } catch {
        return [];
    }
};

function MaskedMobile({mobile}: {mobile?: string}) {
    const [visible, setVisible] = useState(false);
    if (!mobile) return <span className="order-consignee__value">-</span>;
    const toggle = () => setVisible((v) => !v);
    return (
        <span className="order-mobile">
            <span className="order-consignee__value">{visible ? mobile : maskMobile(mobile)}</span>
            <span
                className="order-mobile__eye"
                role="button"
                tabIndex={0}
                onClick={toggle}
                onKeyDown={(e) => {
                    if (e.key === 'Enter' || e.key === ' ') {
                        e.preventDefault();
                        toggle();
                    }
                }}
            >
                {visible ? <EyeOutlined/> : <EyeInvisibleOutlined/>}
            </span>
        </span>
    );
}

function ProductThumb({src}: {src: string}) {
    const [failed, setFailed] = useState(false);
    if (!src || failed) return <div className="order-product__img order-product__img--empty">无图</div>;
    return <img className="order-product__img" src={src} alt="" onError={() => setFailed(true)}/>;
}

function ProductCell({item}: {item: OrderItemRecord}) {
    const src = resolveFileSrc(item.picThumb);
    const pairs = parseSkuPairs(item.skuData);
    const name = item.productName || '暂无商品明细';
    return (
        <div className="order-product">
            <ProductThumb src={src}/>
            <div className="order-product__main">
                <div className="order-product__name" title={item.productName || undefined}>{name}</div>
                {pairs.length > 0 ? (
                    <div className="order-product__sku" title={pairs.map((p) => `${p.name}：${p.value}`).join(' | ')}>
                        {pairs.map((p, i) => (
                            <span key={`${p.name}-${i}`}>
                                {i > 0 ? <em>|</em> : null}
                                {p.name}：{p.value}
                            </span>
                        ))}
                    </div>
                ) : null}
                {item.productType === 0 ? (
                    <Tag color="red" bordered={false} className="order-virtual-tag">虚拟产品</Tag>
                ) : null}
            </div>
            <div className="order-product__price">
                <div>{money(item.price)}</div>
                <div className="order-product__qty">× {item.quantity ?? 0}</div>
            </div>
        </div>
    );
}

const TABLE_COLGROUP = (
    <colgroup>
        <col style={{width: '24%'}}/>
        <col style={{width: '10%'}}/>
        <col style={{width: '9%'}}/>
        <col style={{width: '21%'}}/>
        <col style={{width: '9%'}}/>
        <col style={{width: '9%'}}/>
        <col style={{width: '18%'}}/>
    </colgroup>
);

interface OrderGroupProps {
    record: OrderRecord;
    checked: boolean;
    onCheck: (checked: boolean) => void;
    onDetail: () => void;
    markMenuItems: NonNullable<MenuProps['items']>;
    onMark: (key: string) => void;
    inlineActions: ReactNode;
    moreItems: NonNullable<MenuProps['items']>;
    onMore: (key: string) => void;
}

function OrderGroup({
    record,
    checked,
    onCheck,
    onDetail,
    markMenuItems,
    onMark,
    inlineActions,
    moreItems,
    onMore,
}: OrderGroupProps) {
    const items = record.items && record.items.length > 0 ? record.items : [{} as OrderItemRecord];
    const span = items.length;
    const payLog = record.payLog;
    const payCodeName = payLog?.payCode ? PAY_CODE_TEXT[payLog.payCode] || payLog.payName || payLog.payCode : '';
    const memberName = record.user?.nickname || record.user?.username || '--';
    const statusText = optionText(ORDER_STATUS_OPTIONS, record.orderStatus);
    const statusClass = record.orderStatus === 0
        ? 'is-orange'
        : record.orderStatus === 3
            ? 'is-gray'
            : record.orderStatus === 5
                ? 'is-green'
                : 'is-black';
    const logisticsText = record.logisticsName || '';
    const showLogistics = Boolean(logisticsText);
    const shippingTypeName = record.shippingTypeName || '';
    const sameName = shippingTypeName === logisticsText;
    const orderSn = record.orderSn || `#${record.orderId}`;

    return (
        <div className={`order-card${record.isDel === 1 ? ' is-deleted' : ''}`}>
            <table className="order-table">
                {TABLE_COLGROUP}
                <thead>
                    <tr className="order-row-head">
                        <th colSpan={6}>
                            <div className="order-head-meta">
                                <Checkbox checked={checked} onChange={(e) => onCheck(e.target.checked)}/>
                                {record.mark ? (
                                    record.adminNote ? (
                                        <Tooltip title={record.adminNote}>
                                            <StarFilled
                                                className="order-head-mark"
                                                style={{color: ORDER_MARK_COLORS[record.mark] || '#ff5050'}}
                                            />
                                        </Tooltip>
                                    ) : (
                                        <StarFilled
                                            className="order-head-mark"
                                            style={{color: ORDER_MARK_COLORS[record.mark] || '#ff5050'}}
                                        />
                                    )
                                ) : null}
                                <span className="order-head-sn">订单编号：{orderSn}</span>
                                {payLog?.transactionId ? (
                                    <>
                                        <span className="order-head-divider"/>
                                        <span>交易单号：{payLog.transactionId}</span>
                                    </>
                                ) : null}
                                <span className="order-head-divider"/>
                                <span>下单时间：{formatUnixTime(record.addTime)}</span>
                                <span className="order-head-tags">
                                    {record.parentOrderId && record.parentOrderId > 0 ? (
                                        <Tooltip title="该订单已拆分，点击可查看父订单">
                                            <Tag bordered={false} className="order-tag">子订单</Tag>
                                        </Tooltip>
                                    ) : null}
                                    {record.shopId && record.shopId > 0 ? (
                                        <Tooltip title={`订单来自店铺：${record.shopId}`}>
                                            <Tag bordered={false} className="order-tag">店铺</Tag>
                                        </Tooltip>
                                    ) : null}
                                    {record.vendorId && record.vendorId > 0 ? (
                                        <Tooltip title={`订单来自供应商：${record.vendorId}`}>
                                            <Tag bordered={false} color="#c065ff" className="order-tag">供应商</Tag>
                                        </Tooltip>
                                    ) : null}
                                    {record.orderSource ? (
                                        <Tooltip title={`订单来自${record.orderSource}下单`}>
                                            <Tag bordered={false} className="order-tag order-tag--source">
                                                {record.orderSource}
                                            </Tag>
                                        </Tooltip>
                                    ) : null}
                                    {record.isExchangeOrder ? (
                                        <Tag bordered={false} color="red" className="order-tag">积分兑换</Tag>
                                    ) : null}
                                    {payLog && payCodeName ? (
                                        <Tooltip title={`订单使用${payCodeName}下单`}>
                                            <Tag bordered={false} color="blue" className="order-tag">{payCodeName}</Tag>
                                        </Tooltip>
                                    ) : null}
                                </span>
                            </div>
                        </th>
                        <th className="order-th-right">
                            <div className="order-head-actions">
                                <Button size="small" type="text" className="order-link-btn" onClick={onDetail}>
                                    查看详情
                                </Button>
                                <Dropdown menu={{items: markMenuItems, onClick: ({key}) => onMark(key)}} trigger={['click']}>
                                    <Button size="small" type="text" className="order-link-btn">标记</Button>
                                </Dropdown>
                            </div>
                        </th>
                    </tr>
                </thead>
                <tbody>
                    {items.map((item, index) => (
                        <tr key={item.itemId ?? index}>
                            <td>
                                <ProductCell item={item}/>
                            </td>
                            {index === 0 ? (
                                <>
                                    <td rowSpan={span} className="order-td-amount">
                                        <div className="order-amount__total">{money(record.totalAmount)}</div>
                                        <div className="order-amount__fee">(含运费：{Number(record.shippingFee ?? 0).toFixed(2)})</div>
                                    </td>
                                    <td
                                        rowSpan={span}
                                        className="order-td-member"
                                        title={record.userId ? `会员 ID：${record.userId}` : undefined}
                                    >
                                        {memberName}
                                    </td>
                                    <td rowSpan={span}>
                                        <div className="order-consignee">
                                            <div>
                                                收货人：<span className="order-consignee__value">
                                                    {maskString(record.consignee, 1, 1)}
                                                </span>
                                            </div>
                                            <div>
                                                手机号：<MaskedMobile mobile={record.mobile}/>
                                            </div>
                                            <div className="order-address" title={record.address || undefined}>
                                                <span>收货地址：</span>
                                                <span className="order-address__value">
                                                    {maskString(record.address, 16, 0)}
                                                </span>
                                            </div>
                                        </div>
                                    </td>
                                    <td rowSpan={span}>
                                        <div className="order-pay">
                                            <div>{PAY_TYPE_ID_TEXT[record.payTypeId ?? 3] || '线下支付'}</div>
                                            {showLogistics ? (
                                                <div className="order-logistics">
                                                    {shippingTypeName && !sameName ? `${shippingTypeName} ` : ''}
                                                    <span className="is-gray">{logisticsText}</span>
                                                </div>
                                            ) : null}
                                        </div>
                                    </td>
                                    <td rowSpan={span}>
                                        <span className={`order-status ${statusClass}`}>{statusText}</span>
                                    </td>
                                    <td rowSpan={span}>
                                        <div className="order-actions">
                                            {inlineActions}
                                            {moreItems.length > 0 ? (
                                                <Dropdown menu={{items: moreItems, onClick: ({key}) => onMore(key)}} trigger={['click']}>
                                                    <Button size="small" type="text" className="order-action-btn">
                                                        更多 <DownOutlined/>
                                                    </Button>
                                                </Dropdown>
                                            ) : null}
                                        </div>
                                    </td>
                                </>
                            ) : null}
                        </tr>
                    ))}
                </tbody>
            </table>
        </div>
    );
}

interface FilterDraft {
    keyword: string;
    payCode?: string;
    payStatus?: number;
    shippingStatus?: number;
    address: string;
    email: string;
    mobile: string;
    logisticsId?: number;
    mark: number;
    addTime: [Dayjs, Dayjs] | null;
}

const emptyDraft = (): FilterDraft => ({
    keyword: '',
    address: '',
    email: '',
    mobile: '',
    mark: -1,
    addTime: null,
});

type SortField = 'addTime' | 'totalAmount';

export default function OrderPage() {
    const {message, modal} = App.useApp();
    const access = useAccess();
    const can = useCallback((permission: string) => Boolean(access.hasPermission(permission)), [access]);
    const location = useLocation();
    /** 会员列表「查看订单」跳转带入，对齐原版 order/order/List 的 act=user&id=xxx */
    const userIdFilter = useMemo(() => {
        const raw = new URLSearchParams(location.search).get('userId');
        const n = raw ? Number(raw) : 0;
        return Number.isFinite(n) && n > 0 ? n : undefined;
    }, [location.search]);

    const [rows, setRows] = useState<OrderRecord[]>([]);
    const [total, setTotal] = useState(0);
    const [loading, setLoading] = useState(false);
    const [status, setStatus] = useState(-1);
    const [draft, setDraft] = useState<FilterDraft>(emptyDraft);
    const [applied, setApplied] = useState<FilterDraft>(emptyDraft);
    const [pagination, setPagination] = useState({current: 1, pageSize: 15});
    const [sorter, setSorter] = useState<{field: SortField; order: 'asc' | 'desc'}>({field: 'addTime', order: 'desc'});
    const [selectedIds, setSelectedIds] = useState<number[]>([]);
    const [version, setVersion] = useState(0);

    const [detailOpen, setDetailOpen] = useState(false);
    const [detail, setDetail] = useState<OrderDetail | null>();
    const [modalAction, setModalAction] = useState<OrderAction | null>(null);
    const [logistics, setLogistics] = useState<LogisticsCompanyRecord[]>([]);

    const reload = useCallback(() => setVersion((v) => v + 1), []);

    useEffect(() => {
        void getAllLogistics().then(setLogistics).catch(() => undefined);
    }, []);

    useEffect(() => {
        let alive = true;
        setLoading(true);
        const params: Record<string, unknown> = {
            page: pagination.current,
            size: pagination.pageSize,
            sortField: sorter.field,
            sortOrder: sorter.order,
        };
        if (userIdFilter) params.userId = userIdFilter;
        if (status !== -1) params.orderStatus = status;
        if (applied.keyword.trim()) params.keyword = applied.keyword.trim();
        if (applied.payCode) params.payCode = applied.payCode;
        if (applied.payStatus != null) params.payStatus = applied.payStatus;
        if (applied.shippingStatus != null) params.shippingStatus = applied.shippingStatus;
        if (applied.address.trim()) params.address = applied.address.trim();
        if (applied.email.trim()) params.email = applied.email.trim();
        if (applied.mobile.trim()) params.mobile = applied.mobile.trim();
        if (applied.logisticsId != null) params.logisticsId = applied.logisticsId;
        if (applied.mark > 0) params.mark = applied.mark;
        if (applied.addTime) {
            params.addStartTime = applied.addTime[0].startOf('day').unix();
            params.addEndTime = applied.addTime[1].endOf('day').unix();
        }
        listOrders(params)
            .then((res) => {
                if (!alive) return;
                setRows(res.rows);
                setTotal(res.total);
                setSelectedIds([]);
            })
            .catch(() => {
                if (!alive) return;
                setRows([]);
                setTotal(0);
            })
            .finally(() => {
                if (alive) setLoading(false);
            });
        return () => {
            alive = false;
        };
    }, [status, applied, pagination, sorter, version, userIdFilter]);

    const pageIds = useMemo(
        () => rows.map((row) => row.orderId).filter((id): id is number => id != null),
        [rows],
    );
    const allChecked = pageIds.length > 0 && pageIds.every((id) => selectedIds.includes(id));
    const indeterminate = !allChecked && pageIds.some((id) => selectedIds.includes(id));

    const applyFilters = (next: FilterDraft) => {
        setDraft(next);
        setApplied(next);
        setPagination((prev) => (prev.current === 1 ? prev : {...prev, current: 1}));
        setSelectedIds([]);
    };

    const resetFilters = () => {
        const next = emptyDraft();
        setDraft(next);
        setApplied(next);
        setStatus(-1);
        setSorter({field: 'addTime', order: 'desc'});
        setPagination((prev) => ({...prev, current: 1}));
        setSelectedIds([]);
        setVersion((v) => v + 1);
    };

    const changeStatus = (next: number) => {
        if (next === status) return;
        setStatus(next);
        setPagination((prev) => ({...prev, current: 1}));
        setSelectedIds([]);
    };

    const toggleSort = (field: SortField) => {
        setSorter((prev) => ({
            field,
            order: prev.field === field && prev.order === 'desc' ? 'asc' : 'desc',
        }));
        setPagination((prev) => ({...prev, current: 1}));
    };

    const toggleAll = (checked: boolean) => setSelectedIds(checked ? pageIds : []);
    const toggleOne = (orderId: number, checked: boolean) => {
        setSelectedIds((prev) => (checked ? (prev.includes(orderId) ? prev : [...prev, orderId]) : prev.filter((id) => id !== orderId)));
    };

    const refreshDetail = useCallback(async (orderId?: number) => {
        if (!orderId) return;
        try {
            const data = await getOrderDetail(orderId);
            setDetail(data);
        } catch {
            /* 错误已由请求拦截器提示 */
        }
    }, []);

    const openDetail = async (record: OrderRecord) => {
        if (!record.orderId) return;
        try {
            const data = await getOrderDetail(record.orderId);
            setDetail(data);
            setDetailOpen(true);
        } catch {
            /* 错误已由请求拦截器提示 */
        }
    };

    const confirmAction = (
        record: OrderRecord,
        title: string,
        content: string,
        fn: () => Promise<unknown>,
        danger = false,
    ) => {
        const orderId = record.orderId!;
        modal.confirm({
            title,
            content,
            okButtonProps: danger ? {danger: true} : undefined,
            onOk: async () => {
                await fn();
                message.success('操作成功');
                reload();
                if (detailOpen && detail?.order.orderId === orderId) await refreshDetail(orderId);
            },
        });
    };

    const handleMore = (key: string, record: OrderRecord) => {
        const orderId = record.orderId!;
        const sn = record.orderSn || `#${orderId}`;
        switch (key) {
            case 'receipt':
                confirmAction(record, `确认订单「${sn}」已收货？`, '确认后发货状态变为已收货，订单状态变为已完成。',
                    () => confirmOrderReceipt(orderId));
                break;
            case 'money':
            case 'consignee':
            case 'shipping':
            case 'note':
            case 'log':
                setModalAction({type: key, record});
                break;
            case 'setPaid':
                confirmAction(record, `将订单「${sn}」设为已支付？`, '将直接标记为已支付并计入已付金额，请确认已线下核实收款。',
                    () => setOrderPaid(orderId));
                break;
            case 'setConfirm':
                confirmAction(record, `将订单「${sn}」设为已确认？`, '订单状态将变为待发货。', () => setOrderConfirm(orderId));
                break;
            case 'split':
                confirmAction(record, `按店铺拆分订单「${sn}」？`, '仅包含多个店铺商品的订单可拆单，拆单后生成子订单且不可撤销。',
                    () => splitStoreOrder(orderId));
                break;
            case 'cancel':
                confirmAction(record, `确认取消订单「${sn}」？`, '取消后订单状态变为已取消；已支付订单会回退商品库存。',
                    () => cancelOrder(orderId), true);
                break;
            case 'del':
                confirmAction(record, `确认删除订单「${sn}」？`, '删除后订单不再在列表中展示（软删除）。',
                    () => deleteOrder(orderId), true);
                break;
            default:
                break;
        }
    };

    const handleActionSuccess = async (tip: string) => {
        message.success(tip);
        setModalAction(null);
        reload();
        if (detailOpen && detail?.order.orderId) {
            await refreshDetail(detail.order.orderId);
        }
    };

    const buildMoreItems = (record: OrderRecord, canDeleteInline: boolean): NonNullable<MenuProps['items']> => {
        if (record.isDel === 1) return [];
        const items: NonNullable<MenuProps['items']> = [];
        if (can('shop:order:edit')) {
            items.push(
                {key: 'money', label: '修改金额'},
                {key: 'consignee', label: '修改收货人'},
                {key: 'shipping', label: '修改配送'},
                {key: 'note', label: '商家备注'},
            );
            if ((record.orderStatus === 0 || record.orderStatus === 1)
                && (record.payStatus === 0 || record.payStatus === 1)) {
                items.push({key: 'setPaid', label: '设为已支付'});
            }
            if (record.orderStatus === 0) items.push({key: 'setConfirm', label: '设为已确认'});
            if (record.isStoreSplited !== 1) items.push({key: 'split', label: '按店铺拆单'});
        }
        if (can('shop:order:query')) items.push({key: 'log', label: '添加日志'});
        if (can('shop:order:remove') && !canDeleteInline) {
            if (items.length) items.push({type: 'divider'});
            items.push({key: 'del', danger: true, label: '删除订单'});
        }
        return items;
    };

    const markMenuItems: NonNullable<MenuProps['items']> = [
        ...ORDER_MARK_OPTIONS.map((opt) => ({
            key: String(opt.value),
            label: (
                <span className="order-mark-option">
                    <StarFilled style={{color: ORDER_MARK_COLORS[opt.value as number] || '#ff5050'}}/>
                    {opt.label}
                </span>
            ),
        })),
        {type: 'divider' as const},
        {key: '0', label: '清除标记'},
    ];

    const applyMark = async (ids: number[], key: string) => {
        if (!ids.length) return;
        const mark = Number(key);
        try {
            await setOrderMark(ids, mark);
            message.success(mark === 0 ? '已清除订单标记' : '订单标记已更新');
            reload();
        } catch {
            /* 错误已由请求拦截器提示 */
        }
    };

    const logisticsOptions = logistics
        .filter((item) => item.logisticsId != null)
        .map((item) => ({
            label: item.logisticsName || `物流公司 ${item.logisticsId}`,
            value: item.logisticsId as number,
        }));

    const markFilterOptions = [
        {label: '全部订单', value: -1},
        ...ORDER_MARK_OPTIONS.map((opt) => ({
            label: (
                <span className="order-mark-option">
                    <StarFilled style={{color: ORDER_MARK_COLORS[opt.value as number] || '#ff5050'}}/>
                    {opt.label}
                </span>
            ),
            value: opt.value as number,
        })),
    ];

    const renderOrder = (record: OrderRecord) => {
        const orderId = record.orderId!;
        const sn = record.orderSn || `#${orderId}`;
        const isDeleted = record.isDel === 1;
        const canDeliver = can('shop:order:deliver') && !isDeleted
            && record.orderStatus === 1 && (record.shippingStatus ?? 0) === 0
            && record.payStatus !== 3 && record.payStatus !== 4;
        const canReceipt = can('shop:order:receipt') && !isDeleted
            && record.orderStatus === 2 && record.shippingStatus === 1;
        const canCancel = can('shop:order:edit') && !isDeleted
            && (record.orderStatus === 0 || record.orderStatus === 1)
            && record.payStatus !== 3 && record.payStatus !== 4;
        const canDelete = can('shop:order:remove') && !isDeleted
            && (record.orderStatus === 3 || record.orderStatus === 4);

        const inlineActions = (
            <>
                {canCancel ? (
                    <Button
                        size="small"
                        type="text"
                        className="order-action-btn"
                        onClick={() => confirmAction(record, `确认取消订单「${sn}」？`,
                            '取消后订单状态变为已取消；已支付订单会回退商品库存。',
                            () => cancelOrder(orderId), true)}
                    >
                        取消订单
                    </Button>
                ) : null}
                {canDelete ? (
                    <Button
                        size="small"
                        type="text"
                        className="order-action-btn"
                        onClick={() => confirmAction(record, `确认删除订单「${sn}」？`,
                            '删除后订单不再在列表中展示（软删除）。',
                            () => deleteOrder(orderId), true)}
                    >
                        删除订单
                    </Button>
                ) : null}
                {canDeliver ? (
                    <Button
                        size="small"
                        type="text"
                        className="order-action-btn is-danger"
                        onClick={() => setModalAction({type: 'deliver', record})}
                    >
                        去发货
                    </Button>
                ) : null}
                {canReceipt ? (
                    <Button
                        size="small"
                        type="text"
                        className="order-action-btn is-danger"
                        onClick={() => confirmAction(record, `确认订单「${sn}」已收货？`,
                            '确认后发货状态变为已收货，订单状态变为已完成。',
                            () => confirmOrderReceipt(orderId))}
                    >
                        确认收货
                    </Button>
                ) : null}
            </>
        );

        return (
            <OrderGroup
                key={orderId}
                record={record}
                checked={selectedIds.includes(orderId)}
                onCheck={(checked) => toggleOne(orderId, checked)}
                onDetail={() => void openDetail(record)}
                markMenuItems={markMenuItems}
                onMark={(key) => void applyMark([orderId], key)}
                inlineActions={inlineActions}
                moreItems={buildMoreItems(record, canDelete)}
                onMore={(key) => handleMore(key, record)}
            />
        );
    };

    const renderSortIcons = (field: SortField) => {
        const active = sorter.field === field;
        return (
            <span className="order-sort-icons">
                <CaretUpOutlined className={active && sorter.order === 'asc' ? 'is-on' : ''}/>
                <CaretDownOutlined className={active && sorter.order === 'desc' ? 'is-on' : ''}/>
            </span>
        );
    };

    return (
        <ShopPage
            title="订单管理"
            description="统一查看订单状态、金额与配送进度，处理发货、改价与售后关联操作"
            icon={<ProfileOutlined/>}
        >
            <div className="shop-order-list">
                {userIdFilter && (
                    <div style={{display: 'flex', alignItems: 'center', gap: 8, padding: '8px 12px', marginBottom: 10,
                        background: 'var(--ant-color-info-bg, #e6f4ff)', borderRadius: 6}}>
                        <span>当前仅显示会员 ID <strong>{userIdFilter}</strong> 的订单</span>
                        <Button type="link" size="small" onClick={() => history.push('/shop/trade/order')}>查看全部订单</Button>
                    </div>
                )}
                <div className="order-tabs" role="tablist">
                    {ORDER_STATUS_TABS.map((tab) => (
                        <div
                            key={tab.value}
                            role="tab"
                            aria-selected={status === tab.value}
                            className={`order-tab${status === tab.value ? ' is-active' : ''}`}
                            onClick={() => changeStatus(Number(tab.value))}
                        >
                            {tab.label}
                        </div>
                    ))}
                </div>

                <div className="order-filter-card">
                    <div className="order-filter-row">
                        <div className="order-filter-item is-keyword">
                            <label>订单信息</label>
                            <div className="order-filter-control">
                                <Input
                                    value={draft.keyword}
                                    allowClear
                                    placeholder="订单号/收货人姓名"
                                    onChange={(e) => {
                                        const value = e.target.value;
                                        setDraft((d) => ({...d, keyword: value}));
                                        if (!value) applyFilters({...draft, keyword: value});
                                    }}
                                    onPressEnter={() => applyFilters(draft)}
                                    suffix={(
                                        <SearchOutlined
                                            className="order-search-trigger"
                                            onClick={() => applyFilters(draft)}
                                        />
                                    )}
                                />
                            </div>
                        </div>
                        <div className="order-filter-item">
                            <label>支付方式</label>
                            <div className="order-filter-control">
                                <Select
                                    value={draft.payCode}
                                    allowClear
                                    placeholder="全部"
                                    options={PAY_CODE_OPTIONS}
                                    onChange={(value) => applyFilters({...draft, payCode: value})}
                                />
                            </div>
                        </div>
                        <div className="order-filter-item">
                            <label>支付状态</label>
                            <div className="order-filter-control">
                                <Select
                                    value={draft.payStatus}
                                    allowClear
                                    placeholder="全部"
                                    options={PAY_STATUS_OPTIONS}
                                    onChange={(value) => applyFilters({...draft, payStatus: value})}
                                />
                            </div>
                        </div>
                        <div className="order-filter-item">
                            <label>发货状态</label>
                            <div className="order-filter-control">
                                <Select
                                    value={draft.shippingStatus}
                                    allowClear
                                    placeholder="全部"
                                    options={SHIPPING_STATUS_OPTIONS}
                                    onChange={(value) => applyFilters({...draft, shippingStatus: value})}
                                />
                            </div>
                        </div>
                        <div className="order-filter-item">
                            <label>详细地址</label>
                            <div className="order-filter-control">
                                <Input
                                    value={draft.address}
                                    allowClear
                                    onChange={(e) => {
                                        const value = e.target.value;
                                        setDraft((d) => ({...d, address: value}));
                                        if (!value) applyFilters({...draft, address: value});
                                    }}
                                    onPressEnter={() => applyFilters(draft)}
                                />
                            </div>
                        </div>
                        <div className="order-filter-item">
                            <label>Email</label>
                            <div className="order-filter-control">
                                <Input
                                    value={draft.email}
                                    allowClear
                                    onChange={(e) => {
                                        const value = e.target.value;
                                        setDraft((d) => ({...d, email: value}));
                                        if (!value) applyFilters({...draft, email: value});
                                    }}
                                    onPressEnter={() => applyFilters(draft)}
                                />
                            </div>
                        </div>
                        <div className="order-filter-item">
                            <label>手机号</label>
                            <div className="order-filter-control">
                                <Input
                                    value={draft.mobile}
                                    allowClear
                                    onChange={(e) => {
                                        const value = e.target.value;
                                        setDraft((d) => ({...d, mobile: value}));
                                        if (!value) applyFilters({...draft, mobile: value});
                                    }}
                                    onPressEnter={() => applyFilters(draft)}
                                />
                            </div>
                        </div>
                        <div className="order-filter-item">
                            <label>配送物流</label>
                            <div className="order-filter-control">
                                <Select
                                    value={draft.logisticsId}
                                    allowClear
                                    showSearch
                                    optionFilterProp="label"
                                    placeholder="全部"
                                    options={logisticsOptions}
                                    onChange={(value) => applyFilters({...draft, logisticsId: value})}
                                />
                            </div>
                        </div>
                        <div className="order-filter-item">
                            <label>订单标记</label>
                            <div className="order-filter-control">
                                <Select
                                    value={draft.mark}
                                    options={markFilterOptions}
                                    onChange={(value) => applyFilters({...draft, mark: value ?? -1})}
                                />
                            </div>
                        </div>
                        <div className="order-filter-item is-date">
                            <label>下单时间</label>
                            <div className="order-filter-control">
                                <DatePicker.RangePicker
                                    value={draft.addTime}
                                    allowClear
                                    format="YYYY-MM-DD"
                                    placeholder={['开始日期', '结束日期']}
                                    onChange={(dates) => {
                                        const range = dates && dates[0] && dates[1]
                                            ? ([dates[0], dates[1]] as [Dayjs, Dayjs])
                                            : null;
                                        applyFilters({...draft, addTime: range});
                                    }}
                                />
                            </div>
                        </div>
                        <div className="order-filter-actions">
                            <Button type="primary" ghost icon={<SearchOutlined/>} onClick={() => applyFilters(draft)}>
                                搜索
                            </Button>
                            <Button onClick={resetFilters}>重置</Button>
                        </div>
                    </div>
                </div>

                <div className="order-toolbar">
                    <Dropdown
                        disabled={selectedIds.length === 0}
                        menu={{items: markMenuItems, onClick: ({key}) => void applyMark(selectedIds, key)}}
                    >
                        <Button disabled={selectedIds.length === 0}>标记</Button>
                    </Dropdown>
                    {selectedIds.length > 0 ? (
                        <span className="order-toolbar-selected">
                            已选择：<b>{selectedIds.length}</b> 项
                        </span>
                    ) : null}
                </div>

                <Spin spinning={loading}>
                    <div className="order-table-scroll">
                        <div className="order-table-inner">
                            <div className="order-head-card">
                                <table className="order-table order-table--head">
                                    {TABLE_COLGROUP}
                                    <thead>
                                        <tr>
                                            <th>
                                                <div className="order-head-th">
                                                    <Checkbox
                                                        checked={allChecked}
                                                        indeterminate={indeterminate}
                                                        onChange={(e) => toggleAll(e.target.checked)}
                                                    />
                                                    <button
                                                        type="button"
                                                        className="order-sort-btn"
                                                        onClick={() => toggleSort('addTime')}
                                                    >
                                                        <span>
                                                            订单信息<span className="order-sort-hint">(下单时间排序)</span>
                                                        </span>
                                                        {renderSortIcons('addTime')}
                                                    </button>
                                                </div>
                                            </th>
                                            <th className="order-th-right">
                                                <button
                                                    type="button"
                                                    className="order-sort-btn"
                                                    onClick={() => toggleSort('totalAmount')}
                                                >
                                                    <span>订单金额</span>
                                                    {renderSortIcons('totalAmount')}
                                                </button>
                                            </th>
                                            <th>会员名称</th>
                                            <th>收货人信息</th>
                                            <th>物流/支付信息</th>
                                            <th>订单状态</th>
                                            <th className="order-th-right">操作</th>
                                        </tr>
                                    </thead>
                                </table>
                            </div>
                            {rows.map(renderOrder)}
                            {!loading && rows.length === 0 ? (
                                <div className="order-empty">
                                    <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无数据"/>
                                </div>
                            ) : null}
                        </div>
                    </div>
                </Spin>

                <div className="order-pagination">
                    <Pagination
                        current={pagination.current}
                        pageSize={pagination.pageSize}
                        total={total}
                        showSizeChanger
                        pageSizeOptions={[10, 15, 20, 50]}
                        showTotal={(count) => `共 ${count} 条`}
                        onChange={(page, pageSize) => setPagination({current: page, pageSize})}
                    />
                </div>

                <OrderDetailDrawer open={detailOpen} detail={detail} onClose={() => setDetailOpen(false)}/>
                <OrderActionModal
                    action={modalAction}
                    logistics={logistics}
                    onClose={() => setModalAction(null)}
                    onSuccess={(tip) => void handleActionSuccess(tip)}
                />
            </div>
        </ShopPage>
    );
}
