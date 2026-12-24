import {FileExcelOutlined} from '@ant-design/icons';
import {App, Button, Card, DatePicker, Input, Select, Space, Spin, Tag, Typography} from 'antd';
import type {Dayjs} from 'dayjs';
import dayjs from 'dayjs';
import {useEffect, useState} from 'react';
import {ShopPage} from '../../ShopPage';
import {getAllLogistics} from '@/services/shop/shipping';
import type {LogisticsCompanyRecord} from '@/services/shop/shipping';
import {
    downloadOrderExport,
    getExportItemInfo,
    getExportItemList,
    saveExportItem,
} from '@/services/shop/orderExport';
import type {OrderExportItemMap, OrderExportParams} from '@/services/shop/orderExport';
import './orderExport.less';

/** 对齐原版订单导出页筛选下拉文案 */
const ORDER_STATUS_OPTIONS = [
    {label: '待付款', value: 0},
    {label: '待发货', value: 1},
    {label: '已发货', value: 2},
    {label: '已取消', value: 3},
    {label: '无效', value: 4},
    {label: '已完成', value: 5},
];

const PAY_STATUS_OPTIONS = [
    {label: '未付款', value: 0},
    {label: '支付中', value: 1},
    {label: '已付款', value: 2},
    {label: '退货中', value: 3},
    {label: '已退款', value: 4},
];

const SHIPPING_STATUS_OPTIONS = [
    {label: '待发货', value: 0},
    {label: '已发货', value: 1},
    {label: '已收货', value: 2},
    {label: '配送中', value: 3},
    {label: '配送失败', value: 4},
];

export default function OrderExportPage() {
    const {message} = App.useApp();

    const [allItems, setAllItems] = useState<OrderExportItemMap>({});
    const [selectedKeys, setSelectedKeys] = useState<string[]>([]);
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [exporting, setExporting] = useState(false);

    const [keyword, setKeyword] = useState('');
    const [orderStatus, setOrderStatus] = useState<number | undefined>();
    const [payStatus, setPayStatus] = useState<number | undefined>();
    const [shippingStatus, setShippingStatus] = useState<number | undefined>();
    const [address, setAddress] = useState('');
    const [email, setEmail] = useState('');
    const [mobile, setMobile] = useState('');
    const [logisticsId, setLogisticsId] = useState<number | undefined>();
    const [logistics, setLogistics] = useState<LogisticsCompanyRecord[]>([]);
    const [addTime, setAddTime] = useState<[Dayjs, Dayjs] | null>([
        dayjs().subtract(15, 'day'),
        dayjs(),
    ]);

    const loadItems = async () => {
        setLoading(true);
        try {
            const [list, info] = await Promise.all([getExportItemList(), getExportItemInfo()]);
            const itemMap = list || {};
            setAllItems(itemMap);
            const savedKeys = Object.keys(info || {}).filter((key) => key in itemMap);
            setSelectedKeys(savedKeys);
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        void loadItems();
        getAllLogistics()
            .then((records) => setLogistics(records || []))
            .catch(() => setLogistics([]));
    }, []);

    const availableItems = Object.entries(allItems).filter(([key]) => !selectedKeys.includes(key));

    const addTag = (key: string) => {
        setSelectedKeys((prev) => (prev.includes(key) ? prev : [...prev, key]));
    };

    const removeTag = (key: string) => {
        setSelectedKeys((prev) => prev.filter((item) => item !== key));
    };

    const clearTags = () => setSelectedKeys([]);

    const saveTags = async () => {
        if (selectedKeys.length === 0) {
            message.warning('请选择导出项目');
            return;
        }
        setSaving(true);
        try {
            await saveExportItem(selectedKeys.join(','));
            message.success('操作成功');
        } catch (error) {
            const backendNotified = (error as {backendNotified?: boolean})?.backendNotified;
            if (!backendNotified) message.error((error as Error)?.message || '保存失败');
        } finally {
            setSaving(false);
        }
    };

    const handleExport = async () => {
        if (selectedKeys.length === 0) {
            message.warning('请选择导出项目');
            return;
        }
        setExporting(true);
        try {
            const params: OrderExportParams = {
                exportItem: selectedKeys.join(','),
                page: 1,
                size: 99999,
            };
            if (keyword.trim()) params.keyword = keyword.trim();
            if (orderStatus !== undefined) params.orderStatus = orderStatus;
            if (payStatus !== undefined) params.payStatus = payStatus;
            if (shippingStatus !== undefined) params.shippingStatus = shippingStatus;
            if (address.trim()) params.address = address.trim();
            if (email.trim()) params.email = email.trim();
            if (mobile.trim()) params.mobile = mobile.trim();
            if (logisticsId !== undefined) params.logisticsId = logisticsId;
            if (addTime && addTime[0] && addTime[1]) {
                params.addStartTime = addTime[0].format('YYYY-MM-DD');
                params.addEndTime = addTime[1].format('YYYY-MM-DD');
            }
            await downloadOrderExport(params, `导出订单${dayjs().format('YYYY-MM-DD')}.xlsx`);
        } catch (error) {
            const backendNotified = (error as {backendNotified?: boolean})?.backendNotified;
            if (!backendNotified) message.error((error as Error)?.message || '导出失败');
        } finally {
            setExporting(false);
        }
    };

    return (
        <ShopPage
            title="订单导出"
            description="按订单状态、支付状态、发货状态、下单时间等条件筛选并导出 Excel"
            icon={<FileExcelOutlined/>}
        >
            <div className="order-export-notice">
                <p>提示：</p>
                <p>1、如果数据量过大导至查询时间过久或者直接显示超时报错，请尝试缩小查询的时间间隔！</p>
                <p>2、可通过单击可增加项和导出项目来选择需要导出的参数，也可通过拖拽项目来调整参数排序（商品信息栏目默认在单行最后）</p>
            </div>
            <Spin spinning={loading}>
                <Card className="order-export-card">
                    <div className="order-export-fields">
                        <div className="order-export-field">
                            <label>订单信息：</label>
                            <Input
                                value={keyword}
                                placeholder="订单号/收货人姓名/订单"
                                allowClear
                                onChange={(e) => setKeyword(e.target.value)}
                            />
                        </div>
                        <div className="order-export-field">
                            <label>订单状态：</label>
                            <Select
                                value={orderStatus}
                                placeholder="请选择订单状态"
                                options={ORDER_STATUS_OPTIONS}
                                allowClear
                                onChange={(value) => setOrderStatus(value)}
                            />
                        </div>
                        <div className="order-export-field">
                            <label>支付状态：</label>
                            <Select
                                value={payStatus}
                                placeholder="请选择支付状态"
                                options={PAY_STATUS_OPTIONS}
                                allowClear
                                onChange={(value) => setPayStatus(value)}
                            />
                        </div>
                        <div className="order-export-field">
                            <label>发货状态：</label>
                            <Select
                                value={shippingStatus}
                                placeholder="请选择发货状态"
                                options={SHIPPING_STATUS_OPTIONS}
                                allowClear
                                onChange={(value) => setShippingStatus(value)}
                            />
                        </div>
                        <div className="order-export-field">
                            <label>详细地址：</label>
                            <Input
                                value={address}
                                allowClear
                                onChange={(e) => setAddress(e.target.value)}
                            />
                        </div>
                        <div className="order-export-field">
                            <label>Email：</label>
                            <Input
                                value={email}
                                allowClear
                                onChange={(e) => setEmail(e.target.value)}
                            />
                        </div>
                        <div className="order-export-field">
                            <label>手机号：</label>
                            <Input
                                value={mobile}
                                allowClear
                                onChange={(e) => setMobile(e.target.value)}
                            />
                        </div>
                        <div className="order-export-field">
                            <label>配送物流：</label>
                            <Select
                                value={logisticsId}
                                placeholder="请选择物流公司"
                                allowClear
                                showSearch
                                optionFilterProp="label"
                                options={logistics.map((item) => ({
                                    label: item.logisticsName || `物流公司 ${item.logisticsId}`,
                                    value: item.logisticsId as number,
                                }))}
                                onChange={(value) => setLogisticsId(value)}
                            />
                        </div>
                        <div className="order-export-field">
                            <label>下单时间：</label>
                            <DatePicker.RangePicker
                                value={addTime}
                                allowClear
                                format="YYYY-MM-DD"
                                placeholder={['开始日期', '结束日期']}
                                onChange={(dates) => {
                                    setAddTime(
                                        dates && dates[0] && dates[1]
                                            ? ([dates[0], dates[1]] as [Dayjs, Dayjs])
                                            : null,
                                    );
                                }}
                            />
                        </div>
                    </div>

                    <div className="order-export-actions">
                        <Button
                            type="primary"
                            icon={<FileExcelOutlined/>}
                            loading={exporting}
                            disabled={selectedKeys.length === 0}
                            onClick={() => void handleExport()}
                        >
                            导出EXCEL
                        </Button>
                    </div>

                    <div className="order-export-section">
                        <div className="order-export-section-title">导出项目</div>
                        <div className="order-export-tags">
                            {selectedKeys.length > 0 ? (
                                selectedKeys.map((key) => (
                                    <Tag
                                        key={key}
                                        className="order-export-tag"
                                        closable
                                        onClose={(e) => {
                                            e.preventDefault();
                                            removeTag(key);
                                        }}
                                    >
                                        {allItems[key]}
                                    </Tag>
                                ))
                            ) : (
                                <Typography.Text type="secondary">
                                    请从下方可增加项中选择需要导出的栏目
                                </Typography.Text>
                            )}
                        </div>
                        <Space className="order-export-section-actions">
                            <Button loading={saving} onClick={() => void saveTags()}>
                                保存
                            </Button>
                            <Button disabled={selectedKeys.length === 0} onClick={clearTags}>
                                清空
                            </Button>
                        </Space>
                    </div>

                    <div className="order-export-section">
                        <div className="order-export-section-title">可增加项</div>
                        <div className="order-export-tags">
                            {availableItems.length > 0 ? (
                                availableItems.map(([key, label]) => (
                                    <Tag
                                        key={key}
                                        className="order-export-tag is-clickable"
                                        onClick={() => addTag(key)}
                                    >
                                        {label}
                                    </Tag>
                                ))
                            ) : (
                                <Typography.Text type="secondary">
                                    已选择全部导出栏目
                                </Typography.Text>
                            )}
                        </div>
                    </div>
                </Card>
            </Spin>
        </ShopPage>
    );
}
