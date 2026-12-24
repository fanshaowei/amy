import {CarOutlined, DeleteOutlined, EditOutlined, EnvironmentOutlined, PlusOutlined} from '@ant-design/icons';
import {ProTable} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import {useAccess} from '@umijs/max';
import {
    App,
    Button,
    Cascader,
    Col,
    Drawer,
    Form,
    Input,
    InputNumber,
    Modal,
    Radio,
    Row,
    Select,
    Space,
    Spin,
    Switch,
    Table,
    Tag,
    theme,
    Tooltip,
    Typography
} from 'antd';
import type {TableColumnsType} from 'antd';
import type {CSSProperties, ReactNode} from 'react';
import {useCallback, useEffect, useMemo, useRef, useState} from 'react';
import {PermissionButton} from '@/components/PermissionButton';
import {getRegionTree} from '@/services/shop/region';
import type {RegionNode} from '@/services/shop/region';
import {
    batchDeleteShippingTpls,
    createShippingTpl,
    deleteShippingTpl,
    getShippingTplDetail,
    listShippingTpls,
    listShippingTypes,
    updateShippingTpl,
    updateShippingTplField
} from '@/services/shop/shipping';
import type {ShippingTplInfoRecord, ShippingTplPayload, ShippingTplRecord, ShippingTypeRecord} from '@/services/shop/shipping';
import {ShopPage} from '../../ShopPage';
import './index.less';

const PRICING_OPTIONS = [
    {label: '按件数', value: 1},
    {label: '按重量', value: 2},
];

const SHIPPING_TIME_OPTIONS = [
    '4小时内', '8小时内', '12小时内', '16小时内', '20小时内',
    '1天内', '2天内', '3天内', '4天内', '5天内', '7天内', '8天内',
    '10天内', '12天内', '15天内', '17天内', '20天内', '25天内', '30天内', '45天内',
].map((value) => ({label: value, value}));

const YES_NO_RADIOS = [
    {label: '是', value: 1},
    {label: '否', value: 0},
];

/** 地区数据 JSON：{"area_regions":[[省id,市id,...]],"area_region_names":["省/市名称"]} */
interface RegionDataObj {
    area_regions: number[][];
    area_region_names: string[];
}

function parseRegionData(raw?: ShippingTplInfoRecord['regionData'] | null): RegionDataObj {
    const empty: RegionDataObj = {area_regions: [], area_region_names: []};
    if (!raw) return empty;
    if (typeof raw === 'object') {
        return {
            area_regions: Array.isArray(raw.area_regions) ? raw.area_regions : [],
            area_region_names: Array.isArray(raw.area_region_names) ? raw.area_region_names : [],
        };
    }
    try {
        const parsed = JSON.parse(raw) as {area_regions?: unknown; area_region_names?: unknown};
        return {
            area_regions: Array.isArray(parsed?.area_regions) ? (parsed.area_regions as number[][]) : [],
            area_region_names: Array.isArray(parsed?.area_region_names) ? (parsed.area_region_names as string[]) : [],
        };
    } catch {
        return empty;
    }
}

let ruleSeq = 0;
const nextRuleKey = () => `rule-${++ruleSeq}`;

function toNumberOrUndefined(value: unknown): number | undefined {
    if (value === null || value === undefined || value === '') return undefined;
    const num = Number(value);
    return Number.isFinite(num) ? num : undefined;
}

interface RuleFormRow {
    key: string;
    shippingTypeId: number;
    isDefault: number;
    areaRegions: number[][];
    areaRegionNames: string[];
    startNumber?: number;
    startPrice?: number;
    addNumber?: number;
    addPrice?: number;
    freePrice?: number;
}

interface TypeRuleBlock {
    shippingTypeId: number;
    typeName: string;
    typeDesc?: string;
    enabled: boolean;
    defaultRule: RuleFormRow;
    areaRules: RuleFormRow[];
}

interface TplBaseValues {
    shippingTplName: string;
    shippingTime?: string;
    pricingType: number;
    isFree: number;
    isDefault: number;
    shopId: number;
}

const newRule = (shippingTypeId: number, isDefault: number): RuleFormRow => ({
    key: nextRuleKey(),
    shippingTypeId,
    isDefault,
    areaRegions: [],
    areaRegionNames: [],
    startNumber: 1,
    startPrice: undefined,
    addNumber: 1,
    addPrice: undefined,
    freePrice: undefined,
});

const infoToRule = (info: ShippingTplInfoRecord, shippingTypeId: number, isDefault: number): RuleFormRow => {
    const region = parseRegionData(info.regionData);
    return {
        key: nextRuleKey(),
        shippingTypeId,
        isDefault,
        areaRegions: region.area_regions,
        areaRegionNames: region.area_region_names,
        startNumber: toNumberOrUndefined(info.startNumber),
        startPrice: toNumberOrUndefined(info.startPrice),
        addNumber: toNumberOrUndefined(info.addNumber),
        addPrice: toNumberOrUndefined(info.addPrice),
        freePrice: toNumberOrUndefined(info.freePrice),
    };
};

/** 分区卡片：灰底标题条 + 主题色竖条，与商城编辑抽屉保持统一视觉 */
function FormSection({title, description, children}: {title: string; description?: string; children: ReactNode}) {
    return (
        <section className="tpl-section">
            <div className="tpl-section__head">
                <span className="tpl-section__bar"/>
                <span className="tpl-section__title">{title}</span>
                {description ? <span className="tpl-section__desc">{description}</span> : null}
            </div>
            <div className="tpl-section__body">{children}</div>
        </section>
    );
}

function validateRule(rule: RuleFormRow, label: string, pricingType: number): string | null {
    const measure = pricingType === 1 ? '件' : '重量';
    if (rule.startNumber == null || Number(rule.startNumber) <= 0) {
        return `${label}：请输入大于 0 的首${measure === '件' ? '件数' : '重量'}`;
    }
    if (rule.startPrice == null || Number(rule.startPrice) < 0) {
        return `${label}：请输入首费金额`;
    }
    if (rule.addNumber == null || Number(rule.addNumber) <= 0) {
        return `${label}：请输入大于 0 的续${measure === '件' ? '件数' : '重量'}`;
    }
    if (rule.addPrice == null || Number(rule.addPrice) < 0) {
        return `${label}：请输入续费金额`;
    }
    if (rule.freePrice != null && Number(rule.freePrice) < 0) {
        return `${label}：满免金额不能小于 0`;
    }
    return null;
}

export default function ShippingTplPage() {
    const {message, modal} = App.useApp();
    const {token} = theme.useToken();
    const access = useAccess();
    const actionRef = useRef<ActionType>();
    const [form] = Form.useForm<TplBaseValues>();
    const [selected, setSelected] = useState<React.Key[]>([]);

    const [open, setOpen] = useState(false);
    const [editingId, setEditingId] = useState<number | undefined>();
    const [loadingDetail, setLoadingDetail] = useState(false);
    const [saving, setSaving] = useState(false);

    const [shippingTypes, setShippingTypes] = useState<ShippingTypeRecord[]>([]);
    const [regionTree, setRegionTree] = useState<RegionNode[]>([]);
    const [types, setTypes] = useState<TypeRuleBlock[]>([]);

    const [picker, setPicker] = useState<{typeId: number; rowKey: string} | null>(null);
    const [pickerPaths, setPickerPaths] = useState<number[][]>([]);
    const [pickerNames, setPickerNames] = useState<string[]>([]);

    const isFree = Form.useWatch('isFree', form) ?? 0;
    const pricingType = Form.useWatch('pricingType', form) ?? 1;
    const watchName = Form.useWatch('shippingTplName', form);

    const canEditName = access.hasPermission('shop:shippingTpl:edit');
    const drawerVarStyle = {'--tpl-primary': token.colorPrimary} as CSSProperties;

    /** 页面初始化时预加载地区树与配送方式（失败时不阻塞列表） */
    useEffect(() => {
        let alive = true;
        void (async () => {
            try {
                const tree = await getRegionTree();
                if (alive) setRegionTree(Array.isArray(tree) ? tree : []);
            } catch {
                if (alive) setRegionTree([]);
            }
            try {
                const page = await listShippingTypes({page: 1, size: 100});
                if (alive) {
                    setShippingTypes((page.rows || []).filter((item) => item.shippingTypeId != null));
                }
            } catch {
                if (alive) setShippingTypes([]);
            }
        })();
        return () => {
            alive = false;
        };
    }, []);

    const fallbackTypes = useCallback((): Array<{shippingTypeId: number; shippingTypeName: string; shippingTypeDesc?: string}> => {
        if (shippingTypes.length) {
            return shippingTypes.map((item) => ({
                shippingTypeId: item.shippingTypeId as number,
                shippingTypeName: item.shippingTypeName,
                shippingTypeDesc: item.shippingTypeDesc,
            }));
        }
        return [{shippingTypeId: 1, shippingTypeName: '默认快递', shippingTypeDesc: '由合作快递公司配送'}];
    }, [shippingTypes]);

    /** 打开新增：默认启用第一种配送方式，其余可按需开启 */
    const openCreate = () => {
        setEditingId(undefined);
        const list = fallbackTypes();
        setTypes(list.map((item, index) => ({
            shippingTypeId: item.shippingTypeId,
            typeName: item.shippingTypeName,
            typeDesc: item.shippingTypeDesc,
            enabled: index === 0,
            defaultRule: newRule(item.shippingTypeId, 1),
            areaRules: [],
        })));
        form.resetFields();
        form.setFieldsValue({
            shippingTplName: '',
            shippingTime: undefined,
            pricingType: 1,
            isFree: 0,
            isDefault: 0,
            shopId: 0,
        });
        setOpen(true);
    };

    /** 打开编辑：按配送方式拆分默认运费与指定地区规则，地区数据解析为中文名称展示 */
    const openEdit = async (record: ShippingTplRecord) => {
        const id = record.shippingTplId;
        if (!id) return;
        setEditingId(id);
        setOpen(true);
        setLoadingDetail(true);
        try {
            const detail = await getShippingTplDetail(id);
            if (!detail) {
                message.warning('运费模板不存在');
                setOpen(false);
                return;
            }
            const infos = detail.shipping_tpl_info || [];
            const base = fallbackTypes();
            const knownIds = new Set(base.map((item) => item.shippingTypeId));
            const extraIds: number[] = [];
            infos.forEach((info) => {
                const typeId = info.shippingTypeId;
                if (typeId && typeId > 0 && !knownIds.has(typeId) && !extraIds.includes(typeId)) extraIds.push(typeId);
            });
            const ordered = [
                ...base.map((item) => ({id: item.shippingTypeId, name: item.shippingTypeName, desc: item.shippingTypeDesc})),
                ...extraIds.map((typeId) => ({id: typeId, name: `配送方式 ${typeId}`, desc: undefined as string | undefined})),
            ];

            const blocks: TypeRuleBlock[] = ordered.map((meta) => {
                const typeInfos = infos.filter((info) => (info.shippingTypeId ?? 0) === meta.id);
                const defInfo = typeInfos.find((info) => info.isDefault === 1);
                const areaRules = typeInfos
                    .filter((info) => info.isDefault !== 1)
                    .map((info) => infoToRule(info, meta.id, 0))
                    .filter((rule) => rule.areaRegions.length > 0 || rule.areaRegionNames.length > 0
                        || rule.startNumber != null || rule.startPrice != null || rule.addNumber != null
                        || rule.addPrice != null || rule.freePrice != null);
                return {
                    shippingTypeId: meta.id,
                    typeName: meta.name,
                    typeDesc: meta.desc,
                    enabled: Boolean(defInfo) || areaRules.length > 0,
                    defaultRule: defInfo ? infoToRule(defInfo, meta.id, 1) : newRule(meta.id, 1),
                    areaRules,
                };
            });

            setTypes(blocks);
            form.resetFields();
            form.setFieldsValue({
                shippingTplName: detail.shippingTplName || '',
                shippingTime: detail.shippingTime || undefined,
                pricingType: detail.pricingType ?? 1,
                isFree: detail.isFree ?? 0,
                isDefault: detail.isDefault ?? 0,
                shopId: detail.shopId ?? 0,
            });
        } catch (e) {
            message.error((e as Error)?.message || '加载运费模板失败');
            setOpen(false);
        } finally {
            setLoadingDetail(false);
        }
    };

    const patchType = (typeId: number, patch: Partial<Pick<TypeRuleBlock, 'enabled'>>) => {
        setTypes((prev) => prev.map((t) => (t.shippingTypeId === typeId ? {...t, ...patch} : t)));
    };

    const patchDefaultRule = (typeId: number, patch: Partial<RuleFormRow>) => {
        setTypes((prev) => prev.map((t) => (
            t.shippingTypeId === typeId ? {...t, defaultRule: {...t.defaultRule, ...patch}} : t
        )));
    };

    const patchAreaRule = (typeId: number, rowKey: string, patch: Partial<RuleFormRow>) => {
        setTypes((prev) => prev.map((t) => (
            t.shippingTypeId === typeId
                ? {...t, areaRules: t.areaRules.map((r) => (r.key === rowKey ? {...r, ...patch} : r))}
                : t
        )));
    };

    const addAreaRule = (typeId: number) => {
        setTypes((prev) => prev.map((t) => (
            t.shippingTypeId === typeId ? {...t, areaRules: [...t.areaRules, newRule(typeId, 0)]} : t
        )));
    };

    const removeAreaRule = (typeId: number, rowKey: string) => {
        setTypes((prev) => prev.map((t) => (
            t.shippingTypeId === typeId ? {...t, areaRules: t.areaRules.filter((r) => r.key !== rowKey)} : t
        )));
    };

    const openRegionPicker = (typeId: number, row: RuleFormRow) => {
        setPicker({typeId, rowKey: row.key});
        setPickerPaths(row.areaRegions || []);
        setPickerNames(row.areaRegionNames || []);
    };

    /** 选择地区时禁用同配送方式下其他规则已占用的地区 */
    const pickerOptions = useMemo<RegionNode[]>(() => {
        if (!picker) return [];
        const used = new Set<number>();
        const currentBlock = types.find((t) => t.shippingTypeId === picker.typeId);
        currentBlock?.areaRules.forEach((rule) => {
            if (rule.key === picker.rowKey) return;
            rule.areaRegions.forEach((path) => {
                const last = path[path.length - 1];
                if (last != null) used.add(Number(last));
            });
        });
        const mark = (nodes: RegionNode[]): RegionNode[] => nodes.map((node) => ({
            ...node,
            disabled: used.has(node.regionId),
            children: node.children ? mark(node.children) : undefined,
        }));
        return mark(regionTree);
    }, [picker, regionTree, types]);

    const confirmRegionPicker = () => {
        if (!picker) return;
        if (!pickerPaths.length) {
            message.warning('请至少选择一个地区');
            return;
        }
        patchAreaRule(picker.typeId, picker.rowKey, {
            areaRegions: pickerPaths,
            areaRegionNames: pickerNames,
        });
        setPicker(null);
    };

    const selectAllRegions = () => {
        const tops = pickerOptions.filter((node) => !node.disabled);
        setPickerPaths(tops.map((node) => [node.regionId]));
        setPickerNames(tops.map((node) => node.regionName));
    };

    const handleSubmit = async () => {
        let base: TplBaseValues;
        try {
            base = await form.validateFields();
        } catch {
            return;
        }
        const pricing = base.pricingType ?? 1;
        const freeFlag = base.isFree ?? 0;
        const infos: NonNullable<ShippingTplPayload['shipping_tpl_info']> = [];

        if (freeFlag === 0) {
            const enabledBlocks = types.filter((item) => item.enabled);
            if (!enabledBlocks.length) {
                message.warning('请至少启用一种运送方式');
                return;
            }
            for (const block of enabledBlocks) {
                const defError = validateRule(block.defaultRule, `「${block.typeName}」默认运费`, pricing);
                if (defError) {
                    message.warning(defError);
                    return;
                }
                infos.push({
                    shipping_type_id: block.shippingTypeId,
                    is_free: freeFlag,
                    is_default: 1,
                    region_data: JSON.stringify({area_regions: [], area_region_names: []}),
                    start_number: Number(block.defaultRule.startNumber ?? 0),
                    start_price: Number(block.defaultRule.startPrice ?? 0),
                    add_number: Number(block.defaultRule.addNumber ?? 0),
                    add_price: Number(block.defaultRule.addPrice ?? 0),
                    free_price: Number(block.defaultRule.freePrice ?? 0),
                    pricing_type: pricing,
                });
                for (const [i, rule] of block.areaRules.entries()) {
                    if (!rule) continue;
                    if (!rule.areaRegions.length || !rule.areaRegionNames.length) {
                        message.warning(`「${block.typeName}」第 ${i + 1} 条指定地区运费尚未选择地区`);
                        return;
                    }
                    const areaError = validateRule(rule, `「${block.typeName}」指定地区「${rule.areaRegionNames.join('、')}」`, pricing);
                    if (areaError) {
                        message.warning(areaError);
                        return;
                    }
                    infos.push({
                        shipping_type_id: block.shippingTypeId,
                        is_free: freeFlag,
                        is_default: 0,
                        region_data: JSON.stringify({
                            area_regions: rule.areaRegions,
                            area_region_names: rule.areaRegionNames,
                        }),
                        start_number: Number(rule.startNumber ?? 0),
                        start_price: Number(rule.startPrice ?? 0),
                        add_number: Number(rule.addNumber ?? 0),
                        add_price: Number(rule.addPrice ?? 0),
                        free_price: Number(rule.freePrice ?? 0),
                        pricing_type: pricing,
                    });
                }
            }
        }

        const payload: ShippingTplPayload = {
            shipping_tpl_id: editingId,
            shipping_tpl_name: base.shippingTplName.trim(),
            shipping_time: base.shippingTime || '',
            is_free: freeFlag,
            pricing_type: pricing,
            is_default: base.isDefault ?? 0,
            shop_id: base.shopId ?? 0,
            shipping_tpl_info: freeFlag === 1 ? [] : infos,
        };

        setSaving(true);
        try {
            if (editingId) {
                await updateShippingTpl(payload);
            } else {
                await createShippingTpl(payload);
            }
            message.success(editingId ? '运费模板已更新' : '运费模板已创建');
            setOpen(false);
            actionRef.current?.reload();
        } catch (e) {
            message.error((e as Error)?.message || '保存失败，请稍后重试');
        } finally {
            setSaving(false);
        }
    };

    const renderName = (record: ShippingTplRecord) => (
        <Typography.Text
            className="tpl-name-text"
            editable={canEditName ? {
                tooltip: '点击修改模板名称',
                maxLength: 30,
                enterIcon: null,
                onChange: async (next) => {
                    const value = next.trim();
                    if (!value) {
                        message.warning('模板名称不能为空');
                        actionRef.current?.reload();
                        return;
                    }
                    if (value === record.shippingTplName) return;
                    try {
                        await updateShippingTplField(record.shippingTplId!, 'shipping_tpl_name', value);
                        message.success('模板名称已更新');
                        actionRef.current?.reload();
                    } catch (e) {
                        message.error((e as Error)?.message || '修改失败');
                        actionRef.current?.reload();
                    }
                },
            } : false}
        >
            {record.shippingTplName || '-'}
        </Typography.Text>
    );

    const columns: ProColumns<ShippingTplRecord>[] = [
        {
            title: '关键词',
            dataIndex: 'keyword',
            hideInTable: true,
            fieldProps: {placeholder: '输入模板名称'},
        },
        {title: 'ID', dataIndex: 'shippingTplId', search: false, width: 70},
        {
            title: '模板名称',
            dataIndex: 'shippingTplName',
            search: false,
            width: 240,
            render: (_, record) => (
                <Space size={6} className="tpl-name-cell">
                    {renderName(record)}
                    {record.isDefault === 1 ? <Tag color="blue" bordered={false} className="tpl-tag">默认</Tag> : null}
                </Space>
            ),
        },
        {
            title: '是否包邮',
            dataIndex: 'isFree',
            search: false,
            width: 140,
            render: (_, record) => (
                record.isFree === 1
                    ? <Tag color="green" bordered={false} className="tpl-tag">卖家承担运费</Tag>
                    : <span className="tpl-muted-text">自定义运费</span>
            ),
        },
        {
            title: '计价方式',
            dataIndex: 'pricingType',
            search: false,
            width: 100,
            render: (_, record) => (
                record.pricingType === 2 ? '按重量' : '按件数'
            ),
        },
        {
            title: '发货时间',
            dataIndex: 'shippingTime',
            search: false,
            width: 130,
            render: (_, record) => record.shippingTime || '-',
        },
        {
            title: '默认模板',
            dataIndex: 'isDefault',
            search: false,
            width: 100,
            render: (_, record) => (
                <Switch
                    size="small"
                    checked={record.isDefault === 1}
                    onChange={async (checked) => {
                        try {
                            await updateShippingTplField(record.shippingTplId!, 'is_default', checked ? '1' : '0');
                            message.success(checked ? '已设为默认模板' : '已取消默认模板');
                        } finally {
                            actionRef.current?.reload();
                        }
                    }}
                />
            ),
        },
        {
            title: '操作',
            valueType: 'option',
            width: 150,
            fixed: 'right',
            render: (_, record) => [
                <PermissionButton key="edit" type="link" size="small" icon={<EditOutlined/>}
                                  permission="shop:shippingTpl:edit"
                                  onClick={() => void openEdit(record)}>编辑</PermissionButton>,
                <PermissionButton key="del" type="link" danger size="small" icon={<DeleteOutlined/>}
                                  permission="shop:shippingTpl:remove"
                                  onClick={() => modal.confirm({
                                      title: `确认删除运费模板「${record.shippingTplName || record.shippingTplId}」？`,
                                      content: '删除模板会同时删除其下全部运费明细规则。',
                                      okButtonProps: {danger: true},
                                      onOk: async () => {
                                          await deleteShippingTpl(record.shippingTplId!);
                                          message.success('删除成功');
                                          actionRef.current?.reload();
                                      },
                                  })}>删除</PermissionButton>,
            ],
        },
    ];

    const measureUnit = pricingType === 2 ? 'kg' : '件';
    const startTitle = pricingType === 2 ? '首重量(kg)' : '首件数(件)';
    const addTitle = pricingType === 2 ? '续重量(kg)' : '续件数(件)';

    const renderNumberInput = (
        value: number | undefined,
        onChange: (value: number | undefined) => void,
        opts?: {integer?: boolean; placeholder?: string; className?: string},
    ) => (
        <InputNumber
            className={opts?.className}
            value={value}
            onChange={(val) => onChange(toNumberOrUndefined(val))}
            min={0}
            precision={opts?.integer ? 0 : 2}
            controls={false}
            placeholder={opts?.placeholder ?? '0'}
        />
    );

    const areaColumns = (block: TypeRuleBlock): TableColumnsType<RuleFormRow> => [
        {
            title: '运送到',
            dataIndex: 'areaRegionNames',
            width: 260,
            render: (_, row) => (
                <div className="tpl-region-cell">
                    {row.areaRegionNames.length ? (
                        <Tooltip title={row.areaRegionNames.join('、')}>
                            <span className="tpl-region-names">{row.areaRegionNames.join('、')}</span>
                        </Tooltip>
                    ) : (
                        <span className="tpl-region-empty">未选择地区</span>
                    )}
                    <Button
                        type="link"
                        size="small"
                        icon={<EditOutlined/>}
                        className="tpl-region-edit"
                        onClick={() => openRegionPicker(block.shippingTypeId, row)}
                    >
                        {row.areaRegionNames.length ? '修改' : '选择'}
                    </Button>
                </div>
            ),
        },
        {
            title: startTitle,
            width: 108,
            render: (_, row) => renderNumberInput(
                row.startNumber,
                (val) => patchAreaRule(block.shippingTypeId, row.key, {startNumber: val}),
                {integer: pricingType === 1, className: 'tpl-table-num'},
            ),
        },
        {
            title: '首费(元)',
            width: 100,
            render: (_, row) => renderNumberInput(
                row.startPrice,
                (val) => patchAreaRule(block.shippingTypeId, row.key, {startPrice: val}),
                {className: 'tpl-table-num'},
            ),
        },
        {
            title: addTitle,
            width: 108,
            render: (_, row) => renderNumberInput(
                row.addNumber,
                (val) => patchAreaRule(block.shippingTypeId, row.key, {addNumber: val}),
                {integer: pricingType === 1, className: 'tpl-table-num'},
            ),
        },
        {
            title: '续费(元)',
            width: 100,
            render: (_, row) => renderNumberInput(
                row.addPrice,
                (val) => patchAreaRule(block.shippingTypeId, row.key, {addPrice: val}),
                {className: 'tpl-table-num'},
            ),
        },
        {
            title: '满免(元)',
            width: 100,
            render: (_, row) => renderNumberInput(
                row.freePrice,
                (val) => patchAreaRule(block.shippingTypeId, row.key, {freePrice: val}),
                {placeholder: '不限', className: 'tpl-table-num'},
            ),
        },
        {
            title: '操作',
            width: 64,
            render: (_, row) => (
                <Button
                    type="link"
                    danger
                    size="small"
                    className="tpl-area-del"
                    onClick={() => removeAreaRule(block.shippingTypeId, row.key)}
                >
                    删除
                </Button>
            ),
        },
    ];

    return (
        <ShopPage title="运费模板" description="按配送区域与计费方式配置运费规则" icon={<CarOutlined/>}>
            <div className="shipping-tpl-page">
                <ProTable<ShippingTplRecord>
                    rowKey="shippingTplId"
                    actionRef={actionRef}
                    columns={columns}
                    search={{labelWidth: 'auto'}}
                    scroll={{x: 960}}
                    rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                    request={async (params) => {
                        const {current, pageSize, ...query} = params;
                        const res = await listShippingTpls({
                            ...query,
                            keyword: String(query.keyword ?? '').trim() || undefined,
                            page: current,
                            size: pageSize,
                        });
                        return {data: res.rows, total: res.total, success: true};
                    }}
                    pagination={{showSizeChanger: true, showTotal: (total) => `共 ${total} 条`}}
                    toolBarRender={() => [
                        <PermissionButton key="add" type="primary" icon={<PlusOutlined/>}
                                          permission="shop:shippingTpl:add"
                                          onClick={openCreate}>新增运费模板</PermissionButton>,
                        <PermissionButton key="batch" danger icon={<DeleteOutlined/>}
                                          permission="shop:shippingTpl:remove" disabled={!selected.length}
                                          onClick={() => modal.confirm({
                                              title: `确认删除选中的 ${selected.length} 个运费模板？`,
                                              content: '将同时删除模板下的全部运费明细规则。',
                                              okButtonProps: {danger: true},
                                              onOk: async () => {
                                                  await batchDeleteShippingTpls(selected);
                                                  message.success('删除成功');
                                                  setSelected([]);
                                                  actionRef.current?.reload();
                                              },
                                          })}>批量删除{selected.length ? `(${selected.length})` : ''}</PermissionButton>,
                    ]}
                />
            </div>

            <Drawer
                title={editingId
                    ? (watchName ? `编辑运费模板「${watchName}」` : '编辑运费模板')
                    : '新增运费模板'}
                width={920}
                open={open}
                onClose={() => {
                    if (!saving) setOpen(false);
                }}
                forceRender
                className="shipping-tpl-drawer"
                footer={(
                    <div className="tpl-drawer-footer" style={drawerVarStyle}>
                        <Button onClick={() => setOpen(false)} disabled={saving}>取消</Button>
                        <PermissionButton
                            type="primary"
                            permission={editingId ? 'shop:shippingTpl:edit' : 'shop:shippingTpl:add'}
                            loading={saving}
                            onClick={() => void handleSubmit()}
                        >
                            {editingId ? '保存修改' : '创建模板'}
                        </PermissionButton>
                    </div>
                )}
            >
                <div className="tpl-drawer-body" style={drawerVarStyle}>
                    <Spin spinning={loadingDetail}>
                        <Form<TplBaseValues>
                            form={form}
                            layout="vertical"
                            requiredMark={false}
                            initialValues={{pricingType: 1, isFree: 0, isDefault: 0, shopId: 0}}
                        >
                            <FormSection title="基础信息">
                                <Row gutter={16}>
                                    <Col span={12}>
                                        <Form.Item
                                            name="shippingTplName"
                                            label="模板名称"
                                            rules={[{required: true, whitespace: true, message: '请输入模板名称'}]}
                                        >
                                            <Input maxLength={30} showCount placeholder="如：默认快递模板"/>
                                        </Form.Item>
                                    </Col>
                                    <Col span={12}>
                                        <Form.Item name="shippingTime" label="发货时间">
                                            <Select allowClear placeholder="请选择发货时间" options={SHIPPING_TIME_OPTIONS}/>
                                        </Form.Item>
                                    </Col>
                                </Row>
                                <Row gutter={16}>
                                    <Col span={12}>
                                        <Form.Item name="isDefault" label="是否默认" extra="同一店铺只能设置一个默认模板">
                                            <Radio.Group options={YES_NO_RADIOS}/>
                                        </Form.Item>
                                    </Col>
                                    <Col span={12}>
                                        <Form.Item name="isFree" label="是否包邮" extra="包邮模板不计算区域运费">
                                            <Radio.Group options={YES_NO_RADIOS}/>
                                        </Form.Item>
                                    </Col>
                                </Row>
                                <Form.Item name="shopId" hidden>
                                    <InputNumber/>
                                </Form.Item>
                            </FormSection>

                            {isFree === 1 ? (
                                <div className="tpl-free-tip">
                                    <span className="tpl-free-tip__dot"/>
                                    当前为包邮模板，买家下单不计算运费，无需配置计价方式与区域规则。
                                </div>
                            ) : (
                                <FormSection title="运费规则" description="未命中指定地区的订单按默认运费计算">
                                    <div className="tpl-pricing-row">
                                        <span className="tpl-field-label">计价方式</span>
                                        <Radio.Group
                                            value={pricingType}
                                            disabled={Boolean(editingId)}
                                            onChange={(e) => form.setFieldValue('pricingType', e.target.value)}
                                        >
                                            <Radio value={1}>按件数</Radio>
                                            <Radio value={2}>按重量</Radio>
                                        </Radio.Group>
                                        {editingId ? <span className="tpl-hint">编辑时不可切换计价方式</span> : null}
                                    </div>

                                    <div className="tpl-type-list">
                                        {types.map((block) => (
                                            <div
                                                key={block.shippingTypeId}
                                                className={`tpl-type-card${block.enabled ? '' : ' is-disabled'}`}
                                            >
                                                <div className="tpl-type-card__head">
                                                    <div className="tpl-type-card__title">
                                                        <span className="tpl-type-card__dot"/>
                                                        <span>{block.typeName}</span>
                                                        {block.typeDesc ? (
                                                            <span className="tpl-type-card__desc">{block.typeDesc}</span>
                                                        ) : null}
                                                    </div>
                                                    <Space size={8}>
                                                        <span className={`tpl-type-card__state${block.enabled ? ' is-on' : ''}`}>
                                                            {block.enabled ? '已启用' : '未启用'}
                                                        </span>
                                                        <Switch
                                                            size="small"
                                                            checked={block.enabled}
                                                            onChange={(checked) => patchType(block.shippingTypeId, {enabled: checked})}
                                                        />
                                                    </Space>
                                                </div>
                                                {block.enabled ? (
                                                    <div className="tpl-type-card__body">
                                                        <div className="tpl-default-rule">
                                                            <div className="tpl-default-rule__head">
                                                                <span className="tpl-rule-label">默认运费</span>
                                                                <span className="tpl-rule-tip">全地区兜底规则，满免留空或 0 表示不设满额包邮</span>
                                                            </div>
                                                            <div className="tpl-sentence">
                                                                {renderNumberInput(
                                                                    block.defaultRule.startNumber,
                                                                    (val) => patchDefaultRule(block.shippingTypeId, {startNumber: val}),
                                                                    {integer: pricingType === 1, className: 'tpl-num-inline'},
                                                                )}
                                                                <span>{measureUnit}内</span>
                                                                {renderNumberInput(
                                                                    block.defaultRule.startPrice,
                                                                    (val) => patchDefaultRule(block.shippingTypeId, {startPrice: val}),
                                                                    {className: 'tpl-num-inline'},
                                                                )}
                                                                <span>元，每增加</span>
                                                                {renderNumberInput(
                                                                    block.defaultRule.addNumber,
                                                                    (val) => patchDefaultRule(block.shippingTypeId, {addNumber: val}),
                                                                    {integer: pricingType === 1, className: 'tpl-num-inline'},
                                                                )}
                                                                <span>{measureUnit}，增加运费</span>
                                                                {renderNumberInput(
                                                                    block.defaultRule.addPrice,
                                                                    (val) => patchDefaultRule(block.shippingTypeId, {addPrice: val}),
                                                                    {className: 'tpl-num-inline'},
                                                                )}
                                                                <span>元，满</span>
                                                                {renderNumberInput(
                                                                    block.defaultRule.freePrice,
                                                                    (val) => patchDefaultRule(block.shippingTypeId, {freePrice: val}),
                                                                    {placeholder: '不限', className: 'tpl-num-inline'},
                                                                )}
                                                                <span>元免运费</span>
                                                            </div>
                                                        </div>

                                                        {block.areaRules.length ? (
                                                            <Table<RuleFormRow>
                                                                className="tpl-area-table"
                                                                rowKey="key"
                                                                size="small"
                                                                bordered
                                                                pagination={false}
                                                                columns={areaColumns(block)}
                                                                dataSource={block.areaRules}
                                                            />
                                                        ) : (
                                                            <div className="tpl-area-empty">
                                                                <EnvironmentOutlined/>
                                                                <span>暂无指定地区运费，未单独配置的地区按上方默认运费计算</span>
                                                            </div>
                                                        )}
                                                        <Button
                                                            type="link"
                                                            icon={<PlusOutlined/>}
                                                            className="tpl-add-area"
                                                            onClick={() => addAreaRule(block.shippingTypeId)}
                                                        >
                                                            增加指定地区运费
                                                        </Button>
                                                    </div>
                                                ) : (
                                                    <div className="tpl-type-card__disabled-tip">
                                                        开启后可为「{block.typeName}」单独配置默认运费与指定地区运费
                                                    </div>
                                                )}
                                            </div>
                                        ))}
                                    </div>
                                </FormSection>
                            )}
                        </Form>
                    </Spin>
                </div>
            </Drawer>

            <Modal
                title="选择地区"
                open={Boolean(picker)}
                width={820}
                okText="确定"
                cancelText="取消"
                destroyOnHidden
                onCancel={() => setPicker(null)}
                onOk={confirmRegionPicker}
            >
                <div className="tpl-region-picker" style={drawerVarStyle}>
                    <div className="tpl-region-picker__bar">
                        <div className="tpl-region-picker__summary">
                            <span className="tpl-region-picker__label">已选地区</span>
                            <span className="tpl-region-picker__count">{pickerPaths.length} 个</span>
                        </div>
                        <Space size={8}>
                            <Button size="small" onClick={selectAllRegions}>全选</Button>
                            <Button size="small" onClick={() => {
                                setPickerPaths([]);
                                setPickerNames([]);
                            }}>清空</Button>
                        </Space>
                    </div>
                    <div className="tpl-region-cascader-wrap">
                        <Cascader
                            className="tpl-region-cascader"
                            open
                            multiple
                            changeOnSelect
                            showSearch
                            value={pickerPaths}
                            options={pickerOptions}
                            fieldNames={{label: 'regionName', value: 'regionId', children: 'children'}}
                            placeholder="请搜索或点击选择省 / 市 / 区"
                            expandTrigger="hover"
                            getPopupContainer={(trigger) => trigger.parentElement as HTMLElement}
                            tagRender={() => <span className="tpl-tag-hidden"/>}
                            onChange={(value, selectedOptions) => {
                                const paths = ((Array.isArray(value) ? value : []) as Array<Array<string | number>>)
                                    .map((path) => path.map((id) => Number(id)));
                                setPickerPaths(paths);
                                const optionPaths = (Array.isArray(selectedOptions) ? selectedOptions : []) as unknown as Array<Array<{regionName?: string}>>;
                                const names = optionPaths
                                    .map((path) => path[path.length - 1]?.regionName || '')
                                    .filter(Boolean);
                                setPickerNames(names);
                            }}
                        />
                    </div>
                    <div className="tpl-region-picker__tip">
                        支持选择到省 / 市 / 区任意层级；已被同配送方式其他规则占用的地区会置灰不可选。
                    </div>
                    <div className="tpl-region-picker__selected">
                        {pickerNames.length ? pickerNames.map((name, index) => (
                            <Tag
                                key={`${name}-${index}`}
                                closable
                                bordered={false}
                                className="tpl-region-tag"
                                onClose={(e) => {
                                    e.preventDefault();
                                    const nextPaths = pickerPaths.filter((_, i) => i !== index);
                                    const nextNames = pickerNames.filter((_, i) => i !== index);
                                    setPickerPaths(nextPaths);
                                    setPickerNames(nextNames);
                                }}
                            >
                                {name}
                            </Tag>
                        )) : <span className="tpl-region-empty">暂未选择地区</span>}
                    </div>
                </div>
            </Modal>
        </ShopPage>
    );
}
