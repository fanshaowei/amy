import {DeleteOutlined, PlusOutlined, ThunderboltOutlined} from '@ant-design/icons';
import {
    DrawerForm,
    ProFormDigit,
    ProFormItem,
    ProFormRadio,
    ProFormSelect,
    ProFormText,
    ProFormTextArea
} from '@ant-design/pro-components';
import type {ProFormInstance} from '@ant-design/pro-components';
import {App, Button, Form, Input, InputNumber, Select, theme as antdTheme} from 'antd';
import {useEffect, useRef, useState} from 'react';
import type {CSSProperties, ReactNode} from 'react';
import {ImageUpload} from '@/components/ImageUpload';
import {ProFormRichText} from '@/components/RichTextEditor';
import {getAttrTpl, listAttrTpls, parseAttrTplData} from '@/services/shop/attributes';
import {listECardGroups} from '@/services/shop/ecard';
import {createProduct, updateProduct} from '@/services/shop/product';
import type {
    ProductAttrGroup,
    ProductDetail,
    ProductRecord,
    ProductSaveReq,
    ProductSkuRecord
} from '@/services/shop/product';
import type {SelectOption} from '@/services/shop/common';
import {YES_NO_OPTIONS} from '@/services/shop/common';
import {
    AttrListEditor,
    buildAttrListFromRows,
    normalizeAttrList,
    validateAttrList
} from './ProductAttrEditor';

export interface ProductFormValues extends ProductRecord {
    productList?: ProductSkuRecord[];
}

interface ProductFormProps {
    open: boolean;
    /** 编辑时传入商品详情；不传为新增 */
    record?: ProductDetail;
    categoryOptions: SelectOption<number>[];
    brandOptions: SelectOption<number>[];
    onClose: () => void;
    onSuccess: () => void;
}

const PRODUCT_TYPE_OPTIONS = [
    {label: '普通商品', value: 1},
    {label: '虚拟商品', value: 2},
    {label: '卡密商品', value: 3},
    {label: '付费内容', value: 4},
];

const SECTIONS = [
    {key: 'basic', label: '基本信息'},
    {key: 'price', label: '价格及库存'},
    {key: 'marketing', label: '营销与配送'},
    {key: 'detail', label: '商品详情'},
    {key: 'attrs', label: '属性与规格'},
] as const;

type SectionKey = typeof SECTIONS[number]['key'];
const sectionId = (key: SectionKey) => `product-form-section-${key}`;

const twoColGrid: CSSProperties = {
    display: 'grid',
    gridTemplateColumns: 'repeat(2, minmax(0, 1fr))',
    columnGap: 20,
};

const fourColGrid: CSSProperties = {
    display: 'grid',
    gridTemplateColumns: 'repeat(4, minmax(0, 1fr))',
    columnGap: 16,
};

/** 表单分区卡片：灰底标题条 + 左侧主题色竖条，区分内容层次 */
function FormSection({
    sectionKey,
    title,
    description,
    children,
}: {
    sectionKey: SectionKey;
    title: string;
    description?: string;
    children: ReactNode;
}) {
    const {token} = antdTheme.useToken();
    return (
        <section
            id={sectionId(sectionKey)}
            style={{
                marginBottom: 16,
                background: '#fff',
                border: '1px solid #e8ecf2',
                borderRadius: 10,
                boxShadow: '0 1px 2px rgba(15, 23, 42, 0.04)',
                scrollMarginTop: 64,
                overflow: 'hidden',
            }}
        >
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
                {description ? (
                    <span style={{fontSize: 12, color: '#8c95a3', marginLeft: 4}}>{description}</span>
                ) : null}
            </div>
            <div style={{padding: '18px 20px 2px'}}>{children}</div>
        </section>
    );
}

/** 分区内的子模块标题（属性 / 规格 / 附加规格 / SKU） */
function SubSection({
    title,
    description,
    color,
    children,
}: {
    title: string;
    description?: string;
    color: string;
    children: ReactNode;
}) {
    return (
        <div style={{marginBottom: 18}}>
            <div style={{display: 'flex', alignItems: 'center', gap: 8, marginBottom: 8}}>
                <span style={{
                    width: 6,
                    height: 6,
                    borderRadius: '50%',
                    background: color,
                    boxShadow: `0 0 0 3px ${color}22`,
                    flex: 'none',
                }}/>
                <span style={{fontSize: 13.5, fontWeight: 600, color: '#1f2329'}}>{title}</span>
                {description ? (
                    <span style={{fontSize: 12, color: '#98a2b3'}}>{description}</span>
                ) : null}
            </div>
            {children}
        </div>
    );
}

function FormTabBar({
    active,
    onJump,
}: {
    active: SectionKey;
    onJump: (key: SectionKey) => void;
}) {
    const {token} = antdTheme.useToken();
    return (
        <div style={{
            position: 'sticky',
            top: 0,
            zIndex: 10,
            display: 'flex',
            alignItems: 'center',
            gap: 8,
            flexWrap: 'wrap',
            padding: '10px 24px',
            background: 'rgba(255, 255, 255, 0.96)',
            backdropFilter: 'blur(6px)',
            borderBottom: '1px solid #e8ecf2',
        }}>
            {SECTIONS.map((section, idx) => {
                const isActive = active === section.key;
                return (
                    <button
                        key={section.key}
                        type="button"
                        onClick={() => onJump(section.key)}
                        style={{
                            display: 'inline-flex',
                            alignItems: 'center',
                            gap: 6,
                            height: 30,
                            padding: '0 12px',
                            borderRadius: 15,
                            border: isActive ? `1px solid ${token.colorPrimaryBorder}` : '1px solid #e5e9f0',
                            background: isActive ? token.colorPrimaryBg : '#fff',
                            color: isActive ? token.colorPrimary : '#4e5969',
                            fontSize: 13,
                            fontWeight: isActive ? 600 : 400,
                            cursor: 'pointer',
                            transition: 'all 0.2s',
                        }}
                    >
                        <span style={{
                            width: 18,
                            height: 18,
                            borderRadius: '50%',
                            display: 'inline-flex',
                            alignItems: 'center',
                            justifyContent: 'center',
                            fontSize: 11,
                            background: isActive ? token.colorPrimary : '#f0f2f5',
                            color: isActive ? '#fff' : '#8c95a3',
                        }}>{idx + 1}</span>
                        {section.label}
                    </button>
                );
            })}
        </div>
    );
}

export function ProductForm({open, record, categoryOptions, brandOptions, onClose, onSuccess}: ProductFormProps) {
    const {message, modal} = App.useApp();
    const {token} = antdTheme.useToken();
    const item = record?.item;
    const formRef = useRef<ProFormInstance<ProductFormValues>>();
    const contentRef = useRef<HTMLDivElement>(null);
    const [activeSection, setActiveSection] = useState<SectionKey>('basic');
    const [tplOptions, setTplOptions] = useState<Array<{label: string; value: number}>>([]);
    const [tplId, setTplId] = useState<number>();
    const [importing, setImporting] = useState(false);
    const [attrNormal, setAttrNormal] = useState<ProductAttrGroup[]>([]);
    const [attrSpe, setAttrSpe] = useState<ProductAttrGroup[]>([]);
    const [attrExtra, setAttrExtra] = useState<ProductAttrGroup[]>([]);
    const [cardGroups, setCardGroups] = useState<Array<{label: string; value: number}>>([]);

    // 卡密商品需要绑定卡券分组：打开抽屉时加载分组下拉
    useEffect(() => {
        if (!open) return undefined;
        let cancelled = false;
        listECardGroups({})
            .then((res) => {
                if (cancelled) return;
                setCardGroups(res.rows
                    .filter((group) => group.groupId != null)
                    .map((group) => ({
                        label: `${group.groupName}${group.isUse === 1 ? '' : '（已停用）'}`,
                        value: group.groupId as number,
                    })));
            })
            .catch(() => {
                if (!cancelled) setCardGroups([]);
            });
        return () => {
            cancelled = true;
        };
    }, [open]);

    // 打开抽屉时用商品已有属性初始化编辑区，并加载属性模板下拉
    useEffect(() => {
        if (!open) return undefined;
        const grouped = buildAttrListFromRows(record?.attr_list);
        setAttrNormal(grouped.normal);
        setAttrSpe(grouped.spe);
        setAttrExtra(grouped.extra);
        setTplId(undefined);
        let cancelled = false;
        listAttrTpls({})
            .then((res) => {
                if (cancelled) return;
                setTplOptions(res.rows
                    .filter((row) => row.tplId != null)
                    .map((row) => ({label: row.tplName || `属性模板${row.tplId}`, value: row.tplId!})));
            })
            .catch(() => {
                if (cancelled) setTplOptions([]);
            });
        return () => {
            cancelled = true;
        };
    }, [open, record]);

    // 抽屉打开时监听滚动，联动顶部锚点高亮
    useEffect(() => {
        if (!open) return undefined;
        setActiveSection('basic');
        const scroller = contentRef.current?.closest('.ant-drawer-body') as HTMLElement | null;
        if (!scroller) return undefined;
        const onScroll = () => {
            // 滚动到底部时最后一个分区无法顶到视口上方，直接高亮最后一项
            if (scroller.scrollTop + scroller.clientHeight >= scroller.scrollHeight - 4) {
                setActiveSection(SECTIONS[SECTIONS.length - 1]?.key ?? 'attrs');
                return;
            }
            const threshold = scroller.getBoundingClientRect().top + 84;
            let current: SectionKey = SECTIONS[0].key;
            for (const section of SECTIONS) {
                const el = document.getElementById(sectionId(section.key));
                if (el && el.getBoundingClientRect().top <= threshold) current = section.key;
            }
            setActiveSection(current);
        };
        scroller.addEventListener('scroll', onScroll, {passive: true});
        return () => scroller.removeEventListener('scroll', onScroll);
    }, [open]);

    const jumpToSection = (key: SectionKey) => {
        setActiveSection(key);
        document.getElementById(sectionId(key))?.scrollIntoView({behavior: 'smooth', block: 'start'});
    };

    // 导入属性模板：清空并重置属性/规格/附加规格（对齐 Tigshop Attr.vue importAttrTpl）
    const handleImportTpl = () => {
        if (!tplId) return;
        modal.confirm({
            title: '导入属性模板',
            content: '导入模板会清空并重置已设置的属性、规格、规格库存等设置，确认导入吗？',
            onOk: async () => {
                setImporting(true);
                try {
                    const detail = await getAttrTpl(tplId);
                    const parsed = parseAttrTplData(detail?.tplData);
                    const toGroups = (items: Array<{attrName: string}>, type: 0 | 1 | 2): ProductAttrGroup[] =>
                        items.map((it) => ({
                            attrName: it.attrName,
                            attrList: [{
                                attrType: type,
                                attrName: it.attrName,
                                attrValue: '',
                                ...(type === 2 ? {attrPrice: 0} : {}),
                            }],
                        }));
                    setAttrNormal(toGroups(parsed.normal, 0));
                    setAttrSpe(toGroups(parsed.spe, 1));
                    setAttrExtra(toGroups(parsed.extra, 2));
                    // 原版导入模板会清空已设置的规格明细（规格库存等）
                    formRef.current?.setFieldsValue?.({productList: []});
                    message.success('已导入属性模板，请继续填写属性值');
                } finally {
                    setImporting(false);
                }
            },
        });
    };

    const initialValues: ProductFormValues = {
        productName: item?.productName ?? '',
        productSn: item?.productSn ?? '',
        categoryId: item?.categoryId,
        brandId: item?.brandId,
        productType: item?.productType ?? 1,
        productStatus: item?.productStatus ?? 0,
        productPrice: item?.productPrice,
        marketPrice: item?.marketPrice,
        productStock: item?.productStock ?? 0,
        productWeight: item?.productWeight,
        sortOrder: item?.sortOrder ?? 0,
        keywords: item?.keywords ?? '',
        freeShipping: item?.freeShipping ?? 0,
        isBest: item?.isBest ?? 0,
        isNew: item?.isNew ?? 0,
        isHot: item?.isHot ?? 0,
        cardGroupId: item?.cardGroupId,
        productBrief: item?.productBrief ?? '',
        productDesc: item?.productDesc ?? '',
        picUrl: item?.picUrl ?? '',
        productList: record?.product_list ?? [],
    };

    return (
        <DrawerForm<ProductFormValues>
            title={(
                <div style={{display: 'flex', alignItems: 'baseline', gap: 10, lineHeight: 1.3}}>
                    <span style={{fontSize: 16, fontWeight: 600, color: '#1f2329'}}>
                        {item?.productId ? '编辑商品' : '新增商品'}
                    </span>
                    <span style={{fontSize: 12, fontWeight: 400, color: '#8c95a3'}}>
                        {item?.productId
                            ? `${item.productName || '未命名商品'} · ID ${item.productId}`
                            : '填写基础信息、价格库存、详情与规格属性'}
                    </span>
                </div>
            )}
            open={open}
            formRef={formRef}
            layout="vertical"
            initialValues={initialValues}
            drawerProps={{
                destroyOnHidden: true,
                width: 1040,
                onClose,
                styles: {body: {padding: 0, background: '#f3f5f8'}},
            }}
            submitter={{searchConfig: {submitText: item?.productId ? '保存修改' : '创建商品'}}}
            onFinish={async (values) => {
                const attrState = {normal: attrNormal, spe: attrSpe, extra: attrExtra};
                const attrError = validateAttrList(attrState);
                if (attrError) {
                    message.error(attrError);
                    return false;
                }
                const {productList, ...rest} = values;
                const product: ProductRecord = {
                    ...(item ?? {}),
                    ...rest,
                    productId: item?.productId,
                };
                const req: ProductSaveReq = {
                    product,
                    productList: (productList ?? []).map((sku) => ({...sku})),
                    attrList: normalizeAttrList(attrState),
                    shopId: item?.shopId ?? 0,
                };
                if (item?.productId) {
                    await updateProduct(req);
                } else {
                    await createProduct(req);
                }
                message.success(item?.productId ? '保存成功' : '创建成功');
                onSuccess();
                return true;
            }}
        >
            <div ref={contentRef}>
                <FormTabBar active={activeSection} onJump={jumpToSection}/>

                <div style={{padding: '16px 24px 8px'}}>
                    <FormSection sectionKey="basic" title="基本信息" description="商品展示与归属的基础资料">
                        <div style={{display: 'flex', gap: 24, alignItems: 'flex-start'}}>
                            <div style={{flex: 1, minWidth: 0, ...twoColGrid}}>
                                <ProFormText
                                    name="productName"
                                    label="商品名称"
                                    rules={[{required: true, message: '请输入商品名称'}]}
                                    fieldProps={{maxLength: 100}}
                                />
                                <ProFormText
                                    name="productSn"
                                    label="商品货号"
                                    placeholder="选填，用于对账/搜索"
                                />
                                <ProFormSelect
                                    name="categoryId"
                                    label="商品分类"
                                    showSearch
                                    options={categoryOptions}
                                    rules={[{required: true, message: '请选择商品分类'}]}
                                />
                                <ProFormSelect
                                    name="brandId"
                                    label="商品品牌"
                                    showSearch
                                    allowClear
                                    options={brandOptions}
                                />
                                <ProFormSelect
                                    name="productType"
                                    label="商品类型"
                                    options={PRODUCT_TYPE_OPTIONS}
                                />
                                <Form.Item noStyle shouldUpdate={(prev, cur) => prev.productType !== cur.productType}>
                                    {({getFieldValue}) => getFieldValue('productType') === 3 ? (
                                        <ProFormSelect
                                            name="cardGroupId"
                                            label="卡券分组"
                                            showSearch
                                            placeholder="选择卡密所属分组"
                                            fieldProps={{optionFilterProp: 'label'}}
                                            options={cardGroups}
                                            tooltip="卡密商品绑定分组后，发卡/核销从该分组的未使用卡密中消耗"
                                            rules={[{required: true, message: '请选择卡券分组'}]}
                                        />
                                    ) : null}
                                </Form.Item>
                                <ProFormRadio.Group
                                    name="productStatus"
                                    label="上架状态"
                                    options={[{label: '下架', value: 0}, {label: '上架', value: 1}]}
                                />
                                <div style={{gridColumn: '1 / -1'}}>
                                    <ProFormText
                                        name="keywords"
                                        label="商品关键词"
                                        placeholder="多个关键词以英文逗号分隔"
                                    />
                                </div>
                            </div>
                            <div style={{
                                width: 310,
                                flex: 'none',
                                paddingLeft: 20,
                                borderLeft: '1px dashed #e6eaf0',
                            }}>
                                <ProFormItem
                                    name="picUrl"
                                    label="商品主图"
                                    extra="用于商品列表与订单缩略图；修改后缩略图同步更新"
                                >
                                    <ImageUpload size={120} fit="cover" clearable/>
                                </ProFormItem>
                            </div>
                        </div>
                    </FormSection>

                    <FormSection sectionKey="price" title="价格及库存" description="售价、库存与排序规则">
                        <div style={twoColGrid}>
                            <ProFormDigit
                                name="productPrice"
                                label="商品售价"
                                min={0}
                                fieldProps={{precision: 2}}
                                rules={[{required: true, message: '请输入商品售价'}]}
                            />
                            <ProFormDigit
                                name="marketPrice"
                                label="市场价（原价）"
                                min={0}
                                fieldProps={{precision: 2}}
                            />
                            <ProFormDigit
                                name="productStock"
                                label="商品库存"
                                min={0}
                                fieldProps={{precision: 0}}
                                tooltip="填写了规格 SKU 时，后端会以全部 SKU 库存合计覆盖该值"
                            />
                            <ProFormDigit
                                name="productWeight"
                                label="重量（kg）"
                                min={0}
                                fieldProps={{precision: 3}}
                            />
                            <ProFormDigit
                                name="sortOrder"
                                label="排序"
                                min={0}
                                fieldProps={{precision: 0}}
                                tooltip="数值越大越靠前"
                            />
                        </div>
                    </FormSection>

                    <FormSection sectionKey="marketing" title="营销与配送" description="免邮与推荐标签设置">
                        <div style={fourColGrid}>
                            <ProFormRadio.Group name="freeShipping" label="是否免邮" options={YES_NO_OPTIONS}/>
                            <ProFormRadio.Group name="isBest" label="推荐商品" options={YES_NO_OPTIONS}/>
                            <ProFormRadio.Group name="isNew" label="新品" options={YES_NO_OPTIONS}/>
                            <ProFormRadio.Group name="isHot" label="热卖" options={YES_NO_OPTIONS}/>
                        </div>
                    </FormSection>

                    <FormSection sectionKey="detail" title="商品详情" description="简介与图文详情">
                        <ProFormTextArea
                            name="productBrief"
                            label="商品简介"
                            fieldProps={{rows: 3, showCount: true}}
                        />
                        <ProFormRichText name="productDesc" label="商品详情"/>
                    </FormSection>

                    <FormSection sectionKey="attrs" title="属性与规格" description="属性模板导入、属性值维护与 SKU 明细">
                        <div style={{
                            display: 'flex',
                            alignItems: 'center',
                            flexWrap: 'wrap',
                            gap: 10,
                            padding: '10px 14px',
                            marginBottom: 18,
                            background: `linear-gradient(90deg, ${token.colorPrimaryBg} 0%, #fff 90%)`,
                            border: `1px solid ${token.colorPrimaryBorder}`,
                            borderRadius: 8,
                        }}>
                            <span style={{
                                display: 'inline-flex',
                                alignItems: 'center',
                                gap: 6,
                                color: token.colorPrimary,
                                fontWeight: 500,
                                fontSize: 13,
                            }}>
                                <ThunderboltOutlined/> 属性模板
                            </span>
                            <Select
                                value={tplId}
                                onChange={setTplId}
                                options={tplOptions}
                                placeholder="请选择属性模板"
                                showSearch
                                allowClear
                                optionFilterProp="label"
                                style={{width: 260}}
                            />
                            <Button type="primary" disabled={!tplId} loading={importing} onClick={handleImportTpl}>
                                确认导入
                            </Button>
                            <span style={{fontSize: 12, color: '#7c8db0'}}>选择模板后可一键填充下方属性与规格</span>
                        </div>

                        <SubSection title="商品属性" description="如产地：中国、材质：纯棉" color={token.colorPrimary}>
                            <AttrListEditor
                                type={0}
                                value={attrNormal}
                                onChange={setAttrNormal}
                                groupPlaceholder="请输入属性名，如产地、材质"
                                valuePlaceholder="请输入属性值"
                                addGroupText="添加商品属性"
                                addValueText="增加属性值"
                                emptyText="暂未设置商品属性，点击下方按钮添加"
                            />
                        </SubSection>

                        <SubSection title="商品规格" description="如颜色、尺码，第一组规格可设置规格图" color="#fa8c16">
                            <AttrListEditor
                                type={1}
                                value={attrSpe}
                                onChange={setAttrSpe}
                                groupPlaceholder="请输入规格项，如颜色、尺码、大小"
                                valuePlaceholder="请输入规格值，如：白色"
                                addGroupText="添加商品规格"
                                addValueText="增加规格值"
                                emptyText="暂未设置商品规格，点击下方按钮添加"
                                showImage
                                hint="仅支持为第一组规格设置规格图片，买家选择不同规格会看到对应规格图片，建议尺寸：800 x 800像素"
                            />
                        </SubSection>

                        <SubSection title="附加规格" description="可提供保修、安装等增值服务并收取附加金额" color="#13c2c2">
                            <AttrListEditor
                                type={2}
                                value={attrExtra}
                                onChange={setAttrExtra}
                                groupPlaceholder="请输入附加规格名，如延保、安装"
                                valuePlaceholder="请输入附加规格值"
                                addGroupText="添加商品附加规格"
                                addValueText="增加规格值"
                                emptyText="暂未设置附加规格，点击下方按钮添加"
                                showPrice
                            />
                        </SubSection>

                        <SubSection title="规格 SKU" description="按规格组合维护售价与库存；填写后将覆盖商品库存" color="#722ed1">
                            <Form.List name="productList">
                                {(fields, {add, remove}) => (
                                    <div>
                                        {fields.length === 0 ? (
                                            <div style={{
                                                color: '#98a2b3',
                                                fontSize: 13,
                                                textAlign: 'center',
                                                padding: '14px 0',
                                                marginBottom: 10,
                                                background: '#fff',
                                                border: '1px dashed #dfe5ee',
                                                borderRadius: 6,
                                            }}>暂未设置规格 SKU，点击下方按钮添加</div>
                                        ) : (
                                            <div style={{
                                                display: 'grid',
                                                gridTemplateColumns: '1.4fr 1.2fr 1fr 1fr 40px',
                                                columnGap: 12,
                                                padding: '0 14px 6px',
                                                color: '#98a2b3',
                                                fontSize: 12,
                                            }}>
                                                <span>规格值<span style={{color: '#ff4d4f', marginLeft: 2}}>*</span></span>
                                                <span>规格货号</span>
                                                <span>规格售价</span>
                                                <span>规格库存<span style={{color: '#ff4d4f', marginLeft: 2}}>*</span></span>
                                                <span/>
                                            </div>
                                        )}
                                        {fields.map((field) => (
                                            <div
                                                key={field.key}
                                                style={{
                                                    display: 'grid',
                                                    gridTemplateColumns: '1.4fr 1.2fr 1fr 1fr 40px',
                                                    columnGap: 12,
                                                    alignItems: 'start',
                                                    background: '#fafbfc',
                                                    border: '1px solid #eaeef4',
                                                    borderRadius: 8,
                                                    padding: '12px 14px 0',
                                                    marginBottom: 10,
                                                }}
                                            >
                                                <Form.Item
                                                    name={[field.name, 'skuValue']}
                                                    rules={[{required: true, message: '请填写规格值'}]}
                                                    style={{marginBottom: 12}}
                                                >
                                                    <Input placeholder="如：红色;XL" maxLength={100}/>
                                                </Form.Item>
                                                <Form.Item
                                                    name={[field.name, 'skuSn']}
                                                    style={{marginBottom: 12}}
                                                >
                                                    <Input placeholder="选填" maxLength={50}/>
                                                </Form.Item>
                                                <Form.Item
                                                    name={[field.name, 'skuPrice']}
                                                    style={{marginBottom: 12}}
                                                >
                                                    <InputNumber min={0} precision={2} placeholder="0.00" style={{width: '100%'}}/>
                                                </Form.Item>
                                                <Form.Item
                                                    name={[field.name, 'skuStock']}
                                                    rules={[{required: true, message: '请填写规格库存'}]}
                                                    style={{marginBottom: 12}}
                                                >
                                                    <InputNumber min={0} precision={0} placeholder="0" style={{width: '100%'}}/>
                                                </Form.Item>
                                                <Button
                                                    type="text"
                                                    danger
                                                    icon={<DeleteOutlined/>}
                                                    style={{marginTop: 2}}
                                                    onClick={() => remove(field.name)}
                                                />
                                            </div>
                                        ))}
                                        <Button
                                            type="dashed"
                                            icon={<PlusOutlined/>}
                                            style={{width: '100%'}}
                                            onClick={() => add({skuValue: '', skuSn: '', skuPrice: undefined, skuStock: 0})}
                                        >添加规格</Button>
                                    </div>
                                )}
                            </Form.List>
                        </SubSection>
                    </FormSection>
                </div>
            </div>
        </DrawerForm>
    );
}
