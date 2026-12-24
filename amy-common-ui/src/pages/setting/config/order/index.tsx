import {ControlOutlined, ReloadOutlined} from '@ant-design/icons';
import {PermissionButton} from '@/components/PermissionButton';
import {ShopPage} from '@/pages/shop/ShopPage';
import {getOrderConfig, saveOrderConfig} from '@/services/shop/order';
import {App, Button, Form, InputNumber, Radio, Spin, Typography} from 'antd';
import type {ReactNode} from 'react';
import {useEffect, useState} from 'react';
import './index.less';

/** 平台级订单设置：写入 order_config（code=order_config, shopId=0）的 JSON 数据 */
const ORDER_CONFIG_CODE = 'order_config';
const PLATFORM_SHOP_ID = 0;

interface OrderSettingsValues {
    autoDeliveryDays?: number | null;
    autoReturnGoods?: number;
    autoReturnGoodsDays?: number | null;
    afterSalesLimitDays?: number | null;
    autoCancelOrderMinute?: number | null;
    isPlatformCancelPaidOrder?: number;
    isPlatformCancelDeliverOrder?: number;
}

const SETTING_FIELDS: (keyof OrderSettingsValues)[] = [
    'autoDeliveryDays',
    'autoReturnGoods',
    'autoReturnGoodsDays',
    'afterSalesLimitDays',
    'autoCancelOrderMinute',
    'isPlatformCancelPaidOrder',
    'isPlatformCancelDeliverOrder',
];

/** 未配置时的默认值：流转开关默认关闭，其余天数留空由管理员填写 */
const DEFAULT_VALUES: OrderSettingsValues = {
    autoReturnGoods: 0,
    isPlatformCancelPaidOrder: 0,
    isPlatformCancelDeliverOrder: 0,
};

function toNumber(value: unknown): number | undefined {
    if (value === null || value === undefined || value === '') return undefined;
    const num = Number(value);
    return Number.isFinite(num) ? num : undefined;
}

function toSwitch(value: unknown): number {
    return Number(value) === 1 ? 1 : 0;
}

/** 分区卡片：灰底标题条 + 主题色竖条，与商城编辑抽屉同一视觉语言 */
function SettingSection({title, children}: {title: string; children: ReactNode}) {
    return (
        <section className="order-setting-section">
            <div className="order-setting-section__head">
                <span className="order-setting-section__bar"/>
                <span className="order-setting-section__title">{title}</span>
            </div>
            <div className="order-setting-section__body">{children}</div>
        </section>
    );
}

export default function OrderSettingsPage() {
    const {message} = App.useApp();
    const [form] = Form.useForm<OrderSettingsValues>();
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    /** 配置中未在页面展示的原有字段（如 date_type），保存时原样保留 */
    const [extra, setExtra] = useState<Record<string, unknown>>({});
    const autoReturnGoods = Form.useWatch('autoReturnGoods', form);

    const loadSettings = async () => {
        setLoading(true);
        try {
            const config = await getOrderConfig(ORDER_CONFIG_CODE, PLATFORM_SHOP_ID);
            let parsed: Record<string, unknown> = {};
            if (config?.data) {
                try {
                    const json: unknown = JSON.parse(config.data);
                    if (json && typeof json === 'object' && !Array.isArray(json)) {
                        parsed = json as Record<string, unknown>;
                    }
                } catch {
                    // 历史配置不是合法 JSON 时按空配置展示，避免页面白屏
                }
            }
            const {autoReturnGoods: savedAutoReturnGoods, ...rest} = parsed;
            setExtra(rest);
            form.setFieldsValue({
                autoDeliveryDays: toNumber(parsed.autoDeliveryDays),
                autoReturnGoods: toSwitch(savedAutoReturnGoods),
                autoReturnGoodsDays: toNumber(parsed.autoReturnGoodsDays),
                afterSalesLimitDays: toNumber(parsed.afterSalesLimitDays),
                autoCancelOrderMinute: toNumber(parsed.autoCancelOrderMinute),
                isPlatformCancelPaidOrder: toSwitch(parsed.isPlatformCancelPaidOrder),
                isPlatformCancelDeliverOrder: toSwitch(parsed.isPlatformCancelDeliverOrder),
            });
        } catch {
            // 错误提示已由全局请求拦截器统一弹出
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        void loadSettings();
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []);

    const handleSave = async (values: OrderSettingsValues) => {
        const payload: Record<string, unknown> = {...extra};
        for (const key of SETTING_FIELDS) {
            const value = values[key];
            if (value === undefined || value === null) {
                delete payload[key];
            } else {
                payload[key] = value;
            }
        }
        setSaving(true);
        try {
            await saveOrderConfig({
                code: ORDER_CONFIG_CODE,
                shopId: PLATFORM_SHOP_ID,
                data: JSON.stringify(payload),
            });
            message.success('订单设置已保存');
        } finally {
            setSaving(false);
        }
    };

    return (
        <div className="order-setting-page">
            <ShopPage
                title="订单设置"
                description="配置订单自动确认收货、自动取消、售后时限与平台订单流转规则"
                icon={<ControlOutlined/>}
            >
                <Spin spinning={loading}>
                    <Form<OrderSettingsValues>
                        form={form}
                        className="order-setting-form"
                        layout="horizontal"
                        labelCol={{flex: '172px'}}
                        wrapperCol={{flex: '1 1 0'}}
                        labelWrap
                        requiredMark={false}
                        initialValues={DEFAULT_VALUES}
                        onFinish={(values) => void handleSave(values)}
                    >
                        <SettingSection title="基础设置">
                            <Form.Item
                                label="发货后自动确认收货时间"
                                name="autoDeliveryDays"
                                extra="修改后将对新产生的订单立即生效，已产生的订单自动确认收货时间将以发货时的设置为准。"
                            >
                                <InputNumber
                                    min={0}
                                    precision={0}
                                    style={{width: 320}}
                                    placeholder="天数"
                                    prefix="卖家发货后"
                                    suffix="天，自动确认收货"
                                />
                            </Form.Item>

                            <Form.Item
                                label="自动同意退货申请"
                                name="autoReturnGoods"
                                extra="开启后，买家申请售后超过设定天数未处理时，系统自动同意客户售后申请。"
                            >
                                <Radio.Group>
                                    <Radio value={1}>开启</Radio>
                                    <Radio value={0}>关闭</Radio>
                                </Radio.Group>
                            </Form.Item>
                            <Form.Item
                                label=" "
                                colon={false}
                                name="autoReturnGoodsDays"
                                className="order-setting-subitem"
                                rules={autoReturnGoods === 1 ? [{required: true, message: '请输入卖家自动同意售后天数'}] : []}
                            >
                                <InputNumber
                                    min={0}
                                    precision={0}
                                    style={{width: 380}}
                                    placeholder="天数"
                                    disabled={autoReturnGoods !== 1}
                                    prefix="买家申请"
                                    suffix="天后，自动同意客户售后申请"
                                />
                            </Form.Item>

                            <Form.Item
                                label="买家申请售后限制"
                                name="afterSalesLimitDays"
                                extra="注：不适用虚拟商品、卡密商品、付费内容等特殊类型订单。"
                            >
                                <InputNumber
                                    min={0}
                                    precision={0}
                                    style={{width: 400}}
                                    placeholder="天数"
                                    prefix="买家确认收货"
                                    suffix="天后，不支持买家申请售后"
                                />
                            </Form.Item>

                            <Form.Item
                                label="未付款订单"
                                name="autoCancelOrderMinute"
                                extra="未支付的订单会自动取消，请填写分钟，比如 10 则代表 10 分钟未付款则取消订单，为 0 或留空则不限制。"
                            >
                                <InputNumber
                                    min={0}
                                    precision={0}
                                    style={{width: 310}}
                                    placeholder="分钟"
                                    prefix="订单超"
                                    suffix="分钟未支付自动取消"
                                />
                            </Form.Item>
                        </SettingSection>

                        <SettingSection title="平台管理订单流转设置">
                            <Form.Item
                                label="已支付订单可取消订单"
                                name="isPlatformCancelPaidOrder"
                                extra="开启后，客户已支付的订单（待备货/待发货状态），管理员可以操作取消支付，已付款金额会流转至财务退款售后处理。"
                            >
                                <Radio.Group>
                                    <Radio value={1}>开启</Radio>
                                    <Radio value={0}>关闭</Radio>
                                </Radio.Group>
                            </Form.Item>

                            <Form.Item
                                label="已发货订单可取消发货"
                                name="isPlatformCancelDeliverOrder"
                                extra="开启后，已发货订单平台管理员可取消发货，已填写的物流信息将会清空。"
                            >
                                <Radio.Group>
                                    <Radio value={1}>开启</Radio>
                                    <Radio value={0}>关闭</Radio>
                                </Radio.Group>
                            </Form.Item>
                        </SettingSection>

                        <div className="order-setting-footer">
                            <PermissionButton
                                permission="shop:orderConfig:edit"
                                type="primary"
                                htmlType="submit"
                                loading={saving}
                            >
                                保存设置
                            </PermissionButton>
                            <Button
                                icon={<ReloadOutlined/>}
                                disabled={saving || loading}
                                onClick={() => void loadSettings()}
                            >
                                重新读取
                            </Button>
                            <Typography.Text className="order-setting-footer__hint">
                                保存后立即生效，写入平台级订单配置（order_config）
                            </Typography.Text>
                        </div>
                    </Form>
                </Spin>
            </ShopPage>
        </div>
    );
}
