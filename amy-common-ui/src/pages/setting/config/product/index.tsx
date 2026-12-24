import {AppstoreOutlined} from '@ant-design/icons';
import {
    getProductSettings,
    saveProductSettings,
    type ProductConfigValues,
} from '@/services/shop/settingConfig';
import {Form, Input, InputNumber, Radio} from 'antd';
import {ConfigFormPage, SettingSection} from '../shared';

/** 原版 ProductSettings.vue 的 formState 字段（getConfigProduct / saveConfigProduct） */
const FIELDS = [
    'dollarSign', 'dollarSignCn', 'snPrefix', 'showSelledCount', 'showMarketprice', 'marketPriceRate',
];

const YES_NO = [{label: '是', value: 1}, {label: '否', value: 0}];

/** 后端 config 表按字符串存值，marketPriceRate 不在原版 type_config 中，前端转数值供 InputNumber 使用 */
const normalize = (raw: Record<string, unknown>) => {
    const rate = Number(raw.marketPriceRate);
    return {...raw, marketPriceRate: Number.isFinite(rate) && raw.marketPriceRate !== '' ? rate : undefined};
};

/** 商城设置 → 商品设置：商品货币设置 / 商品录入设置 / 商品信息显示设置 */
export default function ProductSettingsPage() {
    const [form] = Form.useForm<ProductConfigValues>();

    return (
        <ConfigFormPage<ProductConfigValues>
            title="商品设置"
            description="商品货币符号、货号前缀、市场价换算比例与详情页信息显示"
            icon={<AppstoreOutlined/>}
            form={form}
            fields={FIELDS}
            labelWidth={140}
            load={getProductSettings}
            save={(data) => saveProductSettings(data)}
            normalize={normalize}
        >
            <SettingSection title="商品货币设置">
                <Form.Item
                    label="商品货币符"
                    name="dollarSign"
                    extra="货币符号 ，如：¥、€、$"
                >
                    <Input style={{width: 200}}/>
                </Form.Item>
                <Form.Item
                    label="商品货币中文"
                    name="dollarSignCn"
                    extra="货币符号中文，如：元、美元、欧元等"
                >
                    <Input style={{width: 200}}/>
                </Form.Item>
            </SettingSection>

            <SettingSection title="商品录入设置">
                <Form.Item label="商品货号前缀" name="snPrefix">
                    <Input style={{width: 200}}/>
                </Form.Item>
                <Form.Item
                    label="市场价换算"
                    name="marketPriceRate"
                    extra="输入商品价格时将自动根据该比例计算市场价格，推荐：1.2"
                >
                    <InputNumber precision={1} min={0} style={{width: 200}}/>
                </Form.Item>
            </SettingSection>

            <SettingSection title="商品信息显示设置">
                <Form.Item
                    label="显示销量"
                    name="showSelledCount"
                    extra="是否在商品详情页显示商品销量"
                >
                    <Radio.Group options={YES_NO}/>
                </Form.Item>
                <Form.Item
                    label="显示市场价"
                    name="showMarketprice"
                    extra="是否在商品详情页价格栏目中显示市场价"
                >
                    <Radio.Group options={YES_NO}/>
                </Form.Item>
            </SettingSection>
        </ConfigFormPage>
    );
}
