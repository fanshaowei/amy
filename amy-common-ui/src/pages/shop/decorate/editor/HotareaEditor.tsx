import {CloseOutlined, PlusOutlined} from '@ant-design/icons';
import {App, Button, Dropdown, Modal, Upload} from 'antd';
import {useEffect, useRef, useState} from 'react';
import type {CSSProperties, MouseEvent as ReactMouseEvent} from 'react';
import {uploadFile} from '@/services/common/file';
import {resolveNavImage} from '@/services/shop/decorate';
import type {NavLink} from '@/services/shop/decorate';
import {LinkSelectModal} from '../mobileDecorate/nav/LinkSelectModal';

/** 原版绘制区域的设计宽度（与 Uniapp / View.vue 中 size / 500 的换算一致） */
const DESIGN_WIDTH = 500;
/** 原版预览窗口宽度，用于保存 position 字段供小程序直接使用 */
const POSITION_REF_WIDTH = 375;
const MIN_AREA_SIZE = 30;
const HANDLES = ['nw', 'n', 'ne', 'e', 'se', 's', 'sw', 'w'] as const;
type HandleDir = typeof HANDLES[number];

type AreaItem = Record<string, any>;

interface HotareaEditorProps {
    items: Array<Record<string, any>>;
    onChange: (next: Array<Record<string, any>>) => void;
}

const clamp = (value: number, min: number, max: number) => {
    if (max < min) return min;
    return Math.min(Math.max(value, min), max);
};

const imageSrc = (raw?: string | null): string => {
    if (!raw) return '';
    let value = String(raw).trim();
    if (!value) return '';
    while (/^https?:\/\/oss\.tigshop\.com\/https?:\/\//i.test(value)) {
        value = value.replace(/^https?:\/\/oss\.tigshop\.com\//i, '');
    }
    if (/^(img|gallery)\//i.test(value)) return `https://oss.tigshop.com/${value}`;
    return resolveNavImage(value);
};

const cloneAreas = (list?: AreaItem[]): AreaItem[] =>
    Array.isArray(list) ? list.map((area) => ({...area})) : [];

/** 补齐链接结构与 data，使其与小程序 urlFormat / 原版热区链接格式一致 */
const normalizeHotareaLink = (link: NavLink): AreaItem => {
    const next: AreaItem = {...link};
    const rawId = next.data?.id ?? next.id;
    if (next.path === 'category') next.path = 'list';
    if (rawId !== undefined && rawId !== null && rawId !== '') {
        next.data = {
            ...(next.data || {}),
            id: rawId,
            name: next.name,
            path: next.path,
        };
    }
    if (next.path === 'custom') {
        next.appLink = next.appLink || next.link || '';
    }
    return next;
};

/** 保存时按原版 View.vue 的 375 预览宽度写入 position 字段 */
const withPosition = (area: AreaItem): AreaItem => {
    const left = Math.round(Number(area.left) || 0);
    const top = Math.round(Number(area.top) || 0);
    const width = Math.round(Number(area.width) || 0);
    const height = Math.round(Number(area.height) || 0);
    const scale = POSITION_REF_WIDTH / DESIGN_WIDTH;
    return {
        ...area,
        left,
        top,
        width,
        height,
        position: `width:${width * scale}px;height:${height * scale}px;top:${top * scale}px;left:${left * scale}px`,
    };
};

function HotareaThumb({
    pic,
    onOpen,
    onRemove,
    onReplace,
}: {
    pic: Record<string, any>;
    onOpen: () => void;
    onRemove: () => void;
    onReplace: (file: File) => void;
}) {
    const boxRef = useRef<HTMLDivElement | null>(null);
    const [width, setWidth] = useState(0);
    const hasImage = Boolean(pic.picUrl);

    useEffect(() => {
        const el = boxRef.current;
        if (!el) return undefined;
        const update = () => setWidth(el.offsetWidth || 0);
        update();
        const observer = typeof ResizeObserver !== 'undefined' ? new ResizeObserver(update) : null;
        observer?.observe(el);
        window.addEventListener('resize', update);
        return () => {
            observer?.disconnect();
            window.removeEventListener('resize', update);
        };
    }, [hasImage]);

    const scale = width > 0 ? width / DESIGN_WIDTH : 0;
    const areas: AreaItem[] = Array.isArray(pic.hotarea) ? pic.hotarea : [];

    return (
        <div className="dec-pic-group-item">
            <div className="dec-pic-group-item-con">
                <div className="item-image">
                    <div className="item-image-con" ref={boxRef}>
                        {hasImage ? (
                            <img
                                className="item-image-src"
                                src={imageSrc(pic.picUrl)}
                                alt={pic.picName || ''}
                                onClick={onOpen}
                            />
                        ) : (
                            <div className="dv-hotarea-thumb-empty">暂无图片</div>
                        )}
                        {hasImage
                            ? areas.map((area, index) => (
                                  <div
                                      key={index}
                                      className="image-hotarea-link"
                                      style={{
                                          width: Number(area.width || 0) * scale,
                                          height: Number(area.height || 0) * scale,
                                          top: Number(area.top || 0) * scale,
                                          left: Number(area.left || 0) * scale,
                                      }}
                                      onClick={onOpen}
                                  >
                                      <span className="area_box_con_text">{area.link?.name || ''}</span>
                                  </div>
                              ))
                            : null}
                        <Upload
                            accept="image/*"
                            showUploadList={false}
                            beforeUpload={(file) => {
                                onReplace(file);
                                return false;
                            }}
                        >
                            <span className="change-image">更换图片</span>
                        </Upload>
                    </div>
                </div>
                <div className="del-item" onClick={onRemove} title="删除热图">
                    <CloseOutlined/>
                </div>
            </div>
        </div>
    );
}

/** 对齐原版 components/decorate/src/ImageHotarea.vue + mobile/imageHotarea/Edit.vue */
export function HotareaEditor({items, onChange}: HotareaEditorProps) {
    const {message} = App.useApp();
    const list = Array.isArray(items) ? items : [];
    const listRef = useRef(list);
    listRef.current = list;

    const [editorIndex, setEditorIndex] = useState<number | null>(null);
    const [draftAreas, setDraftAreas] = useState<AreaItem[]>([]);
    const [selectedArea, setSelectedArea] = useState<number | null>(null);
    const [linkIndex, setLinkIndex] = useState<number | null>(null);
    const [uploading, setUploading] = useState(false);

    const boxRef = useRef<HTMLDivElement | null>(null);
    const uploadingRef = useRef(false);

    const currentPic = editorIndex !== null ? list[editorIndex] : null;
    const currentImage = currentPic ? imageSrc(currentPic.picUrl) : '';

    useEffect(() => {
        if (editorIndex === null) return undefined;
        const previous = document.body.style.overflow;
        return () => {
            document.body.style.overflow = previous;
        };
    }, [editorIndex]);

    const updatePicAt = (index: number, patch: Record<string, any>) => {
        const next = listRef.current.map((pic, i) => (i === index ? {...pic, ...patch} : pic));
        listRef.current = next;
        onChange(next);
    };

    const openEditor = (index: number) => {
        const pic = listRef.current[index];
        if (!pic?.picUrl) return;
        setEditorIndex(index);
        setDraftAreas(cloneAreas(pic.hotarea));
        setSelectedArea(null);
    };

    const closeEditor = () => {
        setEditorIndex(null);
        setDraftAreas([]);
        setSelectedArea(null);
        setLinkIndex(null);
    };

    const saveAreas = () => {
        if (editorIndex === null) return;
        updatePicAt(editorIndex, {hotarea: draftAreas.map(withPosition)});
        closeEditor();
    };

    const addArea = () => {
        const next = [...draftAreas, {height: 100, width: 100, left: 10, top: 10}];
        setDraftAreas(next);
        setSelectedArea(next.length - 1);
    };

    const removeArea = (index: number) => {
        setDraftAreas((prev) => prev.filter((_, i) => i !== index));
        setSelectedArea(null);
    };

    const replaceImage = async (index: number, file: File) => {
        try {
            const res = await uploadFile(file);
            const url = res?.data?.url;
            if (!url) {
                message.error('图片上传失败');
                return;
            }
            updatePicAt(index, {
                picUrl: url,
                picThumb: url,
                picName: res?.data?.name || file.name,
            });
        } catch (e) {
            message.error('图片上传失败');
        }
    };

    const uploadNewImages = async (files: File[]) => {
        if (!files.length) return;
        setUploading(true);
        try {
            const added: Array<Record<string, any>> = [];
            for (const file of files) {
                try {
                    const res = await uploadFile(file);
                    const url = res?.data?.url;
                    if (!url) continue;
                    added.push({
                        picId: 0,
                        picThumb: url,
                        picUrl: url,
                        picName: res?.data?.name || file.name,
                        hotarea: [],
                    });
                } catch (e) {
                    message.error(`图片上传失败：${file.name}`);
                }
            }
            if (added.length) {
                const next = [...listRef.current, ...added];
                listRef.current = next;
                onChange(next);
            }
        } finally {
            setUploading(false);
        }
    };

    const removePic = (index: number) => {
        const next = listRef.current.filter((_, i) => i !== index);
        listRef.current = next;
        onChange(next);
    };

    /** 按当前指针位移换算成 500 宽设计坐标的增量 */
    const getScale = () => {
        const rect = boxRef.current?.getBoundingClientRect();
        const width = rect?.width || DESIGN_WIDTH;
        const height = rect?.height || 300;
        const ratio = DESIGN_WIDTH / width;
        return {ratio, maxHeight: height * ratio};
    };

    const startDrag = (e: ReactMouseEvent<HTMLDivElement>, index: number) => {
        if (e.button !== 0) return;
        e.stopPropagation();
        e.preventDefault();
        setSelectedArea(index);
        const startArea = draftAreas[index];
        if (!startArea) return;
        const {ratio, maxHeight} = getScale();
        const startX = e.clientX;
        const startY = e.clientY;
        const areaWidth = Number(startArea.width) || 0;
        const areaHeight = Number(startArea.height) || 0;

        const onMove = (ev: MouseEvent) => {
            const dx = (ev.clientX - startX) * ratio;
            const dy = (ev.clientY - startY) * ratio;
            const left = clamp(Math.round((Number(startArea.left) || 0) + dx), 0, DESIGN_WIDTH - areaWidth);
            const top = clamp(Math.round((Number(startArea.top) || 0) + dy), 0, maxHeight - areaHeight);
            setDraftAreas((prev) => prev.map((area, i) => (i === index ? {...area, left, top} : area)));
        };
        const onUp = () => {
            window.removeEventListener('mousemove', onMove);
            window.removeEventListener('mouseup', onUp);
        };
        window.addEventListener('mousemove', onMove);
        window.addEventListener('mouseup', onUp);
    };

    const startResize = (e: ReactMouseEvent<HTMLElement>, index: number, dir: HandleDir) => {
        if (e.button !== 0) return;
        e.stopPropagation();
        e.preventDefault();
        setSelectedArea(index);
        const startArea = draftAreas[index];
        if (!startArea) return;
        const {ratio, maxHeight} = getScale();
        const startX = e.clientX;
        const startY = e.clientY;
        const startLeft = Number(startArea.left) || 0;
        const startTop = Number(startArea.top) || 0;
        const startWidth = Number(startArea.width) || 0;
        const startHeight = Number(startArea.height) || 0;
        const startRight = startLeft + startWidth;
        const startBottom = startTop + startHeight;

        const onMove = (ev: MouseEvent) => {
            const dx = (ev.clientX - startX) * ratio;
            const dy = (ev.clientY - startY) * ratio;
            let left = startLeft;
            let top = startTop;
            let right = startRight;
            let bottom = startBottom;

            if (dir.includes('e')) {
                right = clamp(Math.round(startRight + dx), startLeft + MIN_AREA_SIZE, DESIGN_WIDTH);
            }
            if (dir.includes('w')) {
                left = clamp(Math.round(startLeft + dx), 0, startRight - MIN_AREA_SIZE);
            }
            if (dir.includes('s')) {
                bottom = clamp(Math.round(startBottom + dy), startTop + MIN_AREA_SIZE, maxHeight);
            }
            if (dir.includes('n')) {
                top = clamp(Math.round(startTop + dy), 0, startBottom - MIN_AREA_SIZE);
            }

            const nextArea = {
                ...startArea,
                left,
                top,
                width: Math.max(MIN_AREA_SIZE, right - left),
                height: Math.max(MIN_AREA_SIZE, bottom - top),
            };
            setDraftAreas((prev) => prev.map((area, i) => (i === index ? nextArea : area)));
        };
        const onUp = () => {
            window.removeEventListener('mousemove', onMove);
            window.removeEventListener('mouseup', onUp);
        };
        window.addEventListener('mousemove', onMove);
        window.addEventListener('mouseup', onUp);
    };

    const handleLinkOk = (link: NavLink) => {
        if (linkIndex === null) return;
        const normalized = normalizeHotareaLink(link);
        setDraftAreas((prev) => prev.map((area, i) => (i === linkIndex ? {...area, link: normalized} : area)));
        setLinkIndex(null);
    };

    return (
        <div className="dec-edit-group dec-edit-group-block">
            <div className="dec-edit-group-desc">
                <div className="pic-change-desc">提示：添加图片后，点击图片进入绘制</div>
            </div>
            <div className="dec-edit-group-con">
                <div className="dec-pic-group dec-pic-hotarea-group">
                    <div className="dec-pic-group-list">
                        {list.map((pic, index) => (
                            <HotareaThumb
                                key={index}
                                pic={pic}
                                onOpen={() => openEditor(index)}
                                onRemove={() => removePic(index)}
                                onReplace={(file) => void replaceImage(index, file)}
                            />
                        ))}
                    </div>
                    <div className="dec-pic-add-con">
                        <Upload
                            accept="image/*"
                            multiple
                            showUploadList={false}
                            beforeUpload={(file, fileList) => {
                                if (uploadingRef.current) return false;
                                uploadingRef.current = true;
                                const files: File[] = (fileList && fileList.length ? fileList : [file]).map(
                                    (item) => item as File,
                                );
                                void uploadNewImages(files).finally(() => {
                                    uploadingRef.current = false;
                                });
                                return false;
                            }}
                        >
                            <div className="dec-pic-add-btn">
                                <PlusOutlined/>
                                <span style={{marginLeft: 6}}>{uploading ? '上传中...' : '添加新热图'}</span>
                            </div>
                        </Upload>
                    </div>
                </div>
            </div>

            <Modal
                title="绘制热区"
                width={500}
                open={editorIndex !== null}
                onCancel={closeEditor}
                maskClosable={false}
                className="dv-hotarea-modal"
                footer={
                    <div className="dv-hotarea-footer">
                        <Button onClick={addArea}>添加区域</Button>
                        <span style={{marginLeft: 8}}>
                            <Button type="primary" onClick={saveAreas} style={{marginRight: 8}}>
                                保存
                            </Button>
                            <Button onClick={closeEditor}>取消</Button>
                        </span>
                    </div>
                }
            >
                <div className="hotarea-edit-dialog-warp">
                    <div className="hotarea-edit-dialog-con">
                        <div className="dv-hotarea-tip">拖动区域移动位置，拖拽边框调整大小；右键或双击区域可编辑链接</div>
                        <div className="hotarea-edit-box-wrap">
                            <div className="hotarea-edit-box" ref={boxRef}>
                                {currentImage ? (
                                    <img className="bgImg" src={currentImage} alt=""/>
                                ) : (
                                    <div className="dv-hotarea-placeholder">请先上传热图图片</div>
                                )}
                                <div className="hotarea-edit-box-area">
                                    {draftAreas.map((area, index) => {
                                        const active = selectedArea === index;
                                        const style: CSSProperties = {
                                            width: Number(area.width) || 0,
                                            height: Number(area.height) || 0,
                                            top: Number(area.top) || 0,
                                            left: Number(area.left) || 0,
                                        };
                                        return (
                                            <Dropdown
                                                key={index}
                                                trigger={['contextMenu']}
                                                menu={{
                                                    items: [
                                                        {key: 'link', label: area.link ? '编辑链接' : '选择链接'},
                                                        {key: 'delete', label: '删除区域', danger: true},
                                                    ],
                                                    onClick: ({key}) => {
                                                        if (key === 'link') setLinkIndex(index);
                                                        if (key === 'delete') removeArea(index);
                                                    },
                                                }}
                                            >
                                                <div
                                                    className={`dv-hotarea-area${active ? ' active' : ''}`}
                                                    style={style}
                                                    onMouseDown={(e) => startDrag(e, index)}
                                                    onDoubleClick={(e) => {
                                                        e.stopPropagation();
                                                        setSelectedArea(index);
                                                        setLinkIndex(index);
                                                    }}
                                                    onContextMenu={() => setSelectedArea(index)}
                                                >
                                                    <div className="area-bg">
                                                        <span className="area_box_con_text">
                                                            {area.link?.name || '右键编辑'}
                                                        </span>
                                                    </div>
                                                    {active
                                                        ? HANDLES.map((dir) => (
                                                              <span
                                                                  key={dir}
                                                                  className={`dv-hotarea-handle dv-hotarea-handle-${dir}`}
                                                                  onMouseDown={(e) => startResize(e, index, dir)}
                                                              />
                                                          ))
                                                        : null}
                                                </div>
                                            </Dropdown>
                                        );
                                    })}
                                </div>
                            </div>
                        </div>
                    </div>
                </div>
            </Modal>

            <LinkSelectModal
                open={linkIndex !== null}
                value={linkIndex !== null ? draftAreas[linkIndex]?.link : undefined}
                onCancel={() => setLinkIndex(null)}
                onOk={handleLinkOk}
            />
        </div>
    );
}
