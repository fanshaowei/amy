import {
    ArrowDownOutlined,
    ArrowUpOutlined,
    AppstoreAddOutlined,
    AppstoreOutlined,
    ArrowLeftOutlined,
    BorderOutlined,
    ColumnHeightOutlined,
    CopyOutlined,
    DeleteOutlined,
    EyeInvisibleOutlined,
    EyeOutlined,
    FontSizeOutlined,
    HighlightOutlined,
    MenuOutlined,
    MinusOutlined,
    NotificationOutlined,
    PictureOutlined,
    SearchOutlined,
    SettingOutlined,
    ShoppingOutlined,
    TagsOutlined,
    ThunderboltOutlined,
} from '@ant-design/icons';
import {Alert, App, Button, Modal, Spin, Typography} from 'antd';
import {useEffect, useMemo, useRef, useState} from 'react';
import type {CSSProperties} from 'react';
import {
    getDecorateEditorDetail,
    loadDecorateDraftData,
    publishDecorate,
    resolveNavImage,
    saveDecorateDraft,
} from '@/services/shop/decorate';
import type {DecorateModuleItem, DecoratePageData} from '@/services/shop/decorate';
import {
    MODULE_DEFINITIONS,
    clone,
    createModule,
    fallbackPageData,
    normalizeModuleList,
    normalizePageModule,
} from './defaults';
import type {ModuleDefinition} from './defaults';
import {ModuleView, PageHeaderView} from './ModuleView';
import {ModuleSettings, PageSettings} from './PropertyPanel';
import './legacy/decorate.less';
import './legacy/module.less';
import './index.less';

const GROUP_ORDER: Array<'基础模块' | '其它模块'> = ['基础模块', '其它模块'];

const MODULE_ICONS: Record<string, React.ReactNode> = {
    imageAd: <PictureOutlined/>,
    imageSquareAd: <AppstoreOutlined/>,
    imageHotarea: <HighlightOutlined/>,
    product: <ShoppingOutlined/>,
    whiteLine: <MinusOutlined/>,
    whiteBlank: <ColumnHeightOutlined/>,
    imageNav: <AppstoreAddOutlined/>,
    titleAd: <FontSizeOutlined/>,
    notice: <NotificationOutlined/>,
    searchBar: <SearchOutlined/>,
    catNav: <MenuOutlined/>,
    coupon: <TagsOutlined/>,
    seckill: <ThunderboltOutlined/>,
    article: <BorderOutlined/>,
};

function parseQuery(): {id: number; title: string} {
    const raw = window.location.hash.includes('?')
        ? window.location.hash.slice(window.location.hash.indexOf('?') + 1)
        : window.location.search.slice(1);
    const params = new URLSearchParams(raw);
    return {
        id: Number(params.get('id') || 0),
        title: params.get('title') || '',
    };
}

function pageStyleOf(pageModule: Record<string, any>): CSSProperties {
    const repeatMap: Record<number, string> = {1: 'no-repeat', 2: 'repeat', 3: 'repeat-y', 4: 'repeat-x', 5: 'no-repeat'};
    const sizeMap: Record<number, string> = {1: '100% auto', 2: 'auto 100%', 3: '100% 100%', 4: '100% auto'};
    const bgImage = pageModule.backgroundImage?.picUrl;
    return {
        ...(pageModule.backgroundColor ? {backgroundColor: pageModule.backgroundColor} : {}),
        ...(bgImage ? {backgroundImage: `url("${resolveNavImage(bgImage)}")`} : {}),
        backgroundPosition: 'top center',
        backgroundRepeat: repeatMap[Number(pageModule.backgroundRepeat ?? 1)] || 'no-repeat',
        backgroundSize: sizeMap[Number(pageModule.backgroundSize ?? 1)] || '100% auto',
    };
}

export default function MobileDecorateEditor() {
    const {message, modal} = App.useApp();
    const query = useMemo(parseQuery, []);
    const [pageId, setPageId] = useState<number>(query.id);
    const [pageTitle, setPageTitle] = useState<string>(query.title);
    const [pageData, setPageData] = useState<DecoratePageData>(fallbackPageData);
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [selectedIndex, setSelectedIndex] = useState<number | null>(null);
    const [editMode, setEditMode] = useState<'module' | 'page'>('page');
    const [hasDraft, setHasDraft] = useState(false);
    const [previewOpen, setPreviewOpen] = useState(false);
    const dragFromRef = useRef<number | null>(null);

    const loadDetail = async (id: number) => {
        setLoading(true);
        try {
            const detail = await getDecorateEditorDetail(id);
            if (!detail) {
                message.error('页面不存在');
                return;
            }
            setPageId(detail.decorateId);
            setPageTitle(detail.decorateTitle || '');
            const rawData = detail.data || null;
            setPageData({
                pageModule: normalizePageModule(rawData?.pageModule),
                moduleList: normalizeModuleList(rawData?.moduleList),
            });
            setHasDraft(Boolean(detail.draftData));
            setSelectedIndex(null);
            setEditMode('page');
            if (detail.decorateTitle) {
                document.title = `正在装修：${detail.decorateTitle}`;
            }
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        if (!query.id) {
            message.error('缺少页面 ID');
            setLoading(false);
            return;
        }
        void loadDetail(query.id);
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []);

    const updateModules = (updater: (list: DecorateModuleItem[]) => DecorateModuleItem[]) => {
        setPageData((prev) => ({...prev, moduleList: updater(prev.moduleList)}));
    };

    const handleAdd = (def: ModuleDefinition) => {
        const next = createModule(def);
        setPageData((prev) => {
            const moduleList = [...prev.moduleList, next];
            setSelectedIndex(moduleList.length - 1);
            return {...prev, moduleList};
        });
        setEditMode('module');
    };

    const handleSelect = (index: number) => {
        setSelectedIndex(index);
        setEditMode('module');
    };

    const handleEditPage = () => {
        setEditMode('page');
        setSelectedIndex(null);
    };

    const handleUpdateModule = (index: number, next: DecorateModuleItem) => {
        updateModules((list) => list.map((item, i) => (i === index ? next : item)));
    };

    const handleMove = (index: number, delta: number) => {
        const target = index + delta;
        if (target < 0 || target >= pageData.moduleList.length) return;
        updateModules((list) => {
            const next = [...list];
            const moved = next.splice(index, 1)[0];
            if (!moved) return list;
            next.splice(target, 0, moved);
            return next;
        });
        setSelectedIndex(target);
    };

    const handleReorder = (from: number, to: number) => {
        if (from === to) return;
        updateModules((list) => {
            if (from < 0 || to < 0 || from >= list.length || to >= list.length) return list;
            const next = [...list];
            const moved = next.splice(from, 1)[0];
            if (!moved) return list;
            next.splice(to, 0, moved);
            return next;
        });
        setSelectedIndex(to);
        setEditMode('module');
    };

    const handleToggleShow = (index: number) => {
        updateModules((list) => list.map((item, i) => (i === index ? {...item, isShow: item.isShow === false} : item)));
    };

    const handleCopy = (index: number) => {
        const source = pageData.moduleList[index];
        if (!source) return;
        const copy = clone(source);
        copy.moduleIndex = Date.now();
        updateModules((list) => {
            const next = [...list];
            next.splice(index + 1, 0, copy);
            return next;
        });
        setSelectedIndex(index + 1);
        setEditMode('module');
    };

    const handleDelete = (index: number) => {
        const target = pageData.moduleList[index];
        modal.confirm({
            title: '提示',
            content: `确认删除模块「${target?.label || target?.type || ''}」？`,
            onOk: () => {
                updateModules((list) => list.filter((_, i) => i !== index));
                setSelectedIndex((prev) => {
                    if (prev === null) return null;
                    if (prev === index) return null;
                    return prev > index ? prev - 1 : prev;
                });
                if (selectedIndex === index) setEditMode('page');
            },
        });
    };

    const handleExit = () => {
        window.location.hash = '#/shop/decorate/page';
    };

    const handleSaveDraft = async () => {
        if (!pageId) return;
        setSaving(true);
        try {
            await saveDecorateDraft({
                id: pageId,
                decorateType: 1,
                localeId: 0,
                parentId: 0,
                data: pageData,
            });
            setHasDraft(false);
            message.success('操作成功');
        } finally {
            setSaving(false);
        }
    };

    const handlePublish = async () => {
        if (!pageId) return;
        setSaving(true);
        try {
            await publishDecorate({
                id: pageId,
                decorateType: 1,
                localeId: 0,
                parentId: 0,
                data: pageData,
            });
            setHasDraft(false);
            message.success('操作成功');
        } finally {
            setSaving(false);
        }
    };

    const handlePreview = async () => {
        if (!pageId) return;
        setSaving(true);
        try {
            await saveDecorateDraft({
                id: pageId,
                decorateType: 1,
                localeId: 0,
                parentId: 0,
                data: pageData,
            });
            setHasDraft(false);
            message.success('操作成功');
            setPreviewOpen(true);
        } finally {
            setSaving(false);
        }
    };

    const handleContinueDraft = async () => {
        if (!pageId) return;
        const draft = await loadDecorateDraftData(pageId);
        const draftData = draft as Partial<DecoratePageData>;
        if (draftData && (draftData.moduleList || draftData.pageModule)) {
            setPageData({
                pageModule: normalizePageModule(draftData.pageModule),
                moduleList: normalizeModuleList(draftData.moduleList),
            });
            setSelectedIndex(null);
            setEditMode('page');
        }
        setHasDraft(false);
        message.success('已加载草稿');
    };

    const pageStyle = pageStyleOf(pageData.pageModule);
    const selectedModule = selectedIndex !== null ? pageData.moduleList[selectedIndex] : null;
    const toolbarDefs = MODULE_DEFINITIONS.filter((def) => !def.hidden);

    return (
        <div className="decorate-page">
            <div className="decorate-topbar-warp">
                <div className="decorate-topbar-con">
                    <div className="topbar-left">
                        <div className="topbar-logo"/>
                        <div className="topbar-now-txt cursor-pointer" onClick={handleExit}>
                            <ArrowLeftOutlined style={{marginRight: 8}}/>
                            退出编辑
                        </div>
                        <div className="topbar-now-txt">
                            <span className="tit">正在装修：</span>
                            {pageTitle || '未命名页面'}
                        </div>
                    </div>
                    <div className="topbar-right">
                        <Button className="dv-top-btn" type="text" loading={saving} onClick={() => void handlePreview()}>
                            预览
                        </Button>
                        <Button className="dv-top-btn" type="text" loading={saving} onClick={() => void handleSaveDraft()}>
                            存至草稿
                        </Button>
                        <Button className="dv-top-btn dv-top-btn-primary" type="primary" loading={saving} onClick={() => void handlePublish()}>
                            保存并发布
                        </Button>
                    </div>
                </div>
            </div>

            <div className="theme-toolbar">
                <div className="theme-menu-con show">
                    <div className="theme-con-box">
                        <div className="dv-toolbar-tabs">
                            <span className="dv-toolbar-tab active">基础模块</span>
                        </div>
                        <div className="inside">
                            {GROUP_ORDER.map((group) => {
                                const defs = toolbarDefs.filter((def) => def.group === group);
                                if (!defs.length) return null;
                                return (
                                    <div className="dv-module-group" key={group}>
                                        <div className="modules-head">
                                            <span>{group}</span>
                                        </div>
                                        <div className="module-list">
                                            {defs.map((def) => (
                                                <div
                                                    className="list-item tool-list-item"
                                                    key={def.type}
                                                    onClick={() => handleAdd(def)}
                                                    title={`添加${def.label}`}
                                                >
                                                    <span className="pic">{MODULE_ICONS[def.type] || <PictureOutlined/>}</span>
                                                    <span className="content">{def.label}</span>
                                                </div>
                                            ))}
                                        </div>
                                    </div>
                                );
                            })}
                        </div>
                    </div>
                </div>
            </div>

            <div className="decorate-page-wrap">
                <Spin spinning={loading}>
                    {hasDraft ? (
                        <Alert
                            className="decorate-page-alert"
                            message="该页面有一条草稿记录，您可以还原草稿继续编辑。"
                            type="warning"
                            showIcon
                            action={
                                <Button size="small" onClick={() => void handleContinueDraft()}>
                                    继续编辑
                                </Button>
                            }
                        />
                    ) : null}
                    <div className="decorate-page-window" style={{...pageStyle, backgroundPosition: 'top center'}}>
                        <div className="theme-modules-warp">
                            <div
                                className={`list-item modules-item modules-item-topbar${editMode === 'page' ? ' module-item-active' : ''}`}
                                onClick={handleEditPage}
                            >
                                <PageHeaderView pageModule={pageData.pageModule}/>
                            </div>
                            <div className="gallery-list-ul">
                                {pageData.moduleList.map((item, index) => {
                                    const active = editMode === 'module' && selectedIndex === index;
                                    const hidden = item.isShow === false;
                                    return (
                                        <div
                                            key={`${item.moduleIndex ?? item.type}-${index}`}
                                            className={`list-item modules-item${active ? ' module-item-active' : ''}${hidden ? ' modules-item-hide' : ''}`}
                                            draggable
                                            onDragStart={(e) => {
                                                dragFromRef.current = index;
                                                e.dataTransfer.effectAllowed = 'move';
                                                e.dataTransfer.setData('text/plain', String(index));
                                            }}
                                            onDragOver={(e) => e.preventDefault()}
                                            onDrop={(e) => {
                                                e.preventDefault();
                                                const from = dragFromRef.current;
                                                dragFromRef.current = null;
                                                if (from !== null) handleReorder(from, index);
                                            }}
                                            onClick={() => handleSelect(index)}
                                        >
                                            <ModuleView item={item}/>
                                            <div className="module-label">
                                                <div className="label-name">{item.label || item.type}</div>
                                            </div>
                                            {active ? (
                                                <div className="module-operate" onClick={(e) => e.stopPropagation()}>
                                                    <div className="module-operate-item" onClick={() => handleMove(index, -1)}>
                                                        <span className="dv-op-icon"><ArrowUpOutlined/></span>
                                                        <div className="opt-tip">上移</div>
                                                    </div>
                                                    <div className="module-operate-item" onClick={() => handleMove(index, 1)}>
                                                        <span className="dv-op-icon"><ArrowDownOutlined/></span>
                                                        <div className="opt-tip">下移</div>
                                                    </div>
                                                    <div className="module-operate-item" onClick={() => handleToggleShow(index)}>
                                                        <span className="dv-op-icon">{hidden ? <EyeInvisibleOutlined/> : <EyeOutlined/>}</span>
                                                        <div className="opt-tip">显示</div>
                                                    </div>
                                                    <div className="module-operate-item" onClick={() => handleCopy(index)}>
                                                        <span className="dv-op-icon"><CopyOutlined/></span>
                                                        <div className="opt-tip">复制</div>
                                                    </div>
                                                    <div
                                                        className="module-operate-item dv-op-del"
                                                        onClick={() => handleDelete(index)}
                                                    >
                                                        <span className="dv-op-icon"><DeleteOutlined/></span>
                                                        <div className="opt-tip">删除</div>
                                                    </div>
                                                </div>
                                            ) : null}
                                        </div>
                                    );
                                })}
                            </div>
                        </div>
                    </div>
                    <div className="decorate-page-config-warp">
                        <div
                            className={`page-config-item${editMode === 'page' ? ' current' : ''}`}
                            onClick={handleEditPage}
                        >
                            <SettingOutlined/>
                            <span>页面设置</span>
                        </div>
                    </div>
                </Spin>
            </div>

            <div className="decorate-edit-wrap">
                {editMode === 'page' || !selectedModule ? (
                    <PageSettings
                        pageModule={pageData.pageModule}
                        onChange={(next) =>
                            setPageData((prev) => ({
                                ...prev,
                                pageModule: normalizePageModule(next),
                            }))
                        }
                    />
                ) : (
                    <ModuleSettings
                        item={selectedModule}
                        onChange={(next) => handleUpdateModule(selectedIndex as number, next)}
                    />
                )}
            </div>

            <Modal
                title="页面预览"
                open={previewOpen}
                footer={null}
                width={430}
                onCancel={() => setPreviewOpen(false)}
                className="dv-preview-modal"
            >
                <div className="dv-preview-scroll">
                    <div className="decorate-page-window dv-preview-window" style={pageStyle}>
                        <div className="theme-modules-warp">
                            <div className="list-item modules-item modules-item-topbar">
                                <PageHeaderView pageModule={pageData.pageModule}/>
                            </div>
                            <div className="gallery-list-ul">
                                {pageData.moduleList
                                    .filter((item) => item.isShow !== false)
                                    .map((item, index) => (
                                        <div
                                            className="list-item modules-item"
                                            key={`${item.moduleIndex ?? item.type}-${index}`}
                                        >
                                            <ModuleView item={item}/>
                                        </div>
                                    ))}
                            </div>
                        </div>
                    </div>
                </div>
                <Typography.Text
                    type="secondary"
                    style={{display: 'block', textAlign: 'center', marginTop: 10, fontSize: 12}}
                >
                    预览为已保存草稿的装修效果，未发布不会影响线上小程序
                </Typography.Text>
            </Modal>
        </div>
    );
}
