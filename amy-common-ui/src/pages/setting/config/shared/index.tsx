import {ReloadOutlined} from '@ant-design/icons';
import {PermissionButton} from '@/components/PermissionButton';
import {ShopPage} from '@/pages/shop/ShopPage';
import {App, Button, Form, Input, Modal, Spin, Typography} from 'antd';
import type {FormInstance} from 'antd';
import type {ReactNode} from 'react';
import {useEffect, useState} from 'react';
import './index.less';

/** 分区卡片：灰底标题条 + 主题色竖条，与原版 content_wrapper / title 对应 */
export function SettingSection({title, children}: {title: string; children: ReactNode}) {
    return (
        <section className="setting-config-section">
            <div className="setting-config-section__head">
                <span className="setting-config-section__bar"/>
                <span className="setting-config-section__title">{title}</span>
            </div>
            <div className="setting-config-section__body">{children}</div>
        </section>
    );
}

/**
 * 敏感字段编辑框，对齐原版 DialogForm(path=setting/config/src/EditSecret)：
 * 配置读取返回打码值，平时只展示文本，点「编辑」在弹窗里填新值，确认后写回表单，
 * 最终由底部「提交」按钮一起保存；未改动的值原样提交，后端 dealFuzzyConfigData 会还原原文。
 */
export function SecretField({
    value, onChange, title, textarea = false,
}: {value?: string; onChange?: (value: string) => void; title: string; textarea?: boolean}) {
    const [open, setOpen] = useState(false);
    const [draft, setDraft] = useState('');
    const show = () => {
        setDraft(value ?? '');
        setOpen(true);
    };
    return (
        <div style={{display: 'flex', alignItems: 'center', gap: 10, maxWidth: 600}}>
            <Typography.Text ellipsis style={{maxWidth: 380, color: '#3d4554'}}>
                {value || ''}
            </Typography.Text>
            <Button type="link" onClick={show}>编辑</Button>
            <Modal
                title={title}
                open={open}
                onCancel={() => setOpen(false)}
                onOk={() => {
                    onChange?.(draft);
                    setOpen(false);
                }}
                okText="确认"
                cancelText="取消"
                destroyOnClose
            >
                <Typography.Paragraph type="secondary" style={{fontSize: 12}}>
                    编辑完成后，点击下方提交按钮确认修改，请确保填写正确的{title}
                </Typography.Paragraph>
                {textarea ? (
                    <Input.TextArea rows={4} value={draft} onChange={(e) => setDraft(e.target.value)}/>
                ) : (
                    <Input value={draft} onChange={(e) => setDraft(e.target.value)}/>
                )}
            </Modal>
        </div>
    );
}

/** 与原版 convertNullsToEmptyStrings 等价：null 值按空串展示 */
function nullToEmpty(value: unknown) {
    return value === null || value === undefined ? '' : value;
}

interface ConfigFormProps<T extends object> {
    form: FormInstance<T>;
    /** 提交时按此白名单裁剪，对齐原版各页面的 formState 字段 */
    fields: readonly string[];
    load: () => Promise<Partial<T>>;
    save: (data: Record<string, unknown>) => Promise<unknown>;
    /** 读取后、写入表单前的字段转换（如字符串数字转 number） */
    normalize?: (raw: Record<string, unknown>) => Record<string, unknown>;
    /** 表单 label 宽度，与原版 el-form label-width 对应 */
    labelWidth?: number;
    /** 底部保存按钮的权限点 */
    permission?: string;
    /** 保存成功后是否重新读取（原版部分页面保存后不重读） */
    reloadAfterSave?: boolean;
    children: ReactNode;
}

/**
 * 配置表单外壳：读取 → 填充 → 校验 → 提交 → 重新读取。
 * 对应原版各 Settings.vue / payment/src/*.vue 的 loadFilter + onSubmit + 底部「提 交」按钮
 * （项目内统一为「保存设置」）。支付设置的 7 个 tab 直接复用本组件，不带 ShopPage 外层。
 */
export function ConfigForm<T extends object>({
    form, fields, load, save, normalize, labelWidth = 150,
    permission = 'shop:settingConfig:edit', reloadAfterSave = true, children,
}: ConfigFormProps<T>) {
    const {message} = App.useApp();
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);

    const read = async () => {
        setLoading(true);
        try {
            const raw = await load();
            const plain: Record<string, unknown> = {};
            Object.entries(raw ?? {}).forEach(([key, value]) => {
                plain[key] = nullToEmpty(value);
            });
            form.setFieldsValue((normalize ? normalize(plain) : plain) as never);
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        void read();
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []);

    const handleFinish = async (values: Record<string, unknown>) => {
        const payload: Record<string, unknown> = {};
        for (const key of fields) {
            const value = values[key];
            if (value !== undefined && value !== null) payload[key] = value;
        }
        setSaving(true);
        try {
            await save(payload);
            message.success('修改成功');
            if (reloadAfterSave) await read();
        } finally {
            setSaving(false);
        }
    };

    return (
        <Spin spinning={loading}>
            <Form
                form={form}
                className="setting-config-form"
                layout="horizontal"
                labelCol={{flex: `${labelWidth}px`}}
                wrapperCol={{flex: '1 1 0'}}
                labelWrap
                requiredMark={false}
                onFinish={(values) => void handleFinish(values as Record<string, unknown>)}
            >
                {children}

                <div className="setting-config-footer">
                    <PermissionButton
                        permission={permission}
                        type="primary"
                        htmlType="submit"
                        loading={saving}
                    >
                        保存设置
                    </PermissionButton>
                    <Button
                        icon={<ReloadOutlined/>}
                        disabled={saving || loading}
                        onClick={() => void read()}
                    >
                        重新读取
                    </Button>
                    <Typography.Text className="setting-config-footer__hint">
                        保存后立即生效，写入系统配置项（config）
                    </Typography.Text>
                </div>
            </Form>
        </Spin>
    );
}

interface ConfigFormPageProps<T extends object> extends ConfigFormProps<T> {
    title: string;
    description: string;
    icon?: ReactNode;
}

/** 带统一页面标题外壳的配置表单页（商城设置 / 全局设置 / 登录设置） */
export function ConfigFormPage<T extends object>({title, description, icon, ...formProps}: ConfigFormPageProps<T>) {
    return (
        <div className="setting-config-page">
            <ShopPage title={title} description={description} icon={icon}>
                <ConfigForm<T> {...formProps} />
            </ShopPage>
        </div>
    );
}
