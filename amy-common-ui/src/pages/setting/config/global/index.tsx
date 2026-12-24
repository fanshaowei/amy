import {GlobalOutlined} from '@ant-design/icons';
import {ImageUpload} from '@/components/ImageUpload';
import {getRegionTree, type RegionNode} from '@/services/shop/region';
import {
    getGlobalSettings, saveGlobalSettings, type CountryOption, type GlobalConfigValues,
} from '@/services/shop/systemSetting';
import {Cascader, Form, Image, Input, InputNumber, Radio, Select} from 'antd';
import {useEffect, useState} from 'react';
import {ConfigFormPage, SecretField, SettingSection} from '../shared';

/** 原版 GlobalSetting.vue 的 formState 字段（getConfigGlobal / saveConfigGlobal） */
const FIELDS = [
    'layout', 'navTheme', 'primaryColor', 'adminLightLogo', 'versionInfoHidden',
    'pcDomain', 'h5Domain', 'adminDomain', 'uploadMaxSize', 'autoRedirect',
    'shopTitle', 'shopTitleSuffix', 'shopKeywords', 'shopDesc', 'defaultAvatar', 'icoImg',
    'icoDefinedCss', 'storageType', 'storageSaveFullPath', 'storageLocalUrl', 'storageOssUrl',
    'storageOssAccessKeyId', 'storageOssAccessKeySecret', 'storageOssBucket', 'storageOssRegion',
    'storageCosUrl', 'storageCosSecretId', 'storageCosSecretKey', 'storageCosBucket',
    'storageCosRegion', 'langOn', 'langType', 'defaultCountry', 'langVolcengineAccessKey',
    'langVolcengineSecret', 'msgHackWord', 'isOpenPscws', 'shopDefaultRegions', 'searchKeywords',
];

const YES_NO = [{label: '开启', value: 1}, {label: '关闭', value: 0}];

/** 原版 validateDomain：允许带协议头的域名，不能以 / 结尾 */
const domainValidator = (_: unknown, value?: string) => {
    if (!value) return Promise.resolve();
    const urlPattern = /^(https?:\/\/)?([\da-z.-]+)\.([a-z.]{2,6})([/\w .-]*)*\/?$/;
    if (!urlPattern.test(value)) return Promise.reject(new Error('请输入正确的域名格式'));
    if (value.endsWith('/')) return Promise.reject(new Error('域名不能以斜杠 / 结尾'));
    return Promise.resolve();
};

/** 原版 validateUrl：图片访问域名结尾必须带斜杠 / */
const urlValidator = (_: unknown, value?: string) => {
    if (!value) return Promise.resolve();
    if (value.endsWith('/') || value.endsWith('\\')) return Promise.resolve();
    return Promise.reject(new Error('图片访问域名结尾必须带斜杠 /'));
};

/** 原版 shopDefaultRegions.split(",").map(Number)，兼容库里的 JSON 数组串 */
const parseRegions = (value: unknown): number[] => {
    if (Array.isArray(value)) return value.map(Number);
    if (typeof value !== 'string' || !value) return [];
    return value.replace(/[\[\]\s]/g, '').split(',').filter(Boolean).map(Number);
};

interface CascaderOption {
    value: number;
    label: string;
    children?: CascaderOption[];
}

/** region 树 → Cascader options */
const toCascaderOptions = (nodes: RegionNode[] = []): CascaderOption[] =>
    nodes.map((node) => ({
        value: node.regionId,
        label: node.regionName,
        children: node.children ? toCascaderOptions(node.children) : undefined,
    }));

/** 系统设置 → 全局设置：后台风格 / SEO / 域名 / 上传 / 搜索 / 地区 / 存储 */
export default function GlobalSettingsPage() {
    const [form] = Form.useForm<GlobalConfigValues>();
    const [countries, setCountries] = useState<CountryOption[]>([]);
    const [regionOptions, setRegionOptions] = useState<CascaderOption[]>([]);
    const storageType = Form.useWatch('storageType', form);
    const adminLightLogo = Form.useWatch('adminLightLogo', form);

    useEffect(() => {
        void getGlobalSettings().then((data) => setCountries(data.countries ?? [])).catch(() => setCountries([]));
        void getRegionTree().then((tree) => setRegionOptions(toCascaderOptions(tree))).catch(() => setRegionOptions([]));
    }, []);

    return (
        <ConfigFormPage<GlobalConfigValues>
            title="全局设置"
            description="后台风格、SEO、域名、上传、搜索、地区与存储设置"
            icon={<GlobalOutlined/>}
            form={form}
            fields={FIELDS}
            labelWidth={140}
            permission="shop:systemGlobal:edit"
            load={() => getGlobalSettings() as Promise<Partial<GlobalConfigValues>>}
            normalize={(raw) => ({...raw, shopDefaultRegions: parseRegions(raw.shopDefaultRegions)})}
            save={(data) => saveGlobalSettings({
                ...data,
                shopDefaultRegions: Array.isArray(data.shopDefaultRegions)
                    ? data.shopDefaultRegions.join(',') : data.shopDefaultRegions,
            })}
        >
            <SettingSection title="后台风格">
                <Form.Item
                    label="外观"
                    name="navTheme"
                    extra="后台系统整体风格切换，点击可切换浅色风格或深色风格。(点击保存后生效)"
                >
                    <Radio.Group options={[{label: '浅色风格', value: 'light'}, {label: '深色风格', value: 'dark'}]}/>
                </Form.Item>
                <Form.Item
                    label="导航模式"
                    name="layout"
                    extra="后台系统导航框架切换，点击可切换侧边菜单或顶部菜单。(点击保存后生效)"
                >
                    <Radio.Group options={[{label: '侧边菜单布局', value: 'default'}, {label: '顶部菜单布局', value: 'topMenu'}]}/>
                </Form.Item>
                <Form.Item label="主题色" name="primaryColor">
                    <Radio.Group options={[{label: '蓝色', value: 'blue'}]}/>
                </Form.Item>
                <Form.Item
                    label="后台LOGO"
                    name="adminLightLogo"
                    extra="建议宽度200px，高度40px，格式为png、jpg、jpeg (点击保存后生效)"
                >
                    <ImageUpload size={120} fit="contain" clearable hint="后台LOGO"/>
                </Form.Item>
                {adminLightLogo ? <Form.Item label=" " colon={false}><Image src={adminLightLogo} style={{maxHeight: 40}}/></Form.Item> : null}
                <Form.Item
                    label="是否隐藏版本号"
                    name="versionInfoHidden"
                    extra="如果选是，则隐藏底部版本号信息。(点击保存后生效)"
                >
                    <Radio.Group options={[{label: '是', value: 1}, {label: '否', value: 0}]}/>
                </Form.Item>
            </SettingSection>

            <SettingSection title="SEO设置">
                <Form.Item
                    label="SEO标题后缀"
                    name="shopTitleSuffix"
                    extra="该后缀将显示在浏览器的标题栏，与SEO有关，建议长度不要超过20字符，效果如：'购物车 - Tig商城'"
                >
                    <Input style={{maxWidth: 600}}/>
                </Form.Item>
                <Form.Item label="首页SEO标题" name="shopTitle" extra="商城首页的完整标题（不带后缀）">
                    <Input style={{maxWidth: 600}}/>
                </Form.Item>
                <Form.Item
                    label="首页SEO关键词"
                    name="shopKeywords"
                    extra="首页关键词，该设置与SEO有关，建议不要超过10个关键词（输入完请按回车键确认）"
                >
                    <Input style={{maxWidth: 600}}/>
                </Form.Item>
                <Form.Item label="首页SEO描述" name="shopDesc" extra="首页描述，该设置与SEO有关，建议长度不要超过50字符">
                    <Input style={{maxWidth: 600}}/>
                </Form.Item>
                <Form.Item label="ico图标上传" name="icoImg" extra="推荐使用高清128*128像素，格式为png或ico">
                    <ImageUpload size={96} fit="contain" clearable/>
                </Form.Item>
                <Form.Item label="会员默认头像" name="defaultAvatar" extra="请上传1:1的200*200像素以内的图片">
                    <ImageUpload size={96} fit="cover" clearable/>
                </Form.Item>
            </SettingSection>

            <SettingSection title="域名设置">
                <Form.Item
                    label="PC客户端域名"
                    name="pcDomain"
                    rules={[{validator: domainValidator}]}
                    extra="格式参考：https://www.tigshop.com，填写后查看商城或查看商品默认跳PC端，不填则默认跳转环境解析的域名"
                >
                    <Input maxLength={40} style={{maxWidth: 600}}/>
                </Form.Item>
                <Form.Item
                    label="H5客户端域名"
                    name="h5Domain"
                    rules={[{validator: domainValidator}]}
                    extra="格式参考：https://m.tigshop.com，填写后查看商城或查看商品默认跳H5端，不填则默认跳转到PC端"
                >
                    <Input maxLength={40} style={{maxWidth: 600}}/>
                </Form.Item>
                <Form.Item
                    label="自动跳转H5"
                    name="autoRedirect"
                    extra="如果开启，且配置了H5端域名，移动设备打开PC客户端则会自动跳转到H5端域名"
                >
                    <Radio.Group options={YES_NO}/>
                </Form.Item>
                <Form.Item
                    label="管理员后台域名"
                    name="adminDomain"
                    rules={[{validator: domainValidator}]}
                    extra="格式参考：https://admin.tigshop.com，填写后默认跳后台管理端，不填则默认跳转环境解析的域名"
                >
                    <Input maxLength={40} style={{maxWidth: 600}}/>
                </Form.Item>
            </SettingSection>

            <SettingSection title="上传设置">
                <Form.Item label="视频上传大小设置" name="uploadMaxSize" extra="单位：MB，默认100MB，上传视频大小限制。">
                    <InputNumber min={0} addonAfter="MB" style={{width: 200}}/>
                </Form.Item>
            </SettingSection>

            <SettingSection title="搜索设置">
                <Form.Item
                    label="搜索热门关键字"
                    name="searchKeywords"
                    extra="头部搜索框下方显示的搜索关键字,请用半角逗号(,)分隔多个关键字；颜色加亮请用b标签包含"
                >
                    <Input style={{maxWidth: 600}}/>
                </Form.Item>
                <Form.Item label="搜索敏感词屏蔽" name="msgHackWord" extra="设置后留言中出现的字符会提示非法，请用“,”号隔开，">
                    <Input style={{maxWidth: 600}}/>
                </Form.Item>
                <Form.Item
                    label="搜索分词"
                    name="isOpenPscws"
                    extra="开启后将自动分词，比如：儿童机器人，分拆分为：儿童、机器人（会降低搜索结果精准度）"
                >
                    <Radio.Group options={YES_NO}/>
                </Form.Item>
            </SettingSection>

            <SettingSection title="地区设置">
                <Form.Item
                    label="商城默认地区"
                    name="shopDefaultRegions"
                    extra="此地区会在系统未判断出用户IP所在地域时，默认定位地区（仅影响PC端右上角送货地址）"
                >
                    <Cascader options={regionOptions} style={{width: 300}} changeOnSelect placeholder="请选择地区"/>
                </Form.Item>
                <Form.Item
                    label="默认国家"
                    name="defaultCountry"
                    extra="如果选择了默认国家，则会员在选择地址时默认会显示该国家下的省份或地区，不再显示国家选择（修改设置对已经添加的会员地址不生效）"
                >
                    <Select style={{width: 300}} options={[
                        {value: 0, label: '不选择'},
                        ...countries.map((item) => ({value: item.regionId, label: item.regionName})),
                    ]}/>
                </Form.Item>
                <Form.Item
                    label="自定义ico图标库"
                    name="icoDefinedCss"
                    extra="自定义ico图标库，前往http://iconfont.cn添加，按Tigshop教程操作，这里只需填写如：https//at.alicdn.com/t/font_400590_y7t88bzlwhskbj4i.css；您也可以下载至本地服务器，只需填写能访问到iconfont的完整域名和存放路径"
                >
                    <Input style={{maxWidth: 600}}/>
                </Form.Item>
            </SettingSection>

            <SettingSection title="存储设置">
                <Form.Item
                    label="存储类型"
                    name="storageType"
                    extra="开启云存储后，图片会直接通过接口上传至指定云存储，不会再保存在本地。"
                >
                    <Radio.Group options={[
                        {label: '本地存储', value: 0},
                        {label: '阿里云OSS存储', value: 1},
                        {label: '腾讯云COS存储', value: 2},
                    ]}/>
                </Form.Item>
                {Number(storageType) === 0 && (
                    <Form.Item label="图片访问域名" name="storageLocalUrl" rules={[{validator: urlValidator}]}
                               extra="参考格式： https://oss.tigshop.com/">
                        <Input style={{maxWidth: 600}}/>
                    </Form.Item>
                )}
                {Number(storageType) === 1 && (
                    <Form.Item label="图片访问域名" name="storageOssUrl" rules={[{validator: urlValidator}]}
                               extra="参考格式： https://oss.tigshop.com/">
                        <Input style={{maxWidth: 600}}/>
                    </Form.Item>
                )}
                {Number(storageType) === 2 && (
                    <Form.Item label="图片访问域名" name="storageCosUrl" rules={[{validator: urlValidator}]}
                               extra="参考格式： https://oss.tigshop.com/">
                        <Input style={{maxWidth: 600}}/>
                    </Form.Item>
                )}
                {Number(storageType) === 1 && (
                    <>
                        <Form.Item label="AccessKeyId" name="storageOssAccessKeyId">
                            <Input style={{maxWidth: 600}}/>
                        </Form.Item>
                        <Form.Item
                            label="AccessKeySecret"
                            name="storageOssAccessKeySecret"
                            extra="编辑完成后，点击下方提交按钮确认修改，请确保填写正确的AccessKeySecret"
                        >
                            <SecretField title="AccessKeySecret"/>
                        </Form.Item>
                        <Form.Item label="空间名称" name="storageOssBucket">
                            <Input style={{maxWidth: 600}}/>
                        </Form.Item>
                        <Form.Item label="空间地域节点" name="storageOssRegion">
                            <Input style={{maxWidth: 600}}/>
                        </Form.Item>
                    </>
                )}
                {Number(storageType) === 2 && (
                    <>
                        <Form.Item label="SecretId" name="storageCosSecretId">
                            <Input style={{maxWidth: 600}}/>
                        </Form.Item>
                        <Form.Item label="KeySecret" name="storageCosSecretKey">
                            <Input.TextArea rows={3} style={{maxWidth: 600}}/>
                        </Form.Item>
                        <Form.Item label="空间名称" name="storageCosBucket">
                            <Input style={{maxWidth: 600}}/>
                        </Form.Item>
                        <Form.Item label="空间地域节点" name="storageCosRegion">
                            <Input style={{maxWidth: 600}}/>
                        </Form.Item>
                    </>
                )}
            </SettingSection>
        </ConfigFormPage>
    );
}
