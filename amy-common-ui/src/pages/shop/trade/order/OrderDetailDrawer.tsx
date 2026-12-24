import {Drawer, Empty, Table, Tag, theme as antdTheme, Timeline, Typography} from 'antd';
import type {ColumnsType} from 'antd/es/table';
import {formatUnixTime} from '@/services/shop/common';
import type {
    OrderAmountDetailRecord,
    OrderDetail,
    OrderItemRecord,
    OrderLogRecord
} from '@/services/shop/order';
import {DetailInfoGrid, DetailSection} from '../../detailKit';
import {
    optionText,
    ORDER_STATUS_COLOR,
    ORDER_STATUS_OPTIONS,
    PAY_STATUS_COLOR,
    PAY_STATUS_OPTIONS,
    SHIPPING_METHOD_OPTIONS,
    SHIPPING_STATUS_COLOR,
    SHIPPING_STATUS_OPTIONS
} from './constants';

interface OrderDetailDrawerProps {
    open: boolean;
    detail?: OrderDetail | null;
    onClose: () => void;
}

const money = (value?: number | null) => (value == null ? '-' : `¥${Number(value).toFixed(2)}`);

/** sku_data 后端存 JSON（[{sku_id, sku_value, sku_name}]），解析成「米白色 / M」可读文本 */
const formatSkuText = (raw?: string) => {
    if (!raw) return '';
    const text = raw.trim();
    if (!text) return '';
    try {
        const parsed = JSON.parse(text);
        const list = Array.isArray(parsed) ? parsed : [parsed];
        const parts = list
            .map((item) => {
                if (typeof item === 'string') return item;
                if (!item || typeof item !== 'object') return '';
                const value = item.sku_value ?? item.skuValue ?? item.value ?? item.sku_name ?? item.skuName ?? '';
                return String(value).split(/[;；]/).map((s) => s.trim()).filter(Boolean).join(' / ');
            })
            .filter(Boolean);
        return parts.length ? parts.join('，') : text;
    } catch {
        return text;
    }
};

export function OrderDetailDrawer({open, detail, onClose}: OrderDetailDrawerProps) {
    const {token} = antdTheme.useToken();
    const order = detail?.order;

    const itemColumns: ColumnsType<OrderItemRecord> = [
        {
            title: '商品',
            dataIndex: 'productName',
            render: (_, record) => (
                <div style={{display: 'flex', alignItems: 'center', gap: 10}}>
                    {record.picThumb ? (
                        <img
                            src={record.picThumb}
                            width={40}
                            height={40}
                            alt=""
                            style={{objectFit: 'cover', borderRadius: 6, border: '1px solid #eef1f5', flex: 'none'}}
                        />
                    ) : null}
                    <div style={{minWidth: 0}}>
                        <div style={{color: '#1f2329', wordBreak: 'break-all'}}>{record.productName || '-'}</div>
                        <Typography.Text type="secondary" style={{fontSize: 12}}>
                            货号：{record.productSn || '-'}
                            {formatSkuText(record.skuData) ? ` / 规格：${formatSkuText(record.skuData)}` : ''}
                        </Typography.Text>
                    </div>
                </div>
            ),
        },
        {title: '单价', dataIndex: 'price', width: 100, render: (value) => money(value)},
        {title: '数量', dataIndex: 'quantity', width: 70},
        {title: '原价', dataIndex: 'originPrice', width: 100, render: (value) => money(value)},
        {
            title: '小计',
            width: 110,
            render: (_, record) => (
                <span style={{color: token.colorPrimary, fontWeight: 600}}>
                    {money(Number(record.price || 0) * Number(record.quantity || 0))}
                </span>
            ),
        },
    ];

    const amountColumns: ColumnsType<OrderAmountDetailRecord> = [
        {title: '店铺 ID', dataIndex: 'shopId', width: 90, render: (value) => value ?? 0},
        {title: '运费', dataIndex: 'shippingFee', width: 100, render: (value) => money(value)},
        {title: '优惠金额', dataIndex: 'discountAmount', width: 110, render: (value) => money(value)},
        {title: '优惠券金额', dataIndex: 'couponAmount', width: 110, render: (value) => money(value)},
        {title: '限时优惠', dataIndex: 'timeDiscountAmount', width: 110, render: (value) => money(value)},
    ];

    return (
        <Drawer
            title={(
                <div style={{display: 'flex', alignItems: 'baseline', gap: 10, lineHeight: 1.3}}>
                    <span style={{fontSize: 16, fontWeight: 600, color: '#1f2329'}}>订单详情</span>
                    <span style={{fontSize: 12, fontWeight: 400, color: '#8c95a3'}}>
                        {order?.orderSn ? `${order.orderSn} · ${formatUnixTime(order.addTime)}` : '查看订单信息'}
                    </span>
                </div>
            )}
            width={960}
            rootClassName="shop-detail-drawer"
            open={open}
            onClose={onClose}
            destroyOnHidden
            styles={{body: {padding: 0, background: '#f3f5f8'}}}
        >
            {!order ? (
                <div style={{padding: 40}}><Empty description="暂无订单详情"/></div>
            ) : (
                <div style={{padding: '16px 20px 24px'}}>
                    {/* 概览卡片 */}
                    <div style={{
                        background: '#fff',
                        border: '1px solid #e8ecf2',
                        borderRadius: 10,
                        boxShadow: '0 1px 2px rgba(15, 23, 42, 0.04)',
                        padding: 20,
                        marginBottom: 16,
                    }}>
                        <div style={{display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap', marginBottom: 10}}>
                            <span style={{fontSize: 17, fontWeight: 600, color: '#1f2329'}}>
                                {order.orderSn || `订单 #${order.orderId}`}
                            </span>
                            <Tag color={ORDER_STATUS_COLOR[order.orderStatus ?? 0] || 'default'}>
                                {optionText(ORDER_STATUS_OPTIONS, order.orderStatus)}
                            </Tag>
                            <Tag color={PAY_STATUS_COLOR[order.payStatus ?? 0] || 'default'}>
                                {optionText(PAY_STATUS_OPTIONS, order.payStatus)}
                            </Tag>
                            <Tag color={SHIPPING_STATUS_COLOR[order.shippingStatus ?? 0] || 'default'}>
                                {optionText(SHIPPING_STATUS_OPTIONS, order.shippingStatus)}
                            </Tag>
                        </div>
                        <div style={{
                            display: 'flex',
                            alignItems: 'baseline',
                            gap: 12,
                            flexWrap: 'wrap',
                            marginBottom: 12,
                        }}>
                            <span style={{fontSize: 24, fontWeight: 600, color: token.colorPrimary, lineHeight: 1}}>
                                {money(order.totalAmount)}
                            </span>
                            <span style={{fontSize: 12, color: '#8c95a3'}}>
                                订单总额
                            </span>
                        </div>
                        <div style={{fontSize: 13, color: '#4e5969', lineHeight: 1.7, marginBottom: 14}}>
                            <span style={{color: '#8c95a3', marginRight: 8}}>收货信息</span>
                            {order.consignee || '-'}
                            {order.mobile ? ` · ${order.mobile}` : ''}
                            {order.address ? ` · ${order.address}` : ''}
                        </div>
                        <div style={{display: 'grid', gridTemplateColumns: 'repeat(4, minmax(0, 1fr))', gap: 10}}>
                            {[
                                {label: '商品总额', value: money(order.productAmount)},
                                {label: '已付金额', value: money(order.paidAmount)},
                                {label: '待付金额', value: money(order.unpaidAmount)},
                                {label: '运费', value: money(order.shippingFee)},
                            ].map((metric) => (
                                <div key={metric.label} style={{background: '#f7f9fc', borderRadius: 8, padding: '8px 12px'}}>
                                    <div style={{fontSize: 12, color: '#8c95a3', marginBottom: 2}}>{metric.label}</div>
                                    <div style={{fontSize: 15, fontWeight: 600, color: '#1f2329'}}>{metric.value}</div>
                                </div>
                            ))}
                        </div>
                    </div>

                    <DetailSection title="基本信息" description="订单资料、收货与时间">
                        <DetailInfoGrid items={[
                            {label: '订单 ID', value: order.orderId},
                            {label: '会员 ID', value: order.userId ?? '-'},
                            {label: '店铺 ID', value: order.shopId ?? '-'},
                            {label: '发货方式', value: optionText(SHIPPING_METHOD_OPTIONS, order.shippingMethod)},
                            {label: '物流公司', value: order.logisticsName || (order.logisticsId ? `#${order.logisticsId}` : '-')},
                            {label: '物流单号', value: order.trackingNo || '-'},
                            {label: '收货人', value: order.consignee || '-'},
                            {label: '联系电话', value: order.mobile || '-'},
                            {label: '收货地址', value: order.address || '-', span: true},
                            {label: '下单时间', value: formatUnixTime(order.addTime)},
                            {label: '支付时间', value: formatUnixTime(order.payTime)},
                            {label: '发货时间', value: formatUnixTime(order.shippingTime)},
                            {label: '收货时间', value: formatUnixTime(order.receivedTime)},
                            {label: '是否拆单', value: order.isStoreSplited === 1 ? '已按店铺拆单' : '未拆单'},
                            {label: '订单来源', value: order.orderSource || '-'},
                            {label: '买家备注', value: order.buyerNote || '-'},
                            {label: '商家备注', value: order.adminNote || '-', span: true},
                        ]}/>
                    </DetailSection>

                    <DetailSection title="金额构成" description="优惠、抵扣与应付汇总">
                        <DetailInfoGrid items={[
                            {label: '商品总额', value: money(order.productAmount)},
                            {label: '订单总额', value: money(order.totalAmount)},
                            {label: '已付金额', value: money(order.paidAmount)},
                            {label: '待付金额', value: money(order.unpaidAmount)},
                            {label: '运费', value: money(order.shippingFee)},
                            {label: '优惠金额', value: money(order.discountAmount)},
                            {label: '优惠券抵扣', value: money(order.couponAmount)},
                            {label: '积分抵扣', value: money(order.pointsAmount)},
                            {label: '发票费', value: money(order.invoiceFee)},
                            {label: '服务费', value: money(order.serviceFee)},
                        ]}/>
                    </DetailSection>

                    <DetailSection title="商品明细" count={detail?.items?.length || 0}>
                        <Table<OrderItemRecord>
                            rowKey={(row) => row.itemId ?? Math.random()}
                            size="small"
                            pagination={false}
                            columns={itemColumns}
                            dataSource={detail?.items || []}
                            locale={{emptyText: '暂无商品明细'}}
                        />
                    </DetailSection>

                    <DetailSection title="金额明细" description="按店铺拆分" count={detail?.amountDetail?.length || 0}>
                        <Table<OrderAmountDetailRecord>
                            rowKey={(row) => row.orderDiscountDetailId ?? Math.random()}
                            size="small"
                            pagination={false}
                            columns={amountColumns}
                            dataSource={detail?.amountDetail || []}
                            locale={{emptyText: '暂无金额明细'}}
                        />
                    </DetailSection>

                    <DetailSection title="订单日志" count={detail?.logs?.length || 0}>
                        {(detail?.logs?.length || 0) > 0 ? (
                            <Timeline
                                items={(detail?.logs || []).map((log: OrderLogRecord) => ({
                                    color: token.colorPrimary,
                                    children: (
                                        <div>
                                            <div style={{color: '#1f2329'}}>{log.description || '-'}</div>
                                            <Typography.Text type="secondary" style={{fontSize: 12}}>
                                                {formatUnixTime(log.logTime)}
                                                {log.adminId ? ` · 管理员 #${log.adminId}` : ''}
                                            </Typography.Text>
                                        </div>
                                    ),
                                }))}
                            />
                        ) : <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无订单日志" style={{margin: '4px 0'}}/>}
                    </DetailSection>
                </div>
            )}
        </Drawer>
    );
}
