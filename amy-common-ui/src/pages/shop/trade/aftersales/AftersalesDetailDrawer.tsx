import {Drawer, Empty, Image, Table, Tag, theme as antdTheme, Timeline, Typography} from 'antd';
import type {ColumnsType} from 'antd/es/table';
import {useMemo} from 'react';
import {formatUnixTime} from '@/services/shop/common';
import type {AftersalesDetail, AftersalesItemRecord, AftersalesLogRecord, OrderItemRecord} from '@/services/shop/aftersales';
import {DetailInfoGrid, DetailSection} from '../../detailKit';
import {
    optionText,
    ORDER_STATUS_COLOR,
    ORDER_STATUS_OPTIONS,
    PAY_STATUS_COLOR,
    PAY_STATUS_OPTIONS
} from '../order/constants';

interface AftersalesDetailDrawerProps {
    open: boolean;
    detail?: AftersalesDetail | null;
    applyTypes: Record<string, string>;
    statuses: Record<string, string>;
    onClose: () => void;
}

const money = (value?: number | null) => (value == null ? '-' : `¥${Number(value).toFixed(2)}`);

const statusColor = (status?: number) => {
    switch (status) {
        case 1:
            return 'warning';
        case 2:
            return 'processing';
        case 3:
            return 'error';
        case 4:
            return 'orange';
        case 5:
            return 'blue';
        case 6:
            return 'success';
        default:
            return 'default';
    }
};

/** 售后凭证：pics 存 JSON 字符串数组（也兼容单个 URL 或纯文本） */
function parsePics(pics?: string | null): string[] {
    if (!pics) return [];
    const text = pics.trim();
    if (!text) return [];
    if (text.startsWith('[')) {
        try {
            const parsed = JSON.parse(text);
            if (Array.isArray(parsed)) {
                return parsed
                    .filter((item): item is string => typeof item === 'string' && !!item.trim())
                    .map((item) => item.trim());
            }
        } catch {
            // 非合法 JSON，按纯文本处理
        }
    }
    return /^(https?:)?\/\//.test(text) || text.startsWith('/') ? [text] : [];
}

/** 订单项 SKU：sku_data 为 [{sku_value:"米白色;M", sku_name:"颜色;尺码"}] */
function formatSku(skuData?: string): string {
    if (!skuData) return '';
    try {
        const parsed = JSON.parse(skuData);
        if (!Array.isArray(parsed) || !parsed.length) return '';
        const {sku_name: skuName, sku_value: skuValue} = parsed[0] as {sku_name?: string; sku_value?: string};
        const names = String(skuName || '').split(';');
        const values = String(skuValue || '').split(';');
        return values
            .map((value, index) => (names[index] ? `${names[index]}：${value}` : value))
            .filter(Boolean)
            .join(' / ');
    } catch {
        return '';
    }
}

export function AftersalesDetailDrawer({open, detail, applyTypes, statuses, onClose}: AftersalesDetailDrawerProps) {
    const {token} = antdTheme.useToken();
    const aftersale = detail?.aftersale;
    const order = detail?.order;
    const statusText = aftersale?.status != null ? (statuses[String(aftersale.status)] || String(aftersale.status)) : '-';
    const typeText = aftersale?.aftersaleType != null
        ? (applyTypes[String(aftersale.aftersaleType)] || String(aftersale.aftersaleType))
        : '-';
    const pics = useMemo(() => parsePics(aftersale?.pics), [aftersale?.pics]);
    const orderItemMap = useMemo(() => {
        const map = new Map<number, OrderItemRecord>();
        (detail?.orderItems || []).forEach((item) => {
            if (item.itemId != null) map.set(item.itemId, item);
        });
        return map;
    }, [detail?.orderItems]);

    const itemColumns: ColumnsType<AftersalesItemRecord> = [
        {
            title: '商品信息',
            dataIndex: 'orderItemId',
            render: (_, row) => {
                const orderItem = row.orderItemId != null ? orderItemMap.get(row.orderItemId) : undefined;
                if (!orderItem) {
                    return <span style={{color: '#98a2b3'}}>订单项 #{row.orderItemId ?? '-'}</span>;
                }
                const skuText = formatSku(orderItem.skuData);
                return (
                    <div style={{display: 'flex', alignItems: 'center', gap: 10, minWidth: 0}}>
                        {orderItem.picThumb ? (
                            <Image
                                src={orderItem.picThumb}
                                width={44}
                                height={44}
                                preview={false}
                                style={{objectFit: 'cover', borderRadius: 6, flex: 'none', border: '1px solid #eef1f5'}}
                            />
                        ) : (
                            <div style={{
                                width: 44,
                                height: 44,
                                flex: 'none',
                                borderRadius: 6,
                                background: '#f3f5f8',
                                border: '1px dashed #d9dfe8',
                            }}/>
                        )}
                        <div style={{minWidth: 0}}>
                            <div
                                title={orderItem.productName}
                                style={{
                                    color: '#1f2329',
                                    fontWeight: 500,
                                    overflow: 'hidden',
                                    textOverflow: 'ellipsis',
                                    whiteSpace: 'nowrap',
                                }}
                            >
                                {orderItem.productName || '-'}
                            </div>
                            <div style={{fontSize: 12, color: '#8c95a3', marginTop: 2, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap'}}>
                                {[orderItem.productSn ? `货号：${orderItem.productSn}` : '', skuText]
                                    .filter(Boolean)
                                    .join(' · ') || `订单项 #${orderItem.itemId ?? '-'}`}
                            </div>
                        </div>
                    </div>
                );
            },
        },
        {
            title: '商品价格',
            width: 100,
            align: 'center',
            render: (_, row) => {
                const orderItem = row.orderItemId != null ? orderItemMap.get(row.orderItemId) : undefined;
                return orderItem ? money(orderItem.price) : '-';
            },
        },
        {
            title: '购买数量',
            width: 90,
            align: 'center',
            render: (_, row) => {
                const orderItem = row.orderItemId != null ? orderItemMap.get(row.orderItemId) : undefined;
                return orderItem?.quantity ?? '-';
            },
        },
        {title: '退货数量', dataIndex: 'number', width: 90, align: 'center'},
    ];

    return (
        <Drawer
            title={(
                <div style={{display: 'flex', alignItems: 'baseline', gap: 10, lineHeight: 1.3}}>
                    <span style={{fontSize: 16, fontWeight: 600, color: '#1f2329'}}>售后详情</span>
                    <span style={{fontSize: 12, fontWeight: 400, color: '#8c95a3'}}>
                        {aftersale?.aftersalesSn
                            ? `${aftersale.aftersalesSn} · ${formatUnixTime(aftersale.addTime)}`
                            : '查看售后申请信息'}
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
            {!aftersale ? (
                <div style={{padding: 40}}><Empty description="暂无售后详情"/></div>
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
                                {aftersale.aftersalesSn || `售后 #${aftersale.aftersaleId}`}
                            </span>
                            <Tag color={statusColor(aftersale.status)}>{statusText}</Tag>
                            <Tag color="blue">{typeText}</Tag>
                        </div>
                        <div style={{
                            display: 'flex',
                            alignItems: 'baseline',
                            gap: 12,
                            flexWrap: 'wrap',
                            marginBottom: 12,
                        }}>
                            <span style={{fontSize: 24, fontWeight: 600, color: token.colorPrimary, lineHeight: 1}}>
                                {money(aftersale.refundAmount)}
                            </span>
                            <span style={{fontSize: 12, color: '#8c95a3'}}>申请退款金额</span>
                        </div>
                        <div style={{
                            padding: '10px 14px',
                            background: '#f7f9fc',
                            borderRadius: 8,
                            fontSize: 13,
                            lineHeight: 1.7,
                            color: '#4e5969',
                            wordBreak: 'break-all',
                        }}>
                            <span style={{color: '#8c95a3', marginRight: 8}}>售后原因</span>
                            {aftersale.aftersaleReason || '未填写'}
                        </div>
                        <div style={{
                            display: 'grid',
                            gridTemplateColumns: 'repeat(3, minmax(0, 1fr))',
                            gap: 10,
                            marginTop: 12,
                        }}>
                            {[
                                {label: '关联订单', value: order?.orderSn || (aftersale.orderId ? `#${aftersale.orderId}` : '-')},
                                {label: '会员 ID', value: aftersale.userId ?? '-'},
                                {label: '店铺 ID', value: aftersale.shopId ?? '-'},
                            ].map((metric) => (
                                <div key={metric.label} style={{background: '#f7f9fc', borderRadius: 8, padding: '8px 12px'}}>
                                    <div style={{fontSize: 12, color: '#8c95a3', marginBottom: 2}}>{metric.label}</div>
                                    <div style={{fontSize: 15, fontWeight: 600, color: '#1f2329', wordBreak: 'break-all'}}>
                                        {metric.value}
                                    </div>
                                </div>
                            ))}
                        </div>
                    </div>

                    <DetailSection title="申请信息" description="售后资料、凭证与时间节点">
                        <DetailInfoGrid items={[
                            {label: '售后 ID', value: aftersale.aftersaleId},
                            {label: '售后编号', value: aftersale.aftersalesSn || '-'},
                            {label: '申请类型', value: typeText},
                            {
                                label: '处理状态',
                                value: <Tag color={statusColor(aftersale.status)}>{statusText}</Tag>,
                            },
                            {label: '关联订单 ID', value: aftersale.orderId ?? '-'},
                            {label: '会员 ID', value: aftersale.userId ?? '-'},
                            {label: '申请退款金额', value: money(aftersale.refundAmount)},
                            {label: '店铺 ID', value: aftersale.shopId ?? '-'},
                            {label: '售后原因', value: aftersale.aftersaleReason || '-', span: true},
                            {label: '问题描述', value: aftersale.description || '-', span: true},
                            {label: '审核回复', value: aftersale.reply || '-', span: true},
                            {
                                label: '凭证图片',
                                span: true,
                                value: pics.length ? (
                                    <Image.PreviewGroup>
                                        <div style={{display: 'flex', flexWrap: 'wrap', gap: 8}}>
                                            {pics.map((src, index) => (
                                                <Image
                                                    key={`${src}-${index}`}
                                                    src={src}
                                                    width={72}
                                                    height={72}
                                                    style={{
                                                        objectFit: 'cover',
                                                        borderRadius: 6,
                                                        border: '1px solid #eef1f5',
                                                    }}
                                                />
                                            ))}
                                        </div>
                                    </Image.PreviewGroup>
                                ) : '-',
                            },
                            {label: '寄回物流公司', value: aftersale.logisticsName || '-'},
                            {label: '寄回运单号', value: aftersale.trackingNo || '-'},
                            {label: '退货地址 / 联系方式', value: aftersale.returnAddress || '-', span: true},
                            {label: '提交时间', value: formatUnixTime(aftersale.addTime)},
                            {label: '审核时间', value: formatUnixTime(aftersale.auditTime)},
                            {label: '处理时间', value: formatUnixTime(aftersale.dealTime)},
                            {label: '完结时间', value: formatUnixTime(aftersale.finalTime)},
                            {label: '退货提示', value: aftersale.returnGoodsTip || '-', span: true},
                        ]}/>
                    </DetailSection>

                    <DetailSection title="关联订单" description="售后所属订单摘要">
                        {order ? (
                            <DetailInfoGrid items={[
                                {label: '订单号', value: order.orderSn || '-'},
                                {label: '订单 ID', value: order.orderId ?? '-'},
                                {
                                    label: '订单状态',
                                    value: (
                                        <Tag color={ORDER_STATUS_COLOR[order.orderStatus ?? 0] || 'default'}>
                                            {optionText(ORDER_STATUS_OPTIONS, order.orderStatus)}
                                        </Tag>
                                    ),
                                },
                                {
                                    label: '支付状态',
                                    value: (
                                        <Tag color={PAY_STATUS_COLOR[order.payStatus ?? 0] || 'default'}>
                                            {optionText(PAY_STATUS_OPTIONS, order.payStatus)}
                                        </Tag>
                                    ),
                                },
                                {label: '订单金额', value: money(order.totalAmount), span: true},
                            ]}/>
                        ) : (
                            <Typography.Text type="secondary">未找到关联订单</Typography.Text>
                        )}
                    </DetailSection>

                    <DetailSection title="售后商品项" count={detail?.items?.length || 0}>
                        <Table<AftersalesItemRecord>
                            rowKey={(row) => row.aftersalesItemId ?? row.orderItemId ?? 0}
                            size="small"
                            pagination={false}
                            columns={itemColumns}
                            dataSource={detail?.items || []}
                            locale={{emptyText: '暂无售后商品项'}}
                        />
                    </DetailSection>

                    <DetailSection title="处理记录" count={detail?.logs?.length || 0}>
                        {(detail?.logs?.length || 0) > 0 ? (
                            <Timeline
                                items={(detail?.logs || []).map((log: AftersalesLogRecord) => ({
                                    color: token.colorPrimary,
                                    children: (
                                        <div>
                                            <div style={{color: '#1f2329'}}>{log.logInfo || '-'}</div>
                                            <Typography.Text type="secondary" style={{fontSize: 12}}>
                                                {formatUnixTime(log.addTime)}
                                                {log.adminName ? ` · 操作人：${log.adminName}` : ''}
                                                {log.refundMoney ? ` · 退款：${money(log.refundMoney)}` : ''}
                                            </Typography.Text>
                                            {log.refundDesc ? (
                                                <div>
                                                    <Typography.Text type="secondary" style={{fontSize: 12}}>
                                                        说明：{log.refundDesc}
                                                    </Typography.Text>
                                                </div>
                                            ) : null}
                                        </div>
                                    ),
                                }))}
                            />
                        ) : <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无处理记录" style={{margin: '4px 0'}}/>}
                    </DetailSection>
                </div>
            )}
        </Drawer>
    );
}
