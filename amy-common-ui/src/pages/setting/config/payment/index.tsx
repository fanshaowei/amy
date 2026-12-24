import {CreditCardOutlined} from '@ant-design/icons';
import {ShopPage} from '@/pages/shop/ShopPage';
import {
    createPlatformCertificate, getAliPaySettings, getBasicPaySettings, getOfflinePaySettings,
    getPayPalSettings, getWechatPaySettings, getYabanPaySettings, getYunPaySettings,
    saveAliPaySettings, saveBasicPaySettings, saveOfflinePaySettings, savePayPalSettings,
    saveWechatPaySettings, saveYabanPaySettings, saveYunPaySettings, uploadPayCertificate,
    type AliPayValues, type BasicPayValues, type CurrencyOption, type OfflinePayValues,
    type PayPalValues, type WechatPayValues, type YabanPayValues, type YunPayValues,
} from '@/services/shop/systemSetting';
import {App, Button, Form, Input, Radio, Select, Tabs, Upload} from 'antd';
import type {FormInstance} from 'antd';
import type {ReactNode} from 'react';
import {useState} from 'react';
import {ConfigForm, SecretField, SettingSection} from '../shared';

/** 原版 Payment.vue 的 7 个 tab（name → label） */
const TABS = [
    {key: 'Base', label: '基础设置'},
    {key: 'Wechat', label: '微信支付'},
    {key: 'Alipay', label: '支付宝'},
    {key: 'Yabanpay', label: 'YaBandPay'},
    {key: 'Offline', label: '线下支付'},
    {key: 'PayPal', label: 'PayPal'},
    {key: 'CloudPay', label: '云支付'},
];

const PAY_EDIT = 'shop:systemPayment:edit';
const OPEN_CLOSE = [{label: '开启', value: 1}, {label: '关闭', value: 0}];
const SUPPORT = [{label: '支持', value: 1}, {label: '不支持', value: 0}];

/** 通用支付 tab 表单：对齐原版 payment/src/*.vue 的 loadFilter + onSubmit + 底部「提 交」 */
function PayForm<T extends object>(props: {
    form: FormInstance<T>;
    fields: readonly string[];
    load: () => Promise<Partial<T>>;
    save: (data: Record<string, unknown>) => Promise<unknown>;
    children: ReactNode;
    normalize?: (raw: Record<string, unknown>) => Record<string, unknown>;
}) {
    return (
        <ConfigForm<T>
            form={props.form}
            fields={props.fields}
            load={props.load}
            save={props.save}
            normalize={props.normalize}
            permission={PAY_EDIT}
            labelWidth={160}
            reloadAfterSave={false}
        >
            {props.children}
        </ConfigForm>
    );
}

/** 证书上传按钮，对应原版 Upload(action=/setting/config/uploadFile?type=N) */
function CertUpload({type, uploaded, fileName, onDone}: {
    type: number; uploaded?: number | string; fileName: string; onDone: () => void;
}) {
    const {message} = App.useApp();
    const [loading, setLoading] = useState(false);
    const upload = async (file: File) => {
        setLoading(true);
        try {
            await uploadPayCertificate(type, file);
            message.success('文件上传成功！');
            onDone();
        } catch {
            message.error(`${file.name} 文件上传失败！`);
        } finally {
            setLoading(false);
        }
    };
    return (
        <Upload showUploadList={false} beforeUpload={(file) => { void upload(file); return false; }}>
            <span>
                <Button loading={loading}>{uploaded ? '重新上传' : '点击上传'}</Button>
                <span style={{marginLeft: 10, color: '#8c95a3', fontSize: 12}}>{fileName}</span>
            </span>
        </Upload>
    );
}

/** 基础设置（原版 Base.vue） */
function BasePane() {
    const [form] = Form.useForm<BasicPayValues>();
    return (
        <PayForm<BasicPayValues>
            form={form} fields={['useSurplus', 'usePoints', 'useCoupon']}
            load={getBasicPaySettings} save={saveBasicPaySettings}
        >
            <SettingSection title="基础支付设置">
                <Form.Item label="余额支付" name="useSurplus" extra="订单结算页面是否支持余额支付功能，不支持则不显示">
                    <Radio.Group options={SUPPORT}/>
                </Form.Item>
                <Form.Item label="积分抵扣" name="usePoints" extra="订单结算页面是否支持积分抵扣功能，不支持则不显示">
                    <Radio.Group options={SUPPORT}/>
                </Form.Item>
                <Form.Item label="优惠券" name="useCoupon" extra="订单结算页面是否支持优惠券功能，不支持则不显示">
                    <Radio.Group options={SUPPORT}/>
                </Form.Item>
            </SettingSection>
        </PayForm>
    );
}

/** 微信支付（原版 Wechat.vue） */
function WechatPane() {
    const [form] = Form.useForm<WechatPayValues>();
    const useWechat = Form.useWatch('useWechat', form);
    const mchidType = Form.useWatch('wechatMchidType', form);
    const checkType = Form.useWatch('wechatPayCheckType', form);
    const platformCert = Form.useWatch('wechatPayPlatformCertificate', form);
    const certificate = Form.useWatch('wechatPayCertificate', form);
    const privateKey = Form.useWatch('wechatPayPrivateKey', form);
    const publicKey = Form.useWatch('wechatPayPublicKey', form);
    const {message} = App.useApp();
    const refreshCert = () => form.setFieldValue('wechatPayPlatformCertificate', 1);

    const generateCert = async () => {
        try {
            await createPlatformCertificate();
            message.success('操作成功');
            refreshCert();
        } catch {
            message.error('操作失败');
        }
    };

    return (
        <PayForm<WechatPayValues>
            form={form}
            fields={[
                'useWechat', 'wechatMchidType', 'wechatPayMchid', 'wechatPaySubMchid', 'wechatPayKey',
                'wechatPaySerialNo', 'wechatPayCertificate', 'wechatPayPrivateKey', 'wechatPayCheckType',
                'wechatPayPlatformCertificate', 'wechatPayPublicKeyId', 'wechatPayPublicKey',
                'wechatMiniProgramAppId', 'wechatMiniProgramSecret', 'wechatPayAppId', 'wechatPayAppSecret',
            ]}
            load={getWechatPaySettings} save={saveWechatPaySettings}
        >
            <SettingSection title="微信支付设置">
                <Form.Item label="是否开启" name="useWechat" extra="是否开启微信支付，如关闭则不显示微信支付选项">
                    <Radio.Group options={OPEN_CLOSE}/>
                </Form.Item>
                {Number(useWechat) === 1 && (
                    <>
                        <Form.Item label="微信商户类型" name="wechatMchidType">
                            <Radio.Group options={[
                                {label: '普通商户模式', value: 1}, {label: '服务商模式', value: 2},
                            ]}/>
                        </Form.Item>
                        <Form.Item label="微信商户号" name="wechatPayMchid">
                            <Input style={{maxWidth: 600}}/>
                        </Form.Item>
                        {Number(mchidType) === 2 && (
                            <Form.Item label="微信子商户号" name="wechatPaySubMchid" extra="请填写由服务商提供的子商户号">
                                <Input style={{maxWidth: 600}}/>
                            </Form.Item>
                        )}
                        <Form.Item label="商户API密钥" name="wechatPayKey"
                                   extra="请使用APIv3密钥，编辑完成后，点击下方提交按钮确认修改，请确保填写正确的商户API密钥">
                            <SecretField title="商户API密钥"/>
                        </Form.Item>
                        {Number(checkType) === 1 && (
                            <Form.Item label="商户证书序列号" name="wechatPaySerialNo" extra="请使用API证书序列号">
                                <Input style={{maxWidth: 600}}/>
                            </Form.Item>
                        )}
                        <Form.Item label="商户API证书" extra="调用微信商户接口时需要用到的API证书，文件名称一般为apiclient_cert.pem，具体操作请参考教程">
                            <CertUpload type={1} uploaded={certificate}
                                        fileName="apiclient_cert.pem"
                                        onDone={() => form.setFieldValue('wechatPayCertificate', 1)}/>
                        </Form.Item>
                        <Form.Item label="商户API证书密钥" extra="调用微信商户接口时需要用到的API证书密钥，文件名称一般为apiclient_key.pem，具体操作请参考教程">
                            <CertUpload type={2} uploaded={privateKey}
                                        fileName="apiclient_key.pem"
                                        onDone={() => form.setFieldValue('wechatPayPrivateKey', 1)}/>
                        </Form.Item>
                        <Form.Item label="验证微信支付方式" name="wechatPayCheckType">
                            <Radio.Group options={[
                                {label: '平台证书', value: 1}, {label: '微信支付公钥', value: 2},
                            ]}/>
                        </Form.Item>
                        {Number(checkType) === 1 && (
                            <Form.Item label="平台证书"
                                       extra="调用微信商户接口时需要用到的平台证书,上传API证书后需要更新平台证书，具体操作请参考教程">
                                <Button type="primary" onClick={() => void generateCert()}>
                                    {platformCert ? '更新证书' : '生成证书'}
                                </Button>
                            </Form.Item>
                        )}
                        {Number(checkType) === 2 && (
                            <Form.Item label="微信支付公钥ID" name="wechatPayPublicKeyId" extra="请使用微信支付公钥ID">
                                <Input style={{maxWidth: 600}}/>
                            </Form.Item>
                        )}
                        {Number(checkType) === 2 && (
                            <Form.Item label="微信支付公钥文件"
                                       extra="调用微信商户接口时需要用到的公钥证书，文件名称一般为public.pem，具体操作请参考教程">
                                <CertUpload type={3} uploaded={publicKey}
                                            fileName="微信支付公钥文件（如：pub_key.pem）"
                                            onDone={() => form.setFieldValue('wechatPayPublicKey', 1)}/>
                            </Form.Item>
                        )}
                    </>
                )}
            </SettingSection>

            {Number(useWechat) === 1 && (
                <>
                    <SettingSection title="微信小程序支付">
                        <Form.Item label="微信小程序AppID" name="wechatMiniProgramAppId"
                                   extra="微信小程序公众平台->设置->开发设置中获取，开通小程序必填">
                            <Input style={{maxWidth: 600}}/>
                        </Form.Item>
                        <Form.Item label="微信小程序AppSecret" name="wechatMiniProgramSecret"
                                   extra="微信小程序公众平台->设置->开发设置中获取，开通小程序必填；编辑完成后，点击下方提交按钮确认修改，请确保填写正确的微信小程序AppSecret">
                            <SecretField title="微信小程序AppSecret"/>
                        </Form.Item>
                    </SettingSection>
                    <SettingSection title="微信APP支付">
                        <Form.Item label="应用APP ID" name="wechatPayAppId"
                                   extra="需开通微信开发者平台，创建APP应用（未开通Tigshop APP商城可忽略）">
                            <Input style={{maxWidth: 600}}/>
                        </Form.Item>
                        <Form.Item label="应用APP SECRET" name="wechatPayAppSecret"
                                   extra="需通微信开发者平台获取（未开通Tigshop APP商城可忽略）；编辑完成后，点击下方提交按钮确认修改，请确保填写正确的应用APP SECRET">
                            <SecretField title="应用APP SECRET"/>
                        </Form.Item>
                    </SettingSection>
                </>
            )}
        </PayForm>
    );
}

/** 支付宝（原版 Alipay.vue） */
function AlipayPane() {
    const [form] = Form.useForm<AliPayValues>();
    return (
        <PayForm<AliPayValues>
            form={form} fields={['useAlipay', 'alipayAppid', 'alipayMobileAppid', 'alipayRsaPrivateKey', 'alipayRsaPublicKey']}
            load={getAliPaySettings} save={saveAliPaySettings}
        >
            <SettingSection title="支付宝设置">
                <Form.Item label="是否开启" name="useAlipay" extra="是否开启支付宝支付，如关闭则不显示支付宝支付选项">
                    <Radio.Group options={OPEN_CLOSE}/>
                </Form.Item>
                <Form.Item label="应用私钥" name="alipayRsaPrivateKey"
                           extra="编辑完成后，点击下方提交按钮确认修改，请确保填写正确的应用私钥">
                    <SecretField title="应用私钥"/>
                </Form.Item>
                <Form.Item label="支付宝公钥" name="alipayRsaPublicKey"
                           extra="编辑完成后，点击下方提交按钮确认修改，请确保填写正确的支付宝公钥">
                    <SecretField title="支付宝公钥"/>
                </Form.Item>
            </SettingSection>
            <SettingSection title="网页应用支付">
                <Form.Item label="支付APPID" name="alipayAppid">
                    <Input style={{maxWidth: 600}}/>
                </Form.Item>
            </SettingSection>
            <SettingSection title="移动应用支付">
                <Form.Item label="支付APPID" name="alipayMobileAppid">
                    <Input style={{maxWidth: 600}}/>
                </Form.Item>
            </SettingSection>
        </PayForm>
    );
}

/** 货币下拉：对应原版 el-option value="0" label="不选择" + xxxCurrencyList */
function CurrencySelect({list, value, onChange}: {
    list?: CurrencyOption[]; value?: string; onChange?: (value: string) => void;
}) {
    return (
        <Select style={{width: 450}} value={value} onChange={onChange} options={[
            {value: '0', label: '不选择'},
            ...(list ?? []).map((item) => ({value: item.value, label: item.name})),
        ]}/>
    );
}

/** YaBandPay（原版 Yabanpay.vue） */
function YabanpayPane() {
    const [form] = Form.useForm<YabanPayValues>();
    const list = Form.useWatch('yabanpayCurrencyList', form);
    return (
        <PayForm<YabanPayValues>
            form={form}
            fields={['useYabanpay', 'useYabanpayWechat', 'useYabanpayAlipay', 'yabanpayCurrency', 'yabandpayUid', 'yabandpaySecretKey']}
            load={getYabanPaySettings} save={saveYabanPaySettings}
        >
            <SettingSection title="YaBandPay设置">
                <Form.Item label="是否开启" name="useYabanpay" extra="是否开启YaBandPay支付，如关闭则不显示YaBandPay支付选项">
                    <Radio.Group options={OPEN_CLOSE}/>
                </Form.Item>
                <Form.Item label="微信开启" name="useYabanpayWechat"
                           extra="是否开启YaBandPay微信支付，如关闭则不显示YaBandPay微信支付选项">
                    <Radio.Group options={OPEN_CLOSE}/>
                </Form.Item>
                <Form.Item label="支付宝开启" name="useYabanpayAlipay"
                           extra="是否开启YaBandPay支付宝支付，如关闭则不显示YaBandPay支付宝支付选项">
                    <Radio.Group options={OPEN_CLOSE}/>
                </Form.Item>
                <Form.Item label="货币" name="yabanpayCurrency"
                           extra="如果选择了默认国家，则会员在选择地址时默认会显示该国家下的省份或地区，不再显示国家选择（修改设置对已经添加的会员地址不生效）">
                    <CurrencySelect list={list}/>
                </Form.Item>
                <Form.Item label="YaBandPay UID" name="yabandpayUid">
                    <Input style={{maxWidth: 600}}/>
                </Form.Item>
                <Form.Item label="YaBandPay Secret Key" name="yabandpaySecretKey"
                           extra="编辑完成后，点击下方提交按钮确认修改，请确保填写正确的YaBandPay Secret Key">
                    <SecretField title="YaBandPay Secret Key"/>
                </Form.Item>
            </SettingSection>
        </PayForm>
    );
}

/** 线下支付（原版 Offline.vue，Editor 用富文本；此处用可编辑 HTML 文本框等价承载） */
function OfflinePane() {
    const [form] = Form.useForm<OfflinePayValues>();
    return (
        <PayForm<OfflinePayValues>
            form={form} fields={['useOffline', 'offlinePayBank', 'offlinePayCompany']}
            load={getOfflinePaySettings} save={saveOfflinePaySettings}
        >
            <SettingSection title="线下支付设置">
                <Form.Item label="是否开启" name="useOffline" extra="是否开启线下支付，如关闭则不显示线下支付选项">
                    <Radio.Group options={OPEN_CLOSE}/>
                </Form.Item>
                <Form.Item label="汇款说明">
                    <Tabs type="card" items={[
                        {
                            key: '1', label: '银行汇款',
                            children: <Form.Item name="offlinePayBank" noStyle>
                                <Input.TextArea rows={8} style={{maxWidth: 800}}/>
                            </Form.Item>,
                        },
                        {
                            key: '2', label: '企业汇款',
                            children: <Form.Item name="offlinePayCompany" noStyle>
                                <Input.TextArea rows={8} style={{maxWidth: 800}}/>
                            </Form.Item>,
                        },
                    ]}/>
                </Form.Item>
            </SettingSection>
        </PayForm>
    );
}

/** PayPal（原版 PayPal.vue） */
function PayPalPane() {
    const [form] = Form.useForm<PayPalValues>();
    const list = Form.useWatch('paypalCurrencyList', form);
    return (
        <PayForm<PayPalValues>
            form={form} fields={['usePaypal', 'paypalCurrency', 'paypalClientId', 'paypalSecret']}
            load={getPayPalSettings} save={savePayPalSettings}
        >
            <SettingSection title="PayPal支付设置">
                <Form.Item label="是否开启" name="usePaypal" extra="是否开启PayPal支付，如关闭则不显示PayPal支付选项">
                    <Radio.Group options={OPEN_CLOSE}/>
                </Form.Item>
                <Form.Item label="货币" name="paypalCurrency"
                           extra="如果选择了默认国家，则会员在选择地址时默认会显示该国家下的省份或地区，不再显示国家选择（修改设置对已经添加的会员地址不生效）">
                    <CurrencySelect list={list}/>
                </Form.Item>
                <Form.Item label="Client ID" name="paypalClientId">
                    <Input style={{maxWidth: 600}}/>
                </Form.Item>
                <Form.Item label="Secret" name="paypalSecret"
                           extra="编辑完成后，点击下方提交按钮确认修改，请确保填写正确的Secret">
                    <SecretField title="Secret"/>
                </Form.Item>
            </SettingSection>
        </PayForm>
    );
}

/** 云支付（原版 CloudPay.vue） */
function CloudPayPane() {
    const [form] = Form.useForm<YunPayValues>();
    return (
        <PayForm<YunPayValues>
            form={form} fields={['useYunpay', 'yunpayUid', 'yunpaySecretKey']}
            load={getYunPaySettings} save={saveYunPaySettings}
        >
            <SettingSection title="云支付设置">
                <Form.Item label="是否开启" name="useYunpay" extra="是否开启云支付，如关闭则不显示云支付选项">
                    <Radio.Group options={OPEN_CLOSE}/>
                </Form.Item>
                <Form.Item label="商户号" name="yunpayUid">
                    <Input style={{maxWidth: 600}}/>
                </Form.Item>
                <Form.Item label="商户秘钥" name="yunpaySecretKey"
                           extra="编辑完成后，点击下方提交按钮确认修改，请确保填写正确的商户秘钥">
                    <SecretField title="商户秘钥"/>
                </Form.Item>
            </SettingSection>
        </PayForm>
    );
}

/** 系统设置 → 支付设置：7 个 tab，与原版 Payment.vue 一致按当前 tab 渲染 */
export default function PaymentSettingsPage() {
    const [activeKey, setActiveKey] = useState('Base');
    return (
        <div className="setting-config-page">
            <ShopPage
                title="支付设置"
                description="基础支付、微信支付、支付宝、YaBandPay、线下支付、PayPal 与云支付"
                icon={<CreditCardOutlined/>}
            >
                <div style={{background: '#fff', borderRadius: 12, padding: '0 20px 16px', border: '1px solid #e8ecf2'}}>
                    <Tabs activeKey={activeKey} onChange={setActiveKey} items={TABS.map((tab) => ({key: tab.key, label: tab.label}))}/>
                </div>
                <div style={{height: 14}}/>
                {activeKey === 'Base' && <BasePane/>}
                {activeKey === 'Wechat' && <WechatPane/>}
                {activeKey === 'Alipay' && <AlipayPane/>}
                {activeKey === 'Yabanpay' && <YabanpayPane/>}
                {activeKey === 'Offline' && <OfflinePane/>}
                {activeKey === 'PayPal' && <PayPalPane/>}
                {activeKey === 'CloudPay' && <CloudPayPane/>}
            </ShopPage>
        </div>
    );
}
