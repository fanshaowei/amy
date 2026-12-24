import {DeleteOutlined, PlusOutlined} from '@ant-design/icons';
import {Button, Input, InputNumber, Typography, theme as antdTheme} from 'antd';
import {ImageUpload} from '@/components/ImageUpload';
import type {ProductAttrGroup, ProductAttrItem, ProductAttrList, ProductAttributeRecord} from '@/services/shop/product';

type GroupKey = 'normal' | 'spe' | 'extra';

const ATTR_TYPES: Record<GroupKey, number> = {normal: 0, spe: 1, extra: 2};
const TYPE_KEYS: Record<number, GroupKey> = {0: 'normal', 1: 'spe', 2: 'extra'};

/** 规格 / 附加规格编辑器的区分色；商品属性跟随系统主题色 */
const TYPE_THEME: Record<number, {color: string; bg: string}> = {
    1: {color: '#fa8c16', bg: '#fff7e6'},
    2: {color: '#13c2c2', bg: '#e6fffb'},
};

/** 标签（属性名/规格名）与下方值的左对齐基准 */
const VALUE_INDENT = 120;

export interface AttrListState {
    normal: ProductAttrGroup[];
    spe: ProductAttrGroup[];
    extra: ProductAttrGroup[];
}

/** 商品详情返回的扁平 attr_list 还原为原版分组结构（normal/spe/extra） */
export function buildAttrListFromRows(rows?: ProductAttributeRecord[]): AttrListState {
    const result: AttrListState = {normal: [], spe: [], extra: []};
    (rows ?? []).forEach((row) => {
        const key = TYPE_KEYS[row.attrType ?? 0] ?? 'normal';
        const attrName = (row.attrName ?? '').trim();
        let group = result[key].find((g) => g.attrName === attrName);
        if (!group) {
            group = {attrName, attrList: []};
            result[key].push(group);
        }
        group.attrList!.push({
            attrType: ATTR_TYPES[key],
            attrName,
            attrValue: row.attrValue ?? '',
            ...(key === 'extra' ? {attrPrice: row.attrPrice ?? 0} : {}),
            ...(row.attrColor ? {attrColor: row.attrColor} : {}),
            ...(row.attrPic ? {attrPic: row.attrPic} : {}),
            ...(row.attrPicThumb ? {attrPicThumb: row.attrPicThumb} : {}),
        });
    });
    return result;
}

/** 校验编辑结果（每组需有名称、至少一个非空值，同组内名称不重复） */
export function validateAttrList(state: AttrListState): string | undefined {
    const checks: Array<{key: GroupKey; label: string}> = [
        {key: 'normal', label: '商品属性'},
        {key: 'spe', label: '规格'},
        {key: 'extra', label: '附加规格'},
    ];
    for (const {key, label} of checks) {
        const seen = new Set<string>();
        for (const group of state[key]) {
            const name = (group.attrName ?? '').trim();
            if (!name) return `请填写${label}名称`;
            if (seen.has(name)) return `${label}名称「${name}」重复`;
            seen.add(name);
            const hasValue = (group.attrList ?? []).some((item) => (item.attrValue ?? '').trim());
            if (!hasValue) return `请填写「${name}」的${label}值`;
        }
    }
    return undefined;
}

/** 提交前整理：去空格、补全 attrType/attrName、过滤空值 */
export function normalizeAttrList(state: AttrListState): ProductAttrList {
    const clean = (groups: ProductAttrGroup[], type: number): ProductAttrGroup[] =>
        groups
            .map((group) => {
                const attrName = (group.attrName ?? '').trim();
                const attrList: ProductAttrItem[] = (group.attrList ?? [])
                    .map((item) => {
                        const attrValue = (item.attrValue ?? '').trim();
                        return {
                            attrType: type,
                            attrName,
                            attrValue,
                            ...(type === 2 ? {attrPrice: item.attrPrice != null ? Number(item.attrPrice) : 0} : {}),
                            ...(item.attrColor ? {attrColor: item.attrColor} : {}),
                            ...(item.attrPic ? {attrPic: item.attrPic} : {}),
                            ...(item.attrPicThumb ? {attrPicThumb: item.attrPicThumb} : {}),
                        };
                    })
                    .filter((item) => item.attrValue !== '');
                return {attrName, attrList};
            })
            .filter((group) => group.attrName !== '' && (group.attrList?.length ?? 0) > 0);

    return {
        normal: clean(state.normal, ATTR_TYPES.normal),
        spe: clean(state.spe, ATTR_TYPES.spe),
        extra: clean(state.extra, ATTR_TYPES.extra),
    };
}

interface AttrListEditorProps {
    /** 0普通属性 1规格 2附加规格 */
    type: 0 | 1 | 2;
    value?: ProductAttrGroup[];
    onChange?: (next: ProductAttrGroup[]) => void;
    groupPlaceholder: string;
    valuePlaceholder: string;
    addGroupText: string;
    addValueText: string;
    emptyText: string;
    showPrice?: boolean;
    /** 规格第一组值可设置规格图片（对齐原版） */
    showImage?: boolean;
    hint?: string;
}

/** 商品属性/规格/附加规格编辑区（对应 Tigshop Attr.vue 的三组编辑位置） */
export function AttrListEditor({
    type,
    value,
    onChange,
    groupPlaceholder,
    valuePlaceholder,
    addGroupText,
    addValueText,
    emptyText,
    showPrice = false,
    showImage = false,
    hint,
}: AttrListEditorProps) {
    const groups = value ?? [];
    const {token} = antdTheme.useToken();
    const theme = TYPE_THEME[type] ?? {color: token.colorPrimary, bg: token.colorPrimaryBg};
    const emit = (next: ProductAttrGroup[]) => onChange?.(next);

    const newValue = (attrName = ''): ProductAttrItem => ({
        attrType: type,
        attrName,
        attrValue: '',
        ...(showPrice ? {attrPrice: 0} : {}),
    });

    const updateGroup = (gi: number, patch: Partial<ProductAttrGroup>) => {
        emit(groups.map((g, i) => (i === gi ? {...g, ...patch} : g)));
    };

    const updateValue = (gi: number, vi: number, patch: Partial<ProductAttrItem>) => {
        emit(groups.map((g, i) => (i !== gi ? g : {
            ...g,
            attrList: (g.attrList ?? []).map((v, j) => (j === vi ? {...v, ...patch} : v)),
        })));
    };

    const addGroup = () => {
        emit([...groups, {attrName: '', attrList: [newValue()]}]);
    };

    const removeGroup = (gi: number) => {
        emit(groups.filter((_, i) => i !== gi));
    };

    const addValue = (gi: number) => {
        emit(groups.map((g, i) => (i === gi ? {...g, attrList: [...(g.attrList ?? []), newValue(g.attrName ?? '')]} : g)));
    };

    const removeValue = (gi: number, vi: number) => {
        emit(groups.map((g, i) => (i === gi ? {...g, attrList: (g.attrList ?? []).filter((_, j) => j !== vi)} : g)));
    };

    return (
        <div style={{
            border: '1px solid #e8ecf2',
            borderRadius: 8,
            padding: 12,
            background: '#fafbfd',
        }}>
            {groups.length === 0 ? (
                <div style={{
                    color: '#98a2b3',
                    fontSize: 13,
                    textAlign: 'center',
                    padding: '14px 0',
                    marginBottom: 10,
                    background: '#fff',
                    border: '1px dashed #dfe5ee',
                    borderRadius: 6,
                }}>{emptyText}</div>
            ) : null}
            {groups.map((group, gi) => {
                const values = group.attrList ?? [];
                const allowImg = showImage && gi === 0;
                return (
                    <div
                        key={gi}
                        style={{
                            border: '1px solid #e9edf3',
                            borderRadius: 8,
                            background: '#fff',
                            padding: '12px 14px',
                            marginBottom: 10,
                            boxShadow: '0 1px 2px rgba(15, 23, 42, 0.03)',
                        }}
                    >
                        <div style={{display: 'flex', alignItems: 'center', gap: 8, marginBottom: 10}}>
                            <span style={{
                                width: 20,
                                height: 20,
                                borderRadius: 6,
                                flex: 'none',
                                display: 'inline-flex',
                                alignItems: 'center',
                                justifyContent: 'center',
                                fontSize: 12,
                                fontWeight: 600,
                                color: theme.color,
                                background: theme.bg,
                            }}>{gi + 1}</span>
                            <span style={{width: 84, textAlign: 'right', flex: 'none', color: '#667085', fontSize: 13}}>
                                {type === 0 ? '属性名：' : type === 1 ? '规格名：' : '附加规格名：'}
                            </span>
                            <Input
                                value={group.attrName}
                                placeholder={groupPlaceholder}
                                maxLength={50}
                                style={{width: 340}}
                                onChange={(e) => updateGroup(gi, {attrName: e.target.value})}
                            />
                            <Button
                                type="text"
                                danger
                                size="small"
                                icon={<DeleteOutlined/>}
                                style={{marginLeft: 'auto'}}
                                onClick={() => removeGroup(gi)}
                            >删除</Button>
                        </div>
                        {values.map((item, vi) => (
                            <div
                                key={vi}
                                style={{
                                    display: 'flex',
                                    alignItems: 'flex-start',
                                    gap: 10,
                                    marginLeft: VALUE_INDENT,
                                    marginBottom: 8,
                                }}
                            >
                                <Input
                                    value={item.attrValue}
                                    placeholder={valuePlaceholder}
                                    maxLength={120}
                                    style={{width: allowImg ? 200 : 260}}
                                    onChange={(e) => updateValue(gi, vi, {attrValue: e.target.value})}
                                />
                                {allowImg ? (
                                    <ImageUpload
                                        size={36}
                                        emptyText="图"
                                        value={item.attrPic}
                                        onChange={(url) => updateValue(gi, vi, {attrPic: url, attrPicThumb: url})}
                                    />
                                ) : null}
                                {showPrice ? (
                                    <span style={{
                                        display: 'inline-flex',
                                        alignItems: 'center',
                                        gap: 6,
                                        whiteSpace: 'nowrap',
                                        color: '#667085',
                                        fontSize: 13,
                                    }}>
                                        附加金额：
                                        <InputNumber
                                            value={item.attrPrice}
                                            min={0}
                                            precision={2}
                                            style={{width: 130}}
                                            onChange={(val) => updateValue(gi, vi, {attrPrice: val == null ? 0 : Number(val)})}
                                        />
                                        元
                                    </span>
                                ) : null}
                                {values.length > 1 ? (
                                    <Button
                                        type="text"
                                        danger
                                        size="small"
                                        icon={<DeleteOutlined/>}
                                        onClick={() => removeValue(gi, vi)}
                                    />
                                ) : null}
                            </div>
                        ))}
                        <div style={{marginLeft: VALUE_INDENT, marginTop: 4}}>
                            <Button type="dashed" size="small" icon={<PlusOutlined/>} onClick={() => addValue(gi)}>
                                {addValueText}
                            </Button>
                            {allowImg && hint ? (
                                <Typography.Text
                                    type="secondary"
                                    style={{display: 'block', marginTop: 6, fontSize: 12}}
                                >
                                    {hint}
                                </Typography.Text>
                            ) : null}
                        </div>
                    </div>
                );
            })}
            <Button
                type="dashed"
                icon={<PlusOutlined/>}
                style={{width: '100%'}}
                onClick={addGroup}
            >{addGroupText}</Button>
        </div>
    );
}
