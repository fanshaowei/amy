import {ShoppingOutlined} from '@ant-design/icons';
import {
    getProductSettings,
    getShoppingSettings,
    saveShoppingSettings,
    type ShoppingConfigValues,
} from '@/services/shop/settingConfig';
import {Form, Input, InputNumber, Popover, Radio} from 'antd';
import {useState} from 'react';
import {ConfigFormPage, SettingSection} from '../shared';

/** 原版 ShoppingSettings.vue 的 formState 字段（getConfigShopping / saveConfigShopping） */
const FIELDS = [
    'childAreaNeedRegion', 'integralName', 'integralScale', 'orderSendPoint', 'integralPercent',
    'commentSendPoint', 'showSendPoint', 'useQiandaoPoint', 'canInvoice', 'invoiceAdded',
    'returnConsignee', 'returnMobile', 'returnAddress',
];

const YES_NO = [{label: '是', value: 1}, {label: '否', value: 0}];
const ON_OFF = [{label: '开启', value: 1}, {label: '关闭', value: 0}];

const toNumber = (value: unknown) => {
    if (value === null || value === undefined || value === '') return undefined;
    const num = Number(value);
    return Number.isFinite(num) ? num : undefined;
};

/** 后端 config 表按字符串存值，非 int 型配置项前端转数值供 TigInput(type=decimal/integer) 等价控件使用 */
const normalize = (raw: Record<string, unknown>) => ({
    ...raw,
    orderSendPoint: toNumber(raw.orderSendPoint),
    integralPercent: toNumber(raw.integralPercent),
    commentSendPoint: toNumber(raw.commentSendPoint),
    integralScale: toNumber(raw.integralScale),
    showSendPoint: toNumber(raw.showSendPoint),
});

/** 商城设置 → 交易设置：购物全局设置 / 积分设置 / 发票设置 / 退换货设置 */
export default function ShoppingSettingsPage() {
    const [form] = Form.useForm<ShoppingConfigValues>();
    /** 对齐原版 config.amountUnit（取自商品设置的「商品货币中文」） */
    const [amountUnit, setAmountUnit] = useState('元');

    const load = async (): Promise<Partial<ShoppingConfigValues>> => {
        const [config, product] = await Promise.all([getShoppingSettings(), getProductSettings()]);
        setAmountUnit(product?.dollarSignCn || '元');
        return config;
    };

    return (
        <ConfigFormPage<ShoppingConfigValues>
            title="交易设置"
            description="运费模板地区机制、积分规则、发票与退换货回寄信息"
            icon={<ShoppingOutlined/>}
            form={form}
            fields={FIELDS}
            labelWidth={170}
            load={load}
            save={(data) => saveShoppingSettings(data)}
            normalize={normalize}
        >
            <SettingSection title="购物全局设置">
                <Form.Item
                    label="运费模板地区设置机制"
                    name="childAreaNeedRegion"
                    extra={
                        <div>
                            <div>运费模板一旦增加指定地区运费，如果该设置为“仅设置的地区可配送”，将不再默认全国都可配送，而是只能配送到增加的地区（如果收货地址不在设置范围，该配送类型不可用）；</div>
                            <div>如果设置为“未设置的地区使用默认运费设置”，收货地址如果是设置的地区范围内，则按该地区的运费计费，如果不在这范围内，则按默认计费（相当于不会存在不能配送的区域）；</div>
                            <div>如何选择？如果所有商品可全国配送，就选“未设置的地区使用默认运费设置”，如果有的商品只配送给部分区域，则选前者，该设置会对全站商品生效，慎重设置！</div>
                        </div>
                    }
                >
                    <Radio.Group options={[
                        {label: '仅设置的地区可配送', value: 1},
                        {label: '未设置的地区皆可配送(使用默认运费设置)', value: 0},
                    ]}/>
                </Form.Item>
            </SettingSection>

            <SettingSection title="积分设置">
                <Form.Item label="积分自定义名称">
                    <div className="setting-config-inline">
                        <span>将积分名称自定义为</span>
                        <Form.Item name="integralName" noStyle>
                            <Input maxLength={5} showCount style={{width: 140}}/>
                        </Form.Item>
                    </div>
                </Form.Item>
                <Form.Item label="积分换算比例">
                    <div className="setting-config-inline">
                        <span>每 100 积分，可抵扣</span>
                        <Form.Item name="integralScale" noStyle>
                            <InputNumber precision={1} min={0} style={{width: 90}}/>
                        </Form.Item>
                        <span>{amountUnit}现金</span>
                    </div>
                </Form.Item>
                <Form.Item label="下单送积分">
                    <div className="setting-config-inline">
                        <span>每消费 1 {amountUnit}，可获得</span>
                        <Form.Item name="orderSendPoint" noStyle>
                            <InputNumber precision={0} min={0} style={{width: 90}}/>
                        </Form.Item>
                        <span>积分</span>
                    </div>
                </Form.Item>
                <Form.Item label="积分支付比例">
                    <div className="setting-config-inline">
                        <span>每 100 {amountUnit}商品，最多可使用</span>
                        <Form.Item name="integralPercent" noStyle>
                            <InputNumber precision={1} min={0} style={{width: 90}}/>
                        </Form.Item>
                        <span>积分</span>
                    </div>
                </Form.Item>
                <Form.Item label="评论商品赠送积分">
                    <div className="setting-config-inline">
                        <span>每次有效评论，赠送</span>
                        <Form.Item name="commentSendPoint" noStyle>
                            <InputNumber precision={0} min={0} style={{width: 90}}/>
                        </Form.Item>
                        <span>积分</span>
                    </div>
                </Form.Item>
                <Form.Item label="晒单赠送积分">
                    <div className="setting-config-inline">
                        <span>每次有效晒单，赠送</span>
                        <Form.Item name="showSendPoint" noStyle>
                            <InputNumber precision={0} min={0} style={{width: 90}}/>
                        </Form.Item>
                        <span>积分</span>
                    </div>
                </Form.Item>
                <Form.Item
                    label="签到赠送积分"
                    name="useQiandaoPoint"
                    extra={
                        <div>
                            开启后，用户可通过签到获取积分。
                            <Popover trigger="click" content="开启后在会员中心展示签到入口，用户签到可获得积分。">
                                <a style={{marginLeft: 8}}>查看示例</a>
                            </Popover>
                        </div>
                    }
                >
                    <Radio.Group options={ON_OFF}/>
                </Form.Item>
            </SettingSection>

            <SettingSection title="发票设置">
                <Form.Item
                    label="是否能开发票"
                    name="canInvoice"
                    extra="如果为否，订单结算时将不显示发票"
                >
                    <Radio.Group options={YES_NO}/>
                </Form.Item>
                <Form.Item
                    label="是否支持增值税专用发票"
                    name="invoiceAdded"
                    extra="开启增值税专用发票会同步开启发票资质提交和审核，关闭则只显示“普通发票”"
                >
                    <Radio.Group options={YES_NO}/>
                </Form.Item>
            </SettingSection>

            <SettingSection title="退换货设置">
                <Form.Item label="回寄联系人设置" name="returnConsignee">
                    <Input style={{width: 360}}/>
                </Form.Item>
                <Form.Item label="回寄电话设置" name="returnMobile">
                    <Input style={{width: 360}}/>
                </Form.Item>
                <Form.Item label="回寄地址设置" name="returnAddress">
                    <Input style={{width: 360}}/>
                </Form.Item>
            </SettingSection>
        </ConfigFormPage>
    );
}
