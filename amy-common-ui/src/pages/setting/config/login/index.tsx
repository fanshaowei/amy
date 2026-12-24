import {LoginOutlined} from '@ant-design/icons';
import {
    getLoginSettings, saveLoginSettings, type LoginConfigValues,
} from '@/services/shop/systemSetting';
import {Form, Input, Radio} from 'antd';
import {ConfigFormPage, SecretField, SettingSection} from '../shared';

/** 原版 LoginSetting.vue 的 formState 字段（getConfigLogin / saveConfigLogin） */
const FIELDS = [
    'openEmailRegister', 'isOpenMobileAreaCode', 'usernamePrefix', 'openWechatRegister',
    'wechatRegisterBindPhone', 'openWechatOauth', 'googleLoginOn', 'googleClientId',
    'googleClientSecret', 'facebookLoginOn', 'facebookClientId', 'facebookClientSecret',
    'wechatAppId', 'wechatAppSecret', 'wechatServerUrl', 'wechatServerToken', 'wechatServerSecret',
];

const YES = [{label: '是', value: 1}, {label: '否', value: 0}];

/** 系统设置 → 登录设置：微信登录 / 邮箱登录 / 基础设置 */
export default function LoginSettingsPage() {
    const [form] = Form.useForm<LoginConfigValues>();
    const openWechatOauth = Form.useWatch('openWechatOauth', form);
    const openWechatRegister = Form.useWatch('openWechatRegister', form);

    /** 原版 changeopenWechatOauth：开关联动另外两项 */
    const changeOpenWechatOauth = (value: number) => {
        form.setFieldsValue({openWechatRegister: value, wechatRegisterBindPhone: value});
    };
    /** 原版 changeWechatRegister：开关联动绑定手机号 */
    const changeWechatRegister = (value: number) => {
        form.setFieldValue('wechatRegisterBindPhone', value);
    };

    return (
        <ConfigFormPage<LoginConfigValues>
            title="登录设置"
            description="微信授权登录、邮箱注册与账号基础设置"
            icon={<LoginOutlined/>}
            form={form}
            fields={FIELDS}
            labelWidth={160}
            permission="shop:systemLogin:edit"
            load={() => getLoginSettings()}
            save={(data) => saveLoginSettings(data)}
            reloadAfterSave={false}
        >
            <SettingSection title="微信登录">
                <Form.Item
                    label="开启公众号授权登录"
                    name="openWechatOauth"
                    extra="此项设置控制是否开启微信注册及注册绑定手机，若为否将不支持开启微信注册及注册绑定手机"
                >
                    <Radio.Group options={YES} onChange={(e) => changeOpenWechatOauth(e.target.value)}/>
                </Form.Item>

                {Number(openWechatOauth) === 1 && (
                    <Form.Item label=" " colon={false} className="setting-config-nested-item">
                        <div className="setting-config-nested" style={{width: 760}}>
                            <Form.Item label="微信APPID" name="wechatAppId"
                                       extra="请从微信公众号后台获取，链接：https://mp.weixin.qq.com">
                                <Input placeholder="请输入微信APPID" style={{maxWidth: 520}}/>
                            </Form.Item>
                            <Form.Item label="微信AppSecret" name="wechatAppSecret"
                                       extra="请从微信公众号后台获取，编辑完成后，点击下方提交按钮确认修改，请确保填写正确的微信AppSecret">
                                <SecretField title="微信AppSecret"/>
                            </Form.Item>
                            <Form.Item label="微信服务器Token" name="wechatServerToken"
                                       extra="请从微信公众号后台获取">
                                <Input placeholder="请输入微信服务器Token" style={{maxWidth: 520}}/>
                            </Form.Item>
                            <Form.Item label="微信服务器Secret" name="wechatServerSecret"
                                       extra="请从微信公众号后台获取，编辑完成后，点击下方提交按钮确认修改，请确保填写正确的微信服务器Secret">
                                <SecretField title="微信服务器Secret"/>
                            </Form.Item>
                        </div>
                    </Form.Item>
                )}

                <Form.Item
                    label="PC微信扫码登录"
                    name="openWechatRegister"
                    extra="如果选是，PC端将显示微信扫码登录，小程序端将显示一键登录"
                >
                    <Radio.Group
                        options={YES}
                        disabled={Number(openWechatOauth) === 0}
                        onChange={(e) => changeWechatRegister(e.target.value)}
                    />
                </Form.Item>
                <Form.Item
                    label="是否需要绑定手机号"
                    name="wechatRegisterBindPhone"
                    extra="如果选是在微信登录时需绑定手机号方可注册，便于全站统一账号；若选择否，则不需要绑定手机，直接注册但不利于账号管理"
                >
                    <Radio.Group
                        options={YES}
                        disabled={Number(openWechatOauth) === 0 || Number(openWechatRegister) === 0}
                    />
                </Form.Item>
            </SettingSection>

            <SettingSection title="邮箱登录">
                <Form.Item label="是否开启邮箱注册" name="openEmailRegister" extra="开启邮箱注册后，账号登录时可使用邮箱。">
                    <Radio.Group options={[{label: '开启', value: 1}, {label: '关闭', value: 0}]}/>
                </Form.Item>
            </SettingSection>

            <SettingSection title="基础设置">
                <Form.Item
                    label="手机是否选择区号"
                    name="isOpenMobileAreaCode"
                    extra="如果开启则会将区号存入数据库，请谨慎选择（开启后不建议关闭）。"
                >
                    <Radio.Group options={[{label: '开启', value: 1}, {label: '关闭', value: 0}]}/>
                </Form.Item>
                <Form.Item label="用户名前缀" name="usernamePrefix"
                           extra="仅用在自动注册生成username时有效，参考格式：Tigshop_">
                    <Input placeholder="可不填" style={{maxWidth: 520}}/>
                </Form.Item>
            </SettingSection>
        </ConfigFormPage>
    );
}
