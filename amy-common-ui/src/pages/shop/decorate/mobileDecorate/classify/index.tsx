import {AppstoreOutlined} from '@ant-design/icons';
import {App, Button, Card, Spin, Typography} from 'antd';
import {useEffect, useState} from 'react';
import classify1 from '@/assets/classify/classify1.png';
import classify2 from '@/assets/classify/classify2.png';
import classify3 from '@/assets/classify/classify3.png';
import {PermissionButton} from '@/components/PermissionButton';
import {ShopPage} from '../../../ShopPage';
import {getCategoryDecorateSettings, saveCategoryDecorateSettings} from '@/services/shop/decorate';

/** 对齐原版 Classify.vue 的三种分类页样式 */
const PAGES = [
    {title: '样式1', img: classify1, value: 1},
    {title: '样式2', img: classify2, value: 2},
    {title: '样式3', img: classify3, value: 3},
];

export default function CategoryClassifyPage() {
    const {message} = App.useApp();
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [type, setType] = useState(1);

    const load = async () => {
        setLoading(true);
        try {
            const result = await getCategoryDecorateSettings();
            const value = Number(result?.productCategoryDecorateType ?? 1);
            setType(value >= 1 && value <= 3 ? value : 1);
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        void load();
    }, []);

    const save = async (nextType: number) => {
        setSaving(true);
        try {
            await saveCategoryDecorateSettings(nextType);
            message.success('保存成功');
            await load();
        } finally {
            setSaving(false);
        }
    };

    return (
        <ShopPage
            title="分类页"
            description="选择会员端商品分类页的页面样式，保存后立即生效"
            icon={<AppstoreOutlined/>}
        >
            <Spin spinning={loading}>
                <Card>
                    <Typography.Text strong>页面样式：</Typography.Text>
                    <div className="classify-list">
                        {PAGES.map((item) => (
                            <div
                                key={item.value}
                                className={`classify-item${type === item.value ? ' active' : ''}`}
                                onClick={() => setType(item.value)}
                            >
                                <img src={item.img} alt={item.title}/>
                                <div className="classify-title">{item.title}</div>
                            </div>
                        ))}
                    </div>
                    <div style={{marginTop: 24, display: 'flex', gap: 12}}>
                        <PermissionButton
                            permission="shop:categoryDecorate:edit"
                            type="primary"
                            loading={saving}
                            onClick={() => void save(type)}
                        >
                            保存
                        </PermissionButton>
                        <Button disabled={saving} onClick={() => void save(1)}>重置</Button>
                    </div>
                </Card>
            </Spin>
            <style>{`
                .classify-list { display: flex; flex-wrap: wrap; gap: 32px; margin-top: 20px; }
                .classify-item { width: 240px; text-align: center; cursor: pointer; }
                .classify-item img { width: 100%; border: 2px solid #eee; border-radius: 10px; box-sizing: border-box; transition: border-color .2s; }
                .classify-item.active img { border-color: #1677ff; }
                .classify-item.active .classify-title { color: #1677ff; }
                .classify-title { margin-top: 10px; color: #666; }
            `}</style>
        </ShopPage>
    );
}
