import {UploadOutlined} from '@ant-design/icons';
import {App, Button, Image, Typography, Upload} from 'antd';
import {useState} from 'react';
import {uploadFile} from '@/services/common/file';

interface ImageUploadProps {
    /** 受控值：可直接展示的图片地址（提交前由 service 层还原成 key） */
    value?: string;
    onChange?: (url: string) => void;
    /** 预览框边长，px */
    size?: number;
    /** 预览填充方式：封面类用 cover，logo/透明图用 contain */
    fit?: 'cover' | 'contain';
    /** 空态文案 */
    emptyText?: string;
    /** 按钮下方提示（尺寸、格式等） */
    hint?: string;
    /** 是否提供「清除」按钮 */
    clearable?: boolean;
    /** 体积上限（MB），不传则不校验 */
    maxSizeMB?: number;
}

/**
 * 通用图片上传：左侧预览 + 右侧「上传 / 清除」+ 提示。
 * 支持 value/onChange，可直接放进 Form.Item / ProFormItem 受控使用。
 *
 * 上传失败不在这里弹提示 —— 全局 errorHandler 已按后端 msg 弹出，
 * 这里再弹一次会出现两条重复 toast（错因 + "上传失败"）。
 */
export function ImageUpload({
    value,
    onChange,
    size = 100,
    fit = 'cover',
    emptyText = '暂无图片',
    hint,
    clearable = false,
    maxSizeMB,
}: ImageUploadProps) {
    const {message} = App.useApp();
    const [uploading, setUploading] = useState(false);

    const handleUpload = async (file: File) => {
        if (maxSizeMB && file.size > maxSizeMB * 1024 * 1024) {
            message.error(`图片不能超过 ${maxSizeMB}MB`);
            return;
        }
        setUploading(true);
        try {
            const res = await uploadFile(file);
            onChange?.(res?.data?.url ?? '');
        } catch {
            // 吞掉即可（提示已由全局弹出）；不 rethrow 是为了避免 beforeUpload 里
            // `void handleUpload(...)` 产生 unhandled rejection
        } finally {
            setUploading(false);
        }
    };

    return (
        <div style={{display: 'flex', gap: 12, alignItems: 'flex-start'}}>
            {value ? (
                <Image
                    width={size}
                    height={size}
                    src={value}
                    alt="图片预览"
                    style={{
                        objectFit: fit,
                        borderRadius: 6,
                        border: '1px solid #f0f0f0',
                        background: fit === 'contain' ? '#fafafa' : undefined,
                        flex: 'none',
                    }}
                />
            ) : (
                <div style={{
                    width: size,
                    height: size,
                    flex: 'none',
                    borderRadius: 6,
                    border: '1px dashed #d9d9d9',
                    background: '#fafafa',
                    color: '#bfbfbf',
                    fontSize: 12,
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                }}>{emptyText}</div>
            )}
            <div style={{flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 8}}>
                <div style={{display: 'flex', alignItems: 'center', gap: 8}}>
                    <Upload
                        accept="image/*"
                        showUploadList={false}
                        maxCount={1}
                        beforeUpload={(file) => {
                            // 返回 false 阻止 antd 自动上传，统一走 services/common/file 以免鉴权头不一致
                            void handleUpload(file);
                            return false;
                        }}
                    >
                        <Button icon={<UploadOutlined/>} loading={uploading}>
                            {value ? '重新上传' : '上传图片'}
                        </Button>
                    </Upload>
                    {clearable && value ? (
                        <Button danger type="text" onClick={() => onChange?.('')}>清除</Button>
                    ) : null}
                </div>
                {hint ? (
                    <Typography.Text type="secondary" style={{fontSize: 12}}>{hint}</Typography.Text>
                ) : null}
            </div>
        </div>
    );
}
