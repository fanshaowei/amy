import {Empty, theme as antdTheme} from 'antd';
import type {ReactNode} from 'react';

/** 商城详情抽屉分区卡片：灰底标题条 + 主题色竖条 + 计数徽标 */
export function DetailSection({
    title,
    description,
    count,
    children,
}: {
    title: string;
    description?: string;
    count?: number;
    children: ReactNode;
}) {
    const {token} = antdTheme.useToken();
    return (
        <section style={{
            marginBottom: 16,
            background: '#fff',
            border: '1px solid #e8ecf2',
            borderRadius: 10,
            boxShadow: '0 1px 2px rgba(15, 23, 42, 0.04)',
            overflow: 'hidden',
        }}>
            <div style={{
                display: 'flex',
                alignItems: 'center',
                gap: 8,
                padding: '12px 20px',
                background: '#f7f9fc',
                borderBottom: '1px solid #eef1f5',
            }}>
                <span style={{width: 3, height: 14, borderRadius: 2, background: token.colorPrimary, flex: 'none'}}/>
                <span style={{fontSize: 14, fontWeight: 600, color: '#1f2329'}}>{title}</span>
                {count != null ? (
                    <span style={{
                        fontSize: 12,
                        color: '#8c95a3',
                        background: '#eef1f5',
                        borderRadius: 10,
                        padding: '0 8px',
                        lineHeight: '18px',
                    }}>{count}</span>
                ) : null}
                {description ? <span style={{fontSize: 12, color: '#8c95a3', marginLeft: 4}}>{description}</span> : null}
            </div>
            <div style={{padding: 18}}>{children}</div>
        </section>
    );
}

export interface DetailInfoItem {
    label: string;
    value?: ReactNode;
    /** 占满整行 */
    span?: boolean;
}

/** 详情信息两列 label/value 网格 */
export function DetailInfoGrid({items}: {items: DetailInfoItem[]}) {
    if (!items.length) return <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无信息" style={{margin: '4px 0'}}/>;
    return (
        <div style={{display: 'grid', gridTemplateColumns: 'repeat(2, minmax(0, 1fr))', gap: '14px 24px'}}>
            {items.map((info) => (
                <div
                    key={info.label}
                    style={{
                        display: 'flex',
                        flexDirection: 'column',
                        gap: 4,
                        minWidth: 0,
                        gridColumn: info.span ? '1 / -1' : undefined,
                        paddingBottom: 12,
                        borderBottom: '1px dashed #eef1f5',
                    }}
                >
                    <span style={{fontSize: 12, color: '#8c95a3'}}>{info.label}</span>
                    <span style={{
                        fontSize: 13,
                        color: '#1f2329',
                        lineHeight: 1.6,
                        wordBreak: 'break-all',
                        whiteSpace: 'pre-wrap',
                    }}>{info.value ?? '-'}</span>
                </div>
            ))}
        </div>
    );
}
