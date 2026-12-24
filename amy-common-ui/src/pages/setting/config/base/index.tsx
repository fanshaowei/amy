import {ShopOutlined} from '@ant-design/icons';
import {ImageUpload} from '@/components/ImageUpload';
import {
    getBasicSettings,
    saveBasicSettings,
    type BasicConfigValues,
} from '@/services/shop/settingConfig';
import {Button, Form, Image, Input, Popover, Radio, Space} from 'antd';
import {ConfigFormPage, SettingSection} from '../shared';

/** 原版 BasicSettings.vue 的 formState 字段（getConfigBasic / saveConfigBasic） */
const FIELDS = [
    'shopLogo', 'shopName', 'shopCompany', 'shopCompanyTxt', 'poweredBy', 'poweredByLogo',
    'poweredByStatus', 'defaultCopyright', 'defaultTechSupport', 'kefuAddress', 'shopIcpNo',
    'shopIcpNoUrl', 'shop110No', 'shop110Link', 'shopRegClosed', 'closeOrder',
];

const YES_NO = [{label: '是', value: 1}, {label: '否', value: 0}];

/** 对齐原版 defaultLogoFormat：相对路径补当前站点域名 */
const logoFormat = (path?: string) => {
    if (!path) return '';
    return path.includes('http') ? path : window.location.origin + path;
};

/** 商城设置 → 基础信息：商城信息 / 备案信息 / 商城状态 */
export default function BasicSettingsPage() {
    const [form] = Form.useForm<BasicConfigValues>();
    const shopCompany = Form.useWatch('shopCompany', form);
    const poweredBy = Form.useWatch('poweredBy', form);
    const defaultTechSupport = Form.useWatch('defaultTechSupport', form);

    /** 原版 changDefaultCopyright：把自定义版权写回默认版权并提交 */
    const setDefaultCopyright = () => {
        form.setFieldValue('defaultCopyright', form.getFieldValue('shopCompanyTxt'));
        form.submit();
    };
    /** 原版 changDefaultTechSupport：把自定义技术标识写回默认图并提交 */
    const setDefaultTechSupport = () => {
        form.setFieldValue('defaultTechSupport', form.getFieldValue('poweredByLogo'));
        form.submit();
    };

    return (
        <ConfigFormPage<BasicConfigValues>
            title="基础信息"
            description="商城 LOGO、名称、版权与备案信息，以及商城注册 / 下单状态"
            icon={<ShopOutlined/>}
            form={form}
            fields={FIELDS}
            labelWidth={150}
            load={getBasicSettings}
            save={(data) => saveBasicSettings(data)}
        >
            <SettingSection title="商城信息">
                <Form.Item
                    label="商城LOGO"
                    name="shopLogo"
                    extra={
                        <Space size={12}>
                            <span>请根据页面设置对应大小的LOGO，高清需要上传双倍大小</span>
                            <Popover
                                trigger="click"
                                content="商城 LOGO 展示在 PC 端页头、移动端首页与浏览器标签处，高清屏建议使用双倍尺寸图片。"
                            >
                                <a>查看示例</a>
                            </Popover>
                        </Space>
                    }
                >
                    <ImageUpload size={120} fit="contain" clearable/>
                </Form.Item>

                <Form.Item label="商城名称" name="shopName">
                    <Input style={{width: 360}}/>
                </Form.Item>

                <Form.Item label="版权信息" name="shopCompany">
                    <Radio.Group options={[{label: '系统默认', value: 1}, {label: '自定义', value: 0}]}/>
                </Form.Item>
                <Form.Item label=" " colon={false} className="setting-config-nested-item">
                    <div className="setting-config-nested">
                        {Number(shopCompany) === 1 ? (
                            <Form.Item name="defaultCopyright" noStyle>
                                <Input disabled style={{width: 360}}/>
                            </Form.Item>
                        ) : Number(shopCompany) === 0 ? (
                            <Space>
                                <Form.Item name="shopCompanyTxt" noStyle>
                                    <Input style={{width: 360}}/>
                                </Form.Item>
                                <Button type="link" onClick={setDefaultCopyright}>设为默认</Button>
                            </Space>
                        ) : null}
                        <div className="setting-config-nested__extra">
                            版权信息将会显示在 商城页面底部，如需自定义或隐藏，请购买去版权服务。
                            <Popover trigger="click" content="版权信息展示在商城 PC 端 / H5 页面底部。">
                                <a style={{marginLeft: 8}}>查看示例</a>
                            </Popover>
                        </div>
                    </div>
                </Form.Item>

                <Form.Item label="技术支持标识" name="poweredBy">
                    <Radio.Group options={[{label: '系统默认', value: 1}, {label: '自定义', value: 0}]}/>
                </Form.Item>
                <Form.Item label=" " colon={false} className="setting-config-nested-item">
                    <div className="setting-config-nested">
                        {Number(poweredBy) === 1 ? (
                            <Image src={logoFormat(defaultTechSupport)} style={{maxWidth: 200}}/>
                        ) : Number(poweredBy) === 0 ? (
                            <Space align="start">
                                <Form.Item name="poweredByLogo" noStyle>
                                    <ImageUpload size={96} fit="contain" clearable/>
                                </Form.Item>
                                <Button type="link" onClick={setDefaultTechSupport}>设为默认</Button>
                            </Space>
                        ) : null}
                        <div className="setting-config-nested__extra">
                            技术标识将会显示在 商城页面底部，如需自定义或隐藏，请购买去版权服务。
                            <Popover trigger="click" content="技术支持标识展示在商城页面底部版权信息旁。">
                                <a style={{marginLeft: 8}}>查看示例</a>
                            </Popover>
                        </div>
                    </div>
                </Form.Item>

                <Form.Item
                    label="标题栏版权隐藏"
                    name="poweredByStatus"
                    extra="如果选是，则隐藏浏览器标题栏版权信息"
                >
                    <Radio.Group options={YES_NO}/>
                </Form.Item>

                <Form.Item
                    label="地址展示"
                    name="kefuAddress"
                    extra="企业地址会展示在商城PC端底部，为空则不显示"
                >
                    <Input style={{width: 360}}/>
                </Form.Item>
            </SettingSection>

            <SettingSection title="备案信息">
                <Form.Item label="ICP备案号" name="shopIcpNo">
                    <Input style={{width: 360}}/>
                </Form.Item>
                <Form.Item label="ICP备案链接" name="shopIcpNoUrl">
                    <Input style={{width: 360}} placeholder="不填则默认为：https://beian.miit.gov.cn"/>
                </Form.Item>
                <Form.Item label="公安备案号" name="shop110No">
                    <Input style={{width: 360}} placeholder="不填则不显示"/>
                </Form.Item>
                <Form.Item label="公安备案链接" name="shop110Link">
                    <Input style={{width: 360}} placeholder="不填则默认为：https://beian.mps.gov.cn/#/query/webSearch"/>
                </Form.Item>
            </SettingSection>

            <SettingSection title="商城状态">
                <Form.Item label="关闭注册" name="shopRegClosed">
                    <Radio.Group options={YES_NO}/>
                </Form.Item>
                <Form.Item label="关闭下单" name="closeOrder">
                    <Radio.Group options={YES_NO}/>
                </Form.Item>
            </SettingSection>
        </ConfigFormPage>
    );
}
