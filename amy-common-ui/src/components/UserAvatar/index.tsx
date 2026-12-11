import {Avatar} from 'antd';
import type {AvatarProps} from 'antd';
import React, {useEffect, useState} from 'react';
import defaultAvatar from '@/assets/images/default-avatar.png';

/**
 * 用户头像：数据迁移后历史头像 key 可能已失效（404），
 * 统一在这里兜底到默认头像，避免右上角 / 个人中心 / 业务列表出现破图或留白。
 *
 * - src 为空或加载失败 → 展示本地默认头像（不依赖外部图床）；
 * - 默认头像本身异常 → 交给 antd Avatar 的 icon 兜底；
 * - src 变化（表格行复用等）时重置失败态，保证新头像能正常展示。
 */
const UserAvatar: React.FC<AvatarProps> = ({src, onError, ...rest}) => {
    const [failed, setFailed] = useState(false);

    useEffect(() => {
        setFailed(false);
    }, [src]);

    const displaySrc = !src || failed ? defaultAvatar : src;

    return (
        <Avatar
            {...rest}
            src={displaySrc}
            onError={() => {
                const result = onError?.();
                setFailed(true);
                // antd 约定返回 false 才是「不回退到 icon」，这里保持调用方语义
                return result !== false;
            }}
        />
    );
};

export default UserAvatar;
