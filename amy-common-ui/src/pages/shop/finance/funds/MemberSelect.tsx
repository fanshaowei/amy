import {Select} from 'antd';
import {useRef, useState} from 'react';
import {searchUsers} from '@/services/shop/user';

interface MemberSelectProps {
    value?: number;
    onChange?: (value: number) => void;
    placeholder?: string;
}

/**
 * 会员选择器（对齐原版 SelectUser 远程搜索）
 * search 接口返回 {user_id, username, mobile, nickname}，同时兼容 userId。
 */
export function MemberSelect({value, onChange, placeholder}: MemberSelectProps) {
    const [options, setOptions] = useState<{label: string; value: number}[]>([]);
    const [loading, setLoading] = useState(false);
    const seq = useRef(0);

    const handleSearch = async (keyword: string) => {
        const current = ++seq.current;
        setLoading(true);
        try {
            const users = await searchUsers(keyword || '');
            if (current !== seq.current) return;
            const list = (users || []).map((u) => {
                const raw = u as unknown as Record<string, unknown>;
                const id = Number(raw.userId ?? raw.user_id ?? 0);
                const username = String(raw.username ?? '');
                const mobile = raw.mobile ? `（${raw.mobile}）` : '';
                return {label: `${username}${mobile}`, value: id};
            }).filter((item) => item.value > 0);
            setOptions(list);
        } catch {
            if (current === seq.current) setOptions([]);
        } finally {
            if (current === seq.current) setLoading(false);
        }
    };

    return (
        <Select
            showSearch
            allowClear
            value={value}
            placeholder={placeholder || '请选择会员'}
            filterOption={false}
            onSearch={handleSearch}
            onDropdownVisibleChange={(open) => {
                if (open && options.length === 0) void handleSearch('');
            }}
            onChange={(v) => onChange?.(v as number)}
            loading={loading}
            options={options}
            style={{width: '100%'}}
            notFoundContent={loading ? '搜索中...' : '请输入会员名称搜索'}
        />
    );
}
