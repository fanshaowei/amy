import {DownOutlined, SearchOutlined, ToolOutlined} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {ModalForm, ProFormDigit, ProFormRadio, ProFormText, ProFormTextArea} from '@ant-design/pro-components';
import {useAccess} from '@umijs/max';
import {App, Button, Dropdown, Empty, Input, Pagination, Select, Spin} from 'antd';
import type {MenuProps} from 'antd';
import {useCallback, useEffect, useState} from 'react';
import {formatUnixTime} from '@/services/shop/common';
import {resolveFileSrc} from '@/utils/fileUrl';
import {
    auditAftersale,
    completeAftersale,
    getAftersaleApplyTypes,
    getAftersaleDetail,
    getReturnGoodsStatuses,
    listAftersales,
    receiveAftersale,
    recordAftersale
} from '@/services/shop/aftersales';
import type {AftersalesDetail, AftersalesListItem, AftersalesRecord} from '@/services/shop/aftersales';
import {AftersalesDetailDrawer} from './AftersalesDetailDrawer';
import './aftersales.less';

const DEFAULT_APPLY_TYPES: Record<string, string> = {
    '1': '退货退款',
    '2': '换货',
    '3': '维修',
    '4': '其它',
    '5': '仅退款',
};

const DEFAULT_STATUSES: Record<string, string> = {
    '1': '审核中',
    '2': '审核通过',
    '3': '审核拒绝',
    '4': '待寄回',
    '5': '已寄回',
    '6': '已完成',
    '7': '已取消',
};

/** 原版状态配色：审核中橙、审核拒绝/已取消灰、已完成绿，其余黑 */
const statusClass = (status?: number) => {
    switch (status) {
        case 1:
            return 'is-orange';
        case 3:
        case 7:
            return 'is-gray';
        case 6:
            return 'is-green';
        default:
            return 'is-black';
    }
};

const money = (value?: number | null) => (value == null ? '-' : `¥${Number(value).toFixed(2)}`);

/** 商品项 SKU：[{sku_name, sku_value}] → 颜色：尺码 */
function parseSkuPairs(skuData?: string): {name: string; value: string}[] {
    if (!skuData) return [];
    try {
        const parsed = JSON.parse(skuData);
        if (!Array.isArray(parsed) || !parsed.length) return [];
        const first = parsed[0] as {sku_name?: string; sku_value?: string};
        const names = String(first.sku_name || '').split(';');
        const values = String(first.sku_value || '').split(';');
        return values.map((value, index) => ({name: names[index] || '', value}))
            .filter((pair) => pair.value);
    } catch {
        return [];
    }
}

function ProductThumb({src}: {src?: string}) {
    const [failed, setFailed] = useState(false);
    if (!src || failed) return <div className="as-product__img as-product__img--empty">无图</div>;
    return <img className="as-product__img" src={src} alt="" onError={() => setFailed(true)}/>;
}

/** 售后商品单元格：对齐原版「商品图 + 名称 + 右侧价格 × 数量（退货数量）」 */
function ProductCell({item}: {item: AftersalesListItem}) {
    const src = resolveFileSrc(item.picThumb);
    const pairs = parseSkuPairs(item.skuData);
    return (
        <div className="as-product">
            <ProductThumb src={src}/>
            <div className="as-product__main">
                <div className="as-product__name" title={item.productName || undefined}>
                    {item.productName || '暂无商品明细'}
                </div>
                {item.productSn ? (
                    <div className="as-product__sku">货号：{item.productSn}</div>
                ) : null}
                {pairs.length > 0 ? (
                    <div className="as-product__sku" title={pairs.map((p) => `${p.name}：${p.value}`).join(' | ')}>
                        {pairs.map((p, i) => (
                            <span key={`${p.name}-${i}`}>
                                {i > 0 ? <em>|</em> : null}
                                {p.name ? `${p.name}：` : ''}{p.value}
                            </span>
                        ))}
                    </div>
                ) : null}
            </div>
            <div className="as-product__price">
                <div>{money(item.price)}</div>
                <div className="as-product__qty">
                    × {item.quantity ?? 0}
                </div>
                <div className="as-product__return">退货数量：{item.number ?? 0}</div>
            </div>
        </div>
    );
}

interface AftersaleCardProps {
    record: AftersalesRecord;
    applyTypes: Record<string, string>;
    statuses: Record<string, string>;
    onDetail: () => void;
    moreItems: NonNullable<MenuProps['items']>;
    onMore: (key: string) => void;
}

const TABLE_COLGROUP = (
    <colgroup>
        <col style={{width: '34%'}}/>
        <col style={{width: '18%'}}/>
        <col style={{width: '14%'}}/>
        <col style={{width: '14%'}}/>
        <col style={{width: '20%'}}/>
    </colgroup>
);

function AftersaleCard({record, applyTypes, statuses, onDetail, moreItems, onMore}: AftersaleCardProps) {
    const items = record.aftersalesItems && record.aftersalesItems.length > 0
        ? record.aftersalesItems : [{} as AftersalesListItem];
    const span = items.length;
    const applyTypeText = record.aftersaleType != null
        ? (applyTypes[String(record.aftersaleType)] || String(record.aftersaleType)) : '-';
    const statusText = record.status != null
        ? (statuses[String(record.status)] || String(record.status)) : '-';
    const orderSn = record.orderSn || `#${record.orderId ?? '-'}`;

    return (
        <div className="as-card">
            <table className="as-table">
                {TABLE_COLGROUP}
                <thead>
                    <tr className="as-row-head">
                        <th colSpan={5}>
                            <div className="as-head-meta">
                                <span>订单编号：{orderSn}</span>
                                <span className="as-head-divider"/>
                                <span>售后编号：{record.aftersalesSn || '-'}</span>
                                <span className="as-head-divider"/>
                                <span>申请时间：{formatUnixTime(record.addTime)}</span>
                                {record.shippingTime ? (
                                    <>
                                        <span className="as-head-divider"/>
                                        <span>发货时间：{formatUnixTime(record.shippingTime)}</span>
                                    </>
                                ) : null}
                                {record.userName ? (
                                    <>
                                        <span className="as-head-divider"/>
                                        <span>申请人：{record.userName}</span>
                                    </>
                                ) : null}
                            </div>
                        </th>
                    </tr>
                    <tr className="as-row-caption">
                        <th>退换货商品</th>
                        <th>售后原因</th>
                        <th>服务类型</th>
                        <th>售后状态</th>
                        <th className="as-th-right">操作</th>
                    </tr>
                </thead>
                <tbody>
                    {items.map((item, index) => (
                        <tr key={item.aftersalesItemId ?? item.orderItemId ?? index}>
                            <td>
                                <ProductCell item={item}/>
                            </td>
                            {index === 0 ? (
                                <>
                                    <td rowSpan={span} className="as-td-reason">
                                        {record.aftersaleReason || '-'}
                                    </td>
                                    <td rowSpan={span}>{applyTypeText}</td>
                                    <td rowSpan={span}>
                                        <span className={`as-status ${statusClass(record.status)}`}>{statusText}</span>
                                    </td>
                                    <td rowSpan={span} className="as-td-actions">
                                        <Button size="small" type="link" onClick={onDetail}>售后详情</Button>
                                        {moreItems.length > 0 ? (
                                            <Dropdown menu={{items: moreItems, onClick: ({key}) => onMore(key)}}>
                                                <Button size="small" type="link" className="as-more-btn">
                                                    处理 <DownOutlined/>
                                                </Button>
                                            </Dropdown>
                                        ) : null}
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
    aftersaleType?: number;
    status?: number;
}

const emptyDraft = (): FilterDraft => ({keyword: ''});

type SortField = 'addTime' | 'orderId';

export default function AftersalesPage() {
    const {message, modal} = App.useApp();
    const access = useAccess();
    const can = useCallback((permission: string) => Boolean(access.hasPermission(permission)), [access]);

    const [applyTypes, setApplyTypes] = useState<Record<string, string>>(DEFAULT_APPLY_TYPES);
    const [statuses, setStatuses] = useState<Record<string, string>>(DEFAULT_STATUSES);
    const [rows, setRows] = useState<AftersalesRecord[]>([]);
    const [total, setTotal] = useState(0);
    const [loading, setLoading] = useState(false);
    const [draft, setDraft] = useState<FilterDraft>(emptyDraft);
    const [applied, setApplied] = useState<FilterDraft>(emptyDraft);
    const [pagination, setPagination] = useState({current: 1, pageSize: 15});
    const [sorter, setSorter] = useState<{field: SortField; order: 'asc' | 'desc'}>({field: 'addTime', order: 'desc'});
    const [version, setVersion] = useState(0);

    const [detailOpen, setDetailOpen] = useState(false);
    const [detail, setDetail] = useState<AftersalesDetail | null>();
    const [auditing, setAuditing] = useState<AftersalesRecord>();
    const [recording, setRecording] = useState<AftersalesRecord>();

    useEffect(() => {
        void getAftersaleApplyTypes()
            .then((data) => { if (data && Object.keys(data).length) setApplyTypes(data); })
            .catch(() => undefined);
        void getReturnGoodsStatuses()
            .then((data) => { if (data && Object.keys(data).length) setStatuses(data); })
            .catch(() => undefined);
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
        if (applied.keyword.trim()) params.keyword = applied.keyword.trim();
        if (applied.aftersaleType != null) params.aftersaleType = applied.aftersaleType;
        if (applied.status != null) params.status = applied.status;
        listAftersales(params)
            .then((res) => {
                if (!alive) return;
                setRows(res.rows);
                setTotal(res.total);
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
    }, [applied, pagination, sorter, version]);

    const applyFilters = (next: FilterDraft) => {
        setDraft(next);
        setApplied(next);
        setPagination((prev) => (prev.current === 1 ? prev : {...prev, current: 1}));
    };

    const resetFilters = () => {
        const next = emptyDraft();
        setDraft(next);
        setApplied(next);
        setSorter({field: 'addTime', order: 'desc'});
        setPagination((prev) => ({...prev, current: 1}));
    };

    const toggleSort = (field: SortField) => {
        setSorter((prev) => prev.field === field
            ? {field, order: prev.order === 'desc' ? 'asc' : 'desc'}
            : {field, order: 'desc'});
        setPagination((prev) => ({...prev, current: 1}));
    };

    const renderSortIcons = (field: SortField) => (
        <span className="as-sort-icons">
            <span className={sorter.field === field && sorter.order === 'asc' ? 'is-active' : ''}>▲</span>
            <span className={sorter.field === field && sorter.order === 'desc' ? 'is-active' : ''}>▼</span>
        </span>
    );

    const openDetail = async (record: AftersalesRecord) => {
        const data = await getAftersaleDetail(record.aftersaleId!);
        setDetail(data);
        setDetailOpen(true);
    };

    const refreshAfterAction = async (tip: string, refreshDetail = false) => {
        message.success(tip);
        setVersion((v) => v + 1);
        if (refreshDetail && detailOpen && detail?.aftersale.aftersaleId) {
            setDetail(await getAftersaleDetail(detail.aftersale.aftersaleId));
        }
    };

    const confirmAction = (title: string, content: string, fn: () => Promise<unknown>) => {
        modal.confirm({
            title,
            content,
            onOk: async () => {
                await fn();
                await refreshAfterAction('操作成功', true);
            },
        });
    };

    const handleMore = (key: string, record: AftersalesRecord) => {
        const id = record.aftersaleId!;
        const sn = record.aftersalesSn || `#${id}`;
        if (key === 'audit') {
            setAuditing(record);
            return;
        }
        if (key === 'receive') {
            confirmAction(`确认售后「${sn}」已收到寄回商品？`, '确认后售后状态变为已完成，可继续跟进退款/换货。',
                () => receiveAftersale(id));
            return;
        }
        if (key === 'record') {
            setRecording(record);
            return;
        }
        if (key === 'complete') {
            confirmAction(`确认完结售后「${sn}」？`, '完结后售后状态变为已完成，不可再流转。', () => completeAftersale(id));
        }
    };

    const buildMoreItems = (record: AftersalesRecord): NonNullable<MenuProps['items']> => {
        const items: NonNullable<MenuProps['items']> = [];
        if (!can('shop:aftersales:edit')) return items;
        const status = record.status ?? 0;
        if (status === 1 || status === 2) {
            items.push({key: 'audit', label: '审核售后'});
        }
        if (status === 5) {
            items.push({key: 'receive', label: '确认收货'});
        }
        items.push({key: 'record', label: '添加处理记录'});
        if (status !== 6 && status !== 7) {
            if (items.length) items.push({type: 'divider'});
            items.push({key: 'complete', label: '完结售后'});
        }
        return items;
    };

    return (
        <ShopPage title="售后管理" description="处理退货退款、换货与维修申请，跟踪审核与退款流程" icon={<ToolOutlined/>}>
            <div className="shop-aftersales-list">
                <div className="as-filter-card">
                    <div className="as-filter-row">
                        <div className="as-filter-item">
                            <label>订单号</label>
                            <div className="as-filter-control">
                                <Input
                                    value={draft.keyword}
                                    allowClear
                                    placeholder="订单号"
                                    onChange={(e) => setDraft((d) => ({...d, keyword: e.target.value}))}
                                    onPressEnter={() => applyFilters(draft)}
                                />
                            </div>
                        </div>
                        <div className="as-filter-item">
                            <label>申请类型</label>
                            <div className="as-filter-control">
                                <Select
                                    value={draft.aftersaleType}
                                    allowClear
                                    placeholder="全部"
                                    options={Object.entries(applyTypes).map(([value, label]) => ({
                                        value: Number(value), label,
                                    }))}
                                    onChange={(value) => applyFilters({...draft, aftersaleType: value})}
                                />
                            </div>
                        </div>
                        <div className="as-filter-item">
                            <label>退换状态</label>
                            <div className="as-filter-control">
                                <Select
                                    value={draft.status}
                                    allowClear
                                    placeholder="全部"
                                    options={Object.entries(statuses).map(([value, label]) => ({
                                        value: Number(value), label,
                                    }))}
                                    onChange={(value) => applyFilters({...draft, status: value})}
                                />
                            </div>
                        </div>
                        <div className="as-filter-actions">
                            <Button type="primary" ghost icon={<SearchOutlined/>} onClick={() => applyFilters(draft)}>
                                搜索
                            </Button>
                            <Button onClick={resetFilters}>重置</Button>
                        </div>
                    </div>
                </div>

                <Spin spinning={loading}>
                    <div className="as-table-scroll">
                        <div className="as-table-inner">
                            <div className="as-head-card">
                                <table className="as-table as-table--head">
                                    {TABLE_COLGROUP}
                                    <thead>
                                        <tr>
                                            <th>
                                                <button type="button" className="as-sort-btn" onClick={() => toggleSort('addTime')}>
                                                    <span>退换货商品<span className="as-sort-hint">（申请时间排序）</span></span>
                                                    {renderSortIcons('addTime')}
                                                </button>
                                            </th>
                                            <th>售后原因</th>
                                            <th>服务类型</th>
                                            <th>售后状态</th>
                                            <th className="as-th-right">操作</th>
                                        </tr>
                                    </thead>
                                </table>
                            </div>
                            {rows.map((record) => {
                                const moreItems = buildMoreItems(record);
                                return (
                                    <AftersaleCard
                                        key={record.aftersaleId}
                                        record={record}
                                        applyTypes={applyTypes}
                                        statuses={statuses}
                                        onDetail={() => void openDetail(record)}
                                        moreItems={moreItems}
                                        onMore={(key) => handleMore(key, record)}
                                    />
                                );
                            })}
                            {!loading && rows.length === 0 ? (
                                <div className="as-empty">
                                    <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无数据"/>
                                </div>
                            ) : null}
                        </div>
                    </div>
                </Spin>

                <div className="as-pagination">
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
            </div>

            <AftersalesDetailDrawer
                open={detailOpen}
                detail={detail}
                applyTypes={applyTypes}
                statuses={statuses}
                onClose={() => setDetailOpen(false)}
            />

            <ModalForm<{ status: number; reply?: string; refundAmount?: number; returnAddress?: string }>
                title={`审核售后「${auditing?.aftersalesSn || auditing?.aftersaleId || ''}」`}
                open={Boolean(auditing)}
                initialValues={{
                    status: 2,
                    reply: auditing?.reply || '',
                    refundAmount: Number(auditing?.refundAmount ?? 0),
                    returnAddress: auditing?.returnAddress || '',
                }}
                modalProps={{destroyOnHidden: true, width: 640, onCancel: () => setAuditing(undefined)}}
                onFinish={async (values) => {
                    if (values.status === 3 && !String(values.reply ?? '').trim()) {
                        message.warning('审核拒绝时请填写拒绝说明');
                        return false;
                    }
                    if (values.status === 4 && !String(values.returnAddress ?? '').trim()) {
                        message.warning('要求寄回时请填写退货地址和联系方式');
                        return false;
                    }
                    await auditAftersale({id: auditing!.aftersaleId!, ...values});
                    setAuditing(undefined);
                    await refreshAfterAction('审核已提交', true);
                    return true;
                }}
            >
                <ProFormRadio.Group name="status" label="审核结果" rules={[{required: true}]} options={[
                    {label: '审核通过', value: 2},
                    {label: '审核拒绝', value: 3},
                    {label: '要求寄回', value: 4},
                ]}/>
                <ProFormTextArea name="reply" label="审核回复" fieldProps={{rows: 3}}
                                 placeholder="将展示给会员，审核拒绝时请说明原因"/>
                <ProFormDigit name="refundAmount" label="退款金额" min={0} fieldProps={{precision: 2}}/>
                <ProFormTextArea name="returnAddress" label="退货地址 / 联系方式" fieldProps={{rows: 2}}
                                 placeholder="审核结果为「要求寄回」时填写退货地址及联系电话"/>
            </ModalForm>

            <ModalForm<{ logInfo: string; adminName?: string; refundMoney?: number; refundDesc?: string }>
                title={`添加处理记录「${recording?.aftersalesSn || recording?.aftersaleId || ''}」`}
                open={Boolean(recording)}
                initialValues={{logInfo: '', adminName: '', refundMoney: 0, refundDesc: ''}}
                modalProps={{destroyOnHidden: true, width: 600, onCancel: () => setRecording(undefined)}}
                onFinish={async (values) => {
                    await recordAftersale({
                        aftersale_id: recording!.aftersaleId!,
                        log_info: values.logInfo,
                        adminName: values.adminName,
                        refundMoney: values.refundMoney,
                        refundDesc: values.refundDesc,
                    });
                    setRecording(undefined);
                    await refreshAfterAction('处理记录已添加', true);
                    return true;
                }}
            >
                <ProFormTextArea name="logInfo" label="处理记录" fieldProps={{rows: 3}}
                                 rules={[{required: true, message: '请输入处理记录'}]}/>
                <ProFormText name="adminName" label="操作人" placeholder="选填，便于追溯"/>
                <ProFormDigit name="refundMoney" label="退款金额" min={0} fieldProps={{precision: 2}}/>
                <ProFormTextArea name="refundDesc" label="退款说明" fieldProps={{rows: 2}}/>
            </ModalForm>
        </ShopPage>
    );
}
