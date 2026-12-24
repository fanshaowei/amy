import {PlusOutlined, SearchOutlined, ShoppingCartOutlined} from '@ant-design/icons';
import {useEffect, useRef, useState} from 'react';
import type {CSSProperties, ReactNode} from 'react';
import {listMobileCatNav, resolveNavImage} from '@/services/shop/decorate';
import type {DecorateModuleItem} from '@/services/shop/decorate';
import {listProducts} from '@/services/shop/product';
import {listSeckillsForDecorate} from '@/services/shop/seckill';
import icoNotice from './img/ico-gonggao.png';
import {defaultFrame, defaultTitle} from './defaults';

/* ============================================================
 * 以下渲染结构 / class 名对齐原版 Tigshop-Admin
 * views/decorate/decorate/src/modules/mobile/*\/View.vue
 * 样式复用同目录 legacy/module.less（原版 module.less）
 * ============================================================ */

const toNum = (value: any, fallback = 0): number => {
    const num = Number(value);
    return Number.isFinite(num) ? num : fallback;
};

const imgSrc = (raw?: string | null): string => {
    if (!raw) return '';
    let value = String(raw).trim();
    if (!value) return '';
    // 兼容历史数据里重复拼接的 OSS 前缀：https://oss.tigshop.com/https://oss.tigshop.com/...
    while (/^https?:\/\/oss\.tigshop\.com\/https?:\/\//i.test(value)) {
        value = value.replace(/^https?:\/\/oss\.tigshop\.com\//i, '');
    }
    // 原版演示数据里部分图片为相对 OSS key（img/gallery/...），预览按 OSS 地址解析
    if (/^(img|gallery)\//i.test(value)) return `https://oss.tigshop.com/${value}`;
    return resolveNavImage(value);
};

const frameRootStyle = (frame: Record<string, any>): CSSProperties => ({
    paddingLeft: toNum(frame.boxPadding, 10),
    paddingRight: toNum(frame.boxPadding, 10),
    paddingTop: toNum(frame.boxPaddingTop, 5),
    paddingBottom: toNum(frame.boxPaddingBottom, 5),
});

const frameContentStyle = (frame: Record<string, any>): CSSProperties => ({
    padding: toNum(frame.innerPadding, 0),
    ...(frame.backgroundColor ? {backgroundColor: frame.backgroundColor} : {}),
    borderRadius: toNum(frame.boxRadius, 0),
});

const titleOf = (module: Record<string, any>): Record<string, any> => {
    const raw = module.title;
    return raw && typeof raw === 'object' && !Array.isArray(raw) ? {...defaultTitle, ...raw} : {...defaultTitle};
};

const frameOf = (module: Record<string, any>): Record<string, any> => ({
    ...defaultFrame,
    ...(module.frame || {}),
});

const priceText = (value: any): string => `¥${(Number(value) || 0).toFixed(2)}`;

function chunk<T>(list: T[], size: number): T[][] {
    const step = Math.max(1, size);
    const pages: T[][] = [];
    for (let i = 0; i < list.length; i += step) pages.push(list.slice(i, i + step));
    return pages;
}

/** 轻量轮播：对齐原版 Swiper（横向滑动过渡、3000ms 自动播放、悬停暂停、可点击圆点） */
function MiniSwiper({
    pages,
    renderPage,
    pageColor,
    className,
    dotsClass = 'swiper-pagination',
}: {
    pages: any[];
    renderPage: (page: any, index: number) => ReactNode;
    pageColor?: string;
    className?: string;
    dotsClass?: string;
}) {
    const count = pages.length;
    const [index, setIndex] = useState(0);
    const [paused, setPaused] = useState(false);
    const rootRef = useRef<HTMLDivElement | null>(null);
    const safeIndex = count ? Math.min(index, count - 1) : 0;
    // 对齐原版 Swiper pauseOnMouseEnter（用原生监听避免画布合成事件被上层拦截）
    useEffect(() => {
        const el = rootRef.current;
        if (!el) return undefined;
        const onEnter = () => setPaused(true);
        const onLeave = () => setPaused(false);
        el.addEventListener('mouseenter', onEnter);
        el.addEventListener('mouseleave', onLeave);
        return () => {
            el.removeEventListener('mouseenter', onEnter);
            el.removeEventListener('mouseleave', onLeave);
        };
    }, []);
    useEffect(() => {
        if (count <= 1 || paused) return undefined;
        const timer = window.setInterval(() => {
            setIndex((prev) => (prev + 1) % count);
        }, 3000);
        return () => window.clearInterval(timer);
    }, [count, paused]);
    useEffect(() => {
        if (index >= count) setIndex(0);
    }, [index, count]);
    if (!count) return null;
    return (
        <div
            ref={rootRef}
            className={`dv-swiper ${className || ''}`}
        >
            <div
                className="dv-swiper-track"
                style={{transform: `translateX(-${safeIndex * 100}%)`}}
            >
                {pages.map((page, i) => (
                    <div className="dv-swiper-slide" key={i}>
                        {renderPage(page, i)}
                    </div>
                ))}
            </div>
            {count > 1 ? (
                <div className="swiper-pagination-con">
                    <div className={dotsClass}>
                        {pages.map((_, i) => (
                            <span
                                key={i}
                                className={`swiper-pagination-bullet${i === safeIndex ? ' swiper-pagination-bullet-active' : ''}`}
                                style={i === safeIndex ? {backgroundColor: pageColor || '#333'} : undefined}
                                onClick={() => setIndex(i)}
                            />
                        ))}
                    </div>
                </div>
            ) : null}
        </div>
    );
}

function CommonTitle({title}: {title: Record<string, any>}) {
    if (!Number(title.showTitle)) return null;
    const radius = toNum(title.titleRadius, 0);
    const style: CSSProperties = {
        ...(title.titleBackground2
            ? {background: `linear-gradient(to right, ${title.titleBackground || 'transparent'}, ${title.titleBackground2})`}
            : title.titleBackground
              ? {backgroundColor: title.titleBackground}
              : {}),
        borderRadius: `${radius}px ${radius}px 0 0`,
    };
    return (
        <div className={`image-ad-title ad-title_style__${title.titleStyle || 1}`} style={style}>
            <div className="image-ad-title-l">
                {title.titleBackgroundPic?.picThumb ? (
                    <img className="image-ad-title-img" src={imgSrc(title.titleBackgroundPic.picThumb)} alt=""/>
                ) : null}
                <div className="image-ad-title-h" style={title.titleColor ? {color: title.titleColor} : undefined}>
                    {title.titleText}
                </div>
                <div className="image-ad-title-d" style={title.descColor ? {color: title.descColor} : undefined}>
                    {title.descText}
                </div>
            </div>
            {Number(title.showMore) ? (
                <div className="image-ad-title-r">
                    <div className="more-link">
                        <span style={title.moreColor ? {color: title.moreColor} : undefined}>更多</span>
                        <span className="dv-more-arrow" style={title.moreColor ? {color: title.moreColor} : undefined}>
                            ›
                        </span>
                    </div>
                </div>
            ) : null}
        </div>
    );
}

function EmptyBlock({text, goods}: {text: string; goods?: boolean}) {
    return (
        <div className="module-ad-empty empty-image_ad">
            <div className={goods ? 'image-empty-goods-bg' : 'image-empty-bg'}/>
            <div className="desc">{text}</div>
        </div>
    );
}

/* ------------------------------ 图片广告 ------------------------------ */
function ImageAdView({module}: {module: Record<string, any>}) {
    const frame = frameOf(module);
    const title = titleOf(module);
    const picList: Array<Record<string, any>> = Array.isArray(module.picList) ? module.picList : [];
    const picType = toNum(module.picType, 1);
    const picPageType = toNum(module.picPageType, 1);
    const picRadioStyle = toNum(module.picRadioStyle, 1);
    const preview = Math.max(1, toNum(module.swiperPreView, 1));
    const imgPadding = toNum(module.imgPadding, 0);

    const renderItem = (pic: Record<string, any>, index: number) => (
        <div className="image-ad-item" key={`${pic.picUrl || 'img'}-${index}`}>
            <div className="item-content" style={{padding: imgPadding}}>
                <div className="item-img-a">
                    <img className="item-img" src={imgSrc(pic.picUrl)} alt=""/>
                </div>
            </div>
        </div>
    );

    return (
        <div
            className={`module-ad-con module-image_ad ad-pic_type__${picType} ad-pic_page_type__${picPageType} ad-radio_style__${picRadioStyle}`}
            style={frameRootStyle(frame)}
        >
            <div className="module-ad-content" style={frameContentStyle(frame)}>
                <CommonTitle title={title}/>
                {picList.length === 0 ? (
                    <EmptyBlock text="点击添加图片广告"/>
                ) : (
                    <div className="image-ad-warp" style={{padding: toNum(frame.innerPadding, 0)}}>
                        <div className="image-ad-con">
                            {picType === 2 ? (
                                <MiniSwiper
                                    pageColor={module.swiperPageColor || undefined}
                                    pages={
                                        preview === 1
                                            ? picList.map((pic) => [pic])
                                            : chunk(picList, preview)
                                    }
                                    renderPage={(page: Array<Record<string, any>>) =>
                                        preview === 1 ? (
                                            renderItem(page[0]!, 0)
                                        ) : (
                                            <div
                                                className="swiper-main"
                                                style={{
                                                    display: 'grid',
                                                    gridTemplateColumns: `repeat(${preview}, 1fr)`,
                                                    columnGap: imgPadding,
                                                    width: '100%',
                                                    boxSizing: 'border-box',
                                                }}
                                            >
                                                {page.map((pic, index) => renderItem(pic, index))}
                                            </div>
                                        )
                                    }
                                />
                            ) : (
                                picList.map((pic, index) => renderItem(pic, index))
                            )}
                        </div>
                    </div>
                )}
            </div>
        </div>
    );
}

/* ------------------------------ 图片魔方 ------------------------------ */
function ImageSquareAdView({module}: {module: Record<string, any>}) {
    const frame = frameOf(module);
    const title = titleOf(module);
    const picList: Array<Record<string, any>> = Array.isArray(module.picList) ? module.picList : [];
    const picType = toNum(module.picType, 1);
    const picPageType = toNum(module.picPageType, 1);
    const picRadioStyle = toNum(module.picRadioStyle, 1);
    const imgPadding = toNum(module.imgPadding, 0);

    const item = (pic?: Record<string, any>, key?: string | number) => (
        <div className="image-ad-item" key={key}>
            <div className="item-content" style={{padding: imgPadding}}>
                <div className="item-img-a">
                    <img className="item-img" src={imgSrc(pic?.picUrl)} alt=""/>
                </div>
            </div>
        </div>
    );

    let content: ReactNode;
    if (picType === 5) {
        content = (
            <div className="image-square-layout">
                {item(picList[0], 0)}
                <div className="grid-layout-2">
                    {item(picList[1], 1)}
                    {item(picList[2], 2)}
                </div>
            </div>
        );
    } else if (picType === 7) {
        content = (
            <div className="image-square-layout2">
                {item(picList[0], 0)}
                <div className="grid-layout-2">
                    {item(picList[1], 1)}
                    {item(picList[2], 2)}
                </div>
            </div>
        );
    } else if (picType === 6) {
        content = (
            <div className="image-square-layout image-square-layout3">
                {item(picList[0], 0)}
                <div className="grid-layout-2">
                    <div>{item(picList[1], 1)}</div>
                    <div className="grid-layout-3">
                        {item(picList[2], 2)}
                        {item(picList[3], 3)}
                    </div>
                </div>
            </div>
        );
    } else {
        content = <div className={`image-square-layout-${picType}`}>{picList.map((pic, i) => item(pic, i))}</div>;
    }

    return (
        <div
            className={`module-ad-con module-image_ad ad-pic_type__ ad-pic_page_type__${picPageType} ad-radio_style__${picRadioStyle}`}
            style={frameRootStyle(frame)}
        >
            <div className="module-ad-content" style={frameContentStyle(frame)}>
                <CommonTitle title={title}/>
                {picList.length === 0 ? (
                    <EmptyBlock text="点击添加模块图片广告"/>
                ) : (
                    <div className="image-ad-warp" style={{padding: toNum(frame.innerPadding, 0)}}>
                        <div className="image-ad-con">{content}</div>
                    </div>
                )}
            </div>
        </div>
    );
}

/* ------------------------------ 热图绘制 ------------------------------ */
function ImageHotareaView({module}: {module: Record<string, any>}) {
    const frame = frameOf(module);
    const title = titleOf(module);
    const picList: Array<Record<string, any>> = Array.isArray(module.picList) ? module.picList : [];
    const imgPadding = toNum(module.imgPadding, 0);
    const containerRef = useRef<HTMLDivElement | null>(null);
    const [width, setWidth] = useState(0);
    useEffect(() => {
        const el = containerRef.current;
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
    }, []);
    const scale = (size: number) => (width / 500) * size;

    return (
        <div
            className="module-ad-con module-image_hotarea module-image_ad"
            style={frameRootStyle(frame)}
        >
            <div className="module-ad-content" style={frameContentStyle(frame)}>
                {picList.length === 0 ? (
                    <EmptyBlock text="点击添加热图绘制"/>
                ) : null}
                <CommonTitle title={title}/>
                <div className="image-ad-warp image-hotarea-warp" style={{padding: toNum(frame.innerPadding, 0)}}>
                    <div className="image-ad-con" ref={containerRef}>
                        {picList.map((pic, index) => (
                            <div className="image-ad-item" key={index}>
                                <div className="item-content" style={{padding: imgPadding}}>
                                    <div className="item-content-hotatrea">
                                        <img
                                            className="item-img-bg"
                                            alt={pic.picTitle || ''}
                                            src={imgSrc(pic.picUrl)}
                                            style={{display: 'block'}}
                                        />
                                        {Array.isArray(pic.hotarea)
                                            ? pic.hotarea.map((area: Record<string, any>, i: number) => (
                                                  <div
                                                      key={i}
                                                      className="image-hotarea-link"
                                                      style={{
                                                          width: scale(toNum(area.width)),
                                                          height: scale(toNum(area.height)),
                                                          top: scale(toNum(area.top)),
                                                          left: scale(toNum(area.left)),
                                                      }}
                                                  >
                                                      <span className="area_box_con_text">
                                                          {area.link?.name || ''}
                                                      </span>
                                                  </div>
                                              ))
                                            : null}
                                    </div>
                                </div>
                            </div>
                        ))}
                    </div>
                </div>
            </div>
        </div>
    );
}

/* ------------------------------ 图文导航 ------------------------------ */
function ImageNavView({module}: {module: Record<string, any>}) {
    const frame = frameOf(module);
    const picList: Array<Record<string, any>> = Array.isArray(module.picList) ? module.picList : [];
    const navType = toNum(module.navType, 1);
    const navStyle = toNum(module.navStyle, 1);
    const rowNum = Math.max(1, toNum(module.rowNum, 4));
    const colNum = Math.max(1, toNum(module.colNum, 2));
    const imgPadding = toNum(module.imgPadding, 8);
    const radioStyle = toNum(module.radioStyle, 1);
    const picPageType = toNum(module.picPageType, 1);

    const showImg = navStyle === 1 || navStyle === 2;
    const showText = navStyle === 1 || navStyle === 3;

    return (
        <div
            className={`img-nav-pic module-ad-con module-image_ad ad-pic_type__2 ad-pic_page_type__${picPageType} ad-radio_style__${radioStyle}`}
            style={frameRootStyle(frame)}
        >
            <div
                className="module-ad-content"
                style={{...frameContentStyle(frame), padding: toNum(frame.innerPadding, 0)}}
            >
                {picList.length === 0 ? (
                    <EmptyBlock text="点击添加图文导航"/>
                ) : navType === 1 ? (
                    <div
                        className="imagenav-main"
                        style={{
                            display: 'grid',
                            gridTemplateColumns: `repeat(${rowNum}, 1fr)`,
                            gridTemplateRows: `repeat(${colNum}, 1fr)`,
                            columnGap: imgPadding,
                            boxSizing: 'border-box',
                        }}
                    >
                        {picList.map((pic, index) => (
                            <div className="imagenav-main-item" key={index}>
                                {showImg ? (
                                    <img
                                        className={`imagenav-item-img img-radius${navStyle === 2 ? ' img-height' : ''}`}
                                        src={imgSrc(pic.picUrl)}
                                        alt=""
                                    />
                                ) : null}
                                {showText ? <div className="imagenav-item-text">{pic.picTitle}</div> : null}
                            </div>
                        ))}
                    </div>
                ) : (
                    <div className="image-ad-warp">
                        <div className="image-ad-con">
                            <MiniSwiper
                                pageColor={module.swiperPageColor || undefined}
                                pages={chunk(picList, rowNum * colNum)}
                                renderPage={(page: Array<Record<string, any>>) => (
                                    <div
                                        className="swiper-main"
                                        style={{
                                            display: 'grid',
                                            gridTemplateColumns: `repeat(${rowNum}, 1fr)`,
                                            columnGap: imgPadding,
                                            width: '100%',
                                            boxSizing: 'border-box',
                                            paddingBottom: 10,
                                        }}
                                    >
                                        {page.map((pic, index) => (
                                            <div className="swiper-item" key={index}>
                                                {showImg ? (
                                                    <img className="img-radius" src={imgSrc(pic.picUrl)} alt=""/>
                                                ) : null}
                                                {showText ? (
                                                    <div className="imagenav-item-text">{pic.picTitle}</div>
                                                ) : null}
                                            </div>
                                        ))}
                                    </div>
                                )}
                            />
                        </div>
                    </div>
                )}
            </div>
        </div>
    );
}

/* ------------------------------ 商品 ------------------------------ */
function BuyButton({style}: {style: number}) {
    if (style === 0) return null;
    if (style === 5 || style === 6) return <span>购买</span>;
    if (style === 7 || style === 8) return <span>马上抢</span>;
    if (style === 3 || style === 4) return <PlusOutlined className="iconh5-style"/>;
    return <ShoppingCartOutlined className="iconh5-style"/>;
}

function ProductItem({item, module}: {item: Record<string, any>; module: Record<string, any>}) {
    const goodsPadding = toNum(module.goodsPadding, 5);
    const buyBtnStyle = toNum(module.buyBtnStyle, 1);
    return (
        <div className="goods-ad-item">
            <div className="item-content" style={{padding: goodsPadding}}>
                <div className="item-con">
                    <div className="item-photo">
                        <a className="item-image-a">
                            <img src={imgSrc(item.picThumb || item.picUrl)} alt=""/>
                        </a>
                    </div>
                    <div className="item-info">
                        <div className="item-name">
                            {module.showName ? (
                                <a className="item-name-a">{item.productName || '商品名称'}</a>
                            ) : null}
                            {module.showBrief ? <a className="item-brief">商品描述</a> : null}
                        </div>
                        {module.showPrice ? (
                            <div className="item-action">
                                <div className="item-price">
                                    <b className="price_format">{priceText(item.productPrice)}</b>
                                </div>
                                <div className="item-buy">
                                    <a className="buy-btn lyecs-buyBtn">
                                        <BuyButton style={buyBtnStyle}/>
                                    </a>
                                </div>
                            </div>
                        ) : null}
                    </div>
                </div>
            </div>
        </div>
    );
}

const PRODUCT_SELECT_KEYS = (module: Record<string, any>) => JSON.stringify(module.products || {});

function ProductView({module}: {module: Record<string, any>}) {
    const frame = frameOf(module);
    const title = titleOf(module);
    const [productList, setProductList] = useState<Array<Record<string, any>> | null>(null);
    const selectKey = PRODUCT_SELECT_KEYS(module);

    useEffect(() => {
        let alive = true;
        const run = async () => {
            try {
                const products = module.products || {};
                const selectType = toNum(products.productSelectType, 1);
                const count = Math.max(1, toNum(products.productNumber, 6));
                const params: Record<string, any> = {
                    productStatus: 1,
                    checkStatus: 1,
                    pageNum: 1,
                    pageSize: Math.max(60, count),
                };
                if (selectType === 2 && toNum(products.productCategoryId, 0) > 0) {
                    params.categoryId = products.productCategoryId;
                }
                const page = await listProducts(params);
                let rows = page.rows || [];
                let limit = Math.min(count, 12);
                if (selectType === 1) {
                    const ids = (Array.isArray(products.productIds) ? products.productIds : [])
                        .map((id: any) => Number(id))
                        .filter(Boolean);
                    if (ids.length) {
                        const hit = rows.filter((row) => ids.includes(Number(row.productId)));
                        if (hit.length) {
                            rows = hit;
                            limit = Math.min(count, 12);
                        } else {
                            // 本地测试数据商品 ID 与原版演示数据不一致时，回退展示在售商品以便预览版式
                            limit = Math.min(ids.length, 9);
                        }
                    }
                }
                if (alive) setProductList(rows.slice(0, limit));
            } catch {
                if (alive) setProductList([]);
            }
        };
        void run();
        return () => {
            alive = false;
        };
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [selectKey, module.style]);

    const style = toNum(module.style, 1);
    const buyBtnStyle = toNum(module.buyBtnStyle, 1);
    const goodsStyle = toNum(module.goodsStyle, 1);
    const goodsRadioStyle = toNum(module.goodsRadioStyle, 1);
    const textAlign = toNum(module.textAlign, 1);
    const textWeight = toNum(module.textWeight, 1);
    const goodsNameRow = toNum(module.goodsNameRow, 2);
    const goodsNamePadding = toNum(module.goodsNamePadding, 1);
    const m = module;
    const contentStyle: CSSProperties = {
        ...frameContentStyle(frame),
        ...(m.backgroundColor ? {backgroundColor: m.backgroundColor} : {}),
        marginLeft: toNum(m.boxPadding, 10),
        marginRight: toNum(m.boxPadding, 10),
        marginTop: toNum(m.boxPaddingTop, 5),
        marginBottom: toNum(m.boxPaddingBottom, 5),
        borderRadius: toNum(m.boxRadius, 0),
        padding: toNum(m.innerPadding, 0),
    };

    return (
        <div
            className={`module-ad-con module-goods_ad ad-style__${style} ad-buy_btn_style__${buyBtnStyle} ad-goods_style__${goodsStyle} ad-goods_radio_style__${goodsRadioStyle} ad-text_align__${textAlign} ad-text_weight__${textWeight} ad-goods_name_row__${goodsNameRow} ad-goods_name_padding__${goodsNamePadding} ad-goods-title_style__${title.titleStyle || 1}`}
            style={frameRootStyle(frame)}
        >
            <div className="module-ad-content" style={contentStyle}>
                {productList && productList.length === 0 ? <EmptyBlock text="点击添加商品" goods/> : null}
                <CommonTitle title={title}/>
                <div className="goods-ad-warp">
                    <div className="goods-ad-con">
                        {productList
                            ? style === 7
                                ? (
                                      <MiniSwiper
                                          pageColor={module.swiperPageColor || undefined}
                                          pages={chunk(productList, 3)}
                                          renderPage={(page: Array<Record<string, any>>) => (
                                              <>
                                                  {page.map((item, index) => (
                                                      <ProductItem
                                                          key={`${item.productId || index}-${index}`}
                                                          item={item}
                                                          module={module}
                                                      />
                                                  ))}
                                              </>
                                          )}
                                      />
                                  )
                                : productList.map((item, index) => (
                                      <ProductItem key={`${item.productId || index}-${index}`} item={item} module={module}/>
                                  ))
                            : null}
                    </div>
                </div>
            </div>
        </div>
    );
}

/* ------------------------------ 公告 ------------------------------ */
function NoticeView({module}: {module: Record<string, any>}) {
    const frame = frameOf(module);
    const ico = module.icoPic?.picUrl ? imgSrc(module.icoPic.picUrl) : icoNotice;
    return (
        <div className="module-ad-con module-notice" style={frameRootStyle(frame)}>
            <div className="notice-ad-warp">
                <div
                    className="notice-con"
                    style={{
                        ...(frame.backgroundColor ? {backgroundColor: frame.backgroundColor} : {}),
                        borderRadius: toNum(frame.boxRadius, 0),
                    }}
                >
                    <div className="notice-item">
                        <div className="item-content">
                            <div
                                className="item-notice-con"
                                style={{
                                    ...(frame.itemBackgroundColor ? {backgroundColor: frame.itemBackgroundColor} : {}),
                                    height: toNum(frame.itemHeight, 35),
                                    borderRadius: toNum(frame.itemRadius, 3),
                                }}
                            >
                                <div className="item-notice-ico">
                                    <img src={ico} alt=""/>
                                </div>
                                <div className="item-notice-list">
                                    <div
                                        className="item-notice-input"
                                        style={frame.textColor ? {color: frame.textColor} : undefined}
                                    >
                                        {module.text || '公告内容'}
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    );
}

/* ------------------------------ 文本标题 ------------------------------ */
function TitleAdView({module}: {module: Record<string, any>}) {
    const frame = frameOf(module);
    const title = titleOf(module);
    const leftRight = toNum(frame.leftAndRightPadding, 0);
    return (
        <div
            className={`module-ad-con module-title_ad ad-title_align__${title.titleAlign || 1}`}
            style={frameRootStyle(frame)}
        >
            <div className="module-ad-content" style={frameContentStyle(frame)}>
                <div
                    className="title-ad-warp"
                    style={{paddingLeft: leftRight, paddingRight: leftRight}}
                >
                    <div className="title-ad-con">
                        <div className="title-ad-item">
                            <div className="item-content">
                                <div className={`image-ad-title ad-title_style__${title.titleStyle || 1}`}>
                                    <div className="image-ad-title-l">
                                        <div
                                            className="image-ad-title-h"
                                            style={title.titleColor ? {color: title.titleColor} : undefined}
                                        >
                                            {title.titleText}
                                        </div>
                                        <div
                                            className="image-ad-title-d"
                                            style={title.descColor ? {color: title.descColor} : undefined}
                                        >
                                            {title.descText}
                                        </div>
                                    </div>
                                    {Number(title.showMore) === 1 ? (
                                        <div className="image-ad-title-r">
                                            <span style={{color: title.moreColor || '#aaaaaa', fontSize: 12}}>更多 ›</span>
                                        </div>
                                    ) : null}
                                </div>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    );
}

/* ------------------------------ 商品搜索 ------------------------------ */
function SearchBarView({module}: {module: Record<string, any>}) {
    const frame = frameOf(module);
    return (
        <div className="module-ad-con module-search_bar" style={frameRootStyle(frame)}>
            <div className="module-ad-content" style={frameContentStyle(frame)}>
                <div className="searchBar-warp">
                    <div className="searchBar-con">
                        <div className="searchBar-item">
                            <div className="item-content">
                                <div className="item-search-con">
                                    <div
                                        className="item-search-form"
                                        style={{
                                            ...(frame.itemBackgroundColor
                                                ? {backgroundColor: frame.itemBackgroundColor}
                                                : {}),
                                            borderRadius: toNum(frame.itemRadius, 3),
                                            height: toNum(frame.itemHeight, 35),
                                            ...(frame.textColor ? {color: frame.textColor} : {}),
                                        }}
                                    >
                                        <SearchOutlined style={{marginLeft: 10, color: '#999', fontSize: 16}}/>
                                        <div className="item-search-input">{module.text || '搜索商品'}</div>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    );
}

/* ------------------------------ 分割线 / 空白 ------------------------------ */
function WhiteLineView({module}: {module: Record<string, any>}) {
    const frame = frameOf(module);
    const lineType = toNum(module.lineType, 1);
    const lineStyle = toNum(module.lineStyle, 1);
    if (Object.keys(module).length === 0) {
        return (
            <div className="module-ad-con module-image_hotarea" style={frameRootStyle(frame)}>
                <div className="module-ad-content" style={frameContentStyle(frame)}>
                    <EmptyBlock text="空白分割线"/>
                </div>
            </div>
        );
    }
    return (
        <div className="module-ad-con module-image_hotarea" style={frameRootStyle(frame)}>
            <div className="module-ad-content" style={frameContentStyle(frame)}>
                <div className="white-line-warp">
                    <div className="white-line-con">
                        {lineType === 2 ? (
                            <div
                                className={`white-line-item${lineStyle === 2 ? ' white-line-item2' : ''}${lineStyle === 3 ? ' white-line-item3' : ''}`}
                            >
                                <div className="item-content">
                                    <div className="item-line"/>
                                </div>
                            </div>
                        ) : null}
                    </div>
                </div>
            </div>
        </div>
    );
}

function WhiteBlankView({module}: {module: Record<string, any>}) {
    return (
        <div className="module-ad-con module-image_hotarea">
            <div className="module-ad-content">
                <div
                    style={{
                        ...(module.backgroundColor ? {backgroundColor: module.backgroundColor} : {}),
                        height: toNum(module.blankHeight, 30),
                    }}
                />
            </div>
        </div>
    );
}

/* ------------------------------ 秒杀 ------------------------------ */
function SeckillView({module}: {module: Record<string, any>}) {
    const frame = frameOf(module);
    const title = titleOf(module);
    const [list, setList] = useState<Array<Record<string, any>> | null>(null);
    const style = toNum(module.style, 1);
    const buyBtnStyle = toNum(module.buyBtnStyle, 1);
    const goodsStyle = toNum(module.goodsStyle, 1);
    const goodsRadioStyle = toNum(module.goodsRadioStyle, 1);
    const textAlign = toNum(module.textAlign, 1);
    const textWeight = toNum(module.textWeight, 1);
    const goodsNameRow = toNum(module.goodsNameRow, 2);
    const goodsNamePadding = toNum(module.goodsNamePadding, 1);

    useEffect(() => {
        let alive = true;
        const run = async () => {
            try {
                const rows = await listSeckillsForDecorate();
                if (!alive) return;
                if (rows?.length) {
                    setList(rows.slice(0, 9));
                    return;
                }
                const page = await listProducts({productStatus: 1, checkStatus: 1, pageNum: 1, pageSize: 6});
                if (alive) {
                    setList(
                        (page.rows || []).slice(0, 6).map((row: any) => ({
                            ...row,
                            seckillEndTime: '23:59:59',
                        })),
                    );
                }
            } catch {
                if (alive) setList([]);
            }
        };
        void run();
        return () => {
            alive = false;
        };
    }, []);

    const tagClass =
        style === 1
            ? 'big'
            : style === 5
              ? 'list flex-end'
              : style === 6 || style === 2
                ? 'small flex-end'
                : '';

    const m = module;
    const contentStyle: CSSProperties = {
        ...frameContentStyle(frame),
        ...(m.backgroundColor ? {backgroundColor: m.backgroundColor} : {}),
        marginLeft: toNum(m.boxPadding, 10),
        marginRight: toNum(m.boxPadding, 10),
        marginTop: toNum(m.boxPaddingTop, 5),
        marginBottom: toNum(m.boxPaddingBottom, 5),
        borderRadius: toNum(m.boxRadius, 0),
        padding: toNum(m.innerPadding, 0),
    };

    return (
        <div
            className={`module-ad-con module-goods_ad module-seckill-goods_ad ad-style__${style} ad-buyBtnStyle__${buyBtnStyle} ad-goods_style__${goodsStyle} ad-goods_radio_style__${goodsRadioStyle} ad-text_align__${textAlign} ad-text_weight__${textWeight} ad-goods_name_row__${goodsNameRow} ad-goods_name_padding__${goodsNamePadding}`}
            style={frameRootStyle(frame)}
        >
            <div className="module-ad-content" style={contentStyle}>
                <CommonTitle title={title}/>
                <div className="goods-ad-warp">
                    <div className="goods-ad-con">
                        {(list || []).map((item, index) => (
                            <div className="goods-ad-item" key={`${item.seckillId || item.productId || index}-${index}`}>
                                <div className="item-content" style={{padding: toNum(module.goodsPadding, 5)}}>
                                    <div className="item-con">
                                        <div className="item-photo">
                                            <a className="item-image-a">
                                                <img src={imgSrc(item.picThumb || item.picUrl)} alt=""/>
                                            </a>
                                            <div className={`cap-seckill-goods__tag ${tagClass}`}>
                                                {style === 1 ? (
                                                    <span className="cap-seckill-goods__tag-title">秒杀</span>
                                                ) : null}
                                                <span
                                                    className="dv-countdown"
                                                    style={{color: '#fff', fontSize: 12, fontWeight: 700}}
                                                >
                                                    {String(item.seckillEndTime || '23:59:59').includes(' ')
                                                        ? String(item.seckillEndTime).split(' ')[1]
                                                        : String(item.seckillEndTime || '23:59:59')}
                                                </span>
                                            </div>
                                        </div>
                                        <div className="item-info">
                                            <div className="item-name">
                                                {module.showName ? (
                                                    <a className="item-name-a">{item.productName || '秒杀商品'}</a>
                                                ) : null}
                                            </div>
                                            {module.showPrice ? (
                                                <div className="item-action">
                                                    <div className="item-price">
                                                        <b className="price_format">{priceText(item.productPrice)}</b>
                                                    </div>
                                                    <div className="item-buy">
                                                        <a className="buy-btn lyecs-buyBtn">
                                                            <BuyButton style={buyBtnStyle}/>
                                                        </a>
                                                    </div>
                                                </div>
                                            ) : null}
                                            <div className="blank" style={{height: 10}}/>
                                        </div>
                                    </div>
                                </div>
                            </div>
                        ))}
                    </div>
                    <div className="swiper-pagination-con">
                        <div className="swiper-pagination"/>
                    </div>
                </div>
            </div>
        </div>
    );
}

/* ------------------------------ 优惠券 ------------------------------ */
function CouponView({module}: {module: Record<string, any>}) {
    const frame = frameOf(module);
    const colorStyle = toNum(module.colorStyle, 1);
    return (
        <div
            className={`module-ad-con module-image_hotarea ad-color_style__${colorStyle}`}
            style={frameRootStyle(frame)}
        >
            <div
                className="module-ad-content"
                style={{
                    ...frameContentStyle(frame),
                    borderRadius: toNum(module.boxRadius, 8),
                    ...(module.backgroundColor ? {backgroundColor: module.backgroundColor} : {}),
                }}
            >
                {Object.keys(module).length === 0 ? (
                    <EmptyBlock text="优惠券"/>
                ) : (
                    <div
                        className="coupon-ad-warp"
                        style={{
                            paddingLeft: toNum(module.boxPadding, 10),
                            paddingRight: toNum(module.boxPadding, 10),
                            paddingTop: toNum(module.boxPaddingTop, 5),
                            paddingBottom: toNum(module.boxPaddingBottom, 5),
                        }}
                    >
                        {Number(module.showTitle) === 1 ? (
                            <div className="coupon-title">
                                <div className="coupon-title-text">
                                    <h4 className="coupon-maintitle">{module.title || '每日领券'}</h4>
                                    <span className="coupon-title-con">{module.desc || ''}</span>
                                </div>
                                <div>
                                    <a className="oupon-title-more">更多 ›</a>
                                </div>
                            </div>
                        ) : null}
                        <div className="coupon-con">
                            <div className="coupon-item" style={{padding: toNum(module.itemPadding, 10)}}>
                                <div
                                    className="item-coupon-con"
                                    style={module.itemBackgroundColor ? {backgroundColor: module.itemBackgroundColor} : undefined}
                                >
                                    <div className="coupon-money">
                                        <div className="coupon-money-c">5.00</div>
                                        <div className="coupon-money-d">元</div>
                                    </div>
                                    <div className="coupon-name">
                                        <div className="coupon-name-text">满60减5</div>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                )}
            </div>
        </div>
    );
}

/* ------------------------------ 分类导航 ------------------------------ */
function CatNavView({module}: {module: Record<string, any>}) {
    const [catList, setCatList] = useState<Array<Record<string, any>>>([]);
    useEffect(() => {
        let alive = true;
        (async () => {
            try {
                const page = await listMobileCatNav({pageNum: 1, pageSize: 30, isShow: 1});
                if (alive) setCatList(page.rows || []);
            } catch {
                if (alive) setCatList([]);
            }
        })();
        return () => {
            alive = false;
        };
    }, []);

    const bgPic = imgSrc(module.navBackgroundPic?.picUrl);
    const logoPic = imgSrc(module.logoPic?.picUrl);
    const itemWidth = toNum(module.itemWidth, 50);
    const mainStyle: CSSProperties = {
        ...(module.backgroundColor ? {backgroundColor: module.backgroundColor} : {}),
        paddingTop: toNum(module.boxPaddingTop, 5),
        paddingBottom: toNum(module.boxPaddingBottom, 5),
        ...(bgPic ? {background: `url("${bgPic}") no-repeat center center`} : {}),
    };
    const tabs = [{categoryName: '推荐', mobileCatNavId: 0}, ...catList];
    return (
        <div className="catnav-main module-ad-con module-cat_nav" style={mainStyle}>
            <img
                className="catnav-logo"
                style={{height: toNum(module.logoHeight, 0)}}
                src={logoPic}
                alt=""
            />
            <div
                className="default-search"
                style={{
                    paddingLeft: toNum(module.boxPadding, 10),
                    paddingRight: toNum(module.boxPadding, 10),
                }}
            >
                <div
                    className="default-search-config catnav-search"
                    style={{
                        ...(module.itemBackgroundColor ? {backgroundColor: module.itemBackgroundColor} : {}),
                        borderRadius: toNum(module.itemRadius, 3),
                    }}
                >
                    <SearchOutlined style={{marginLeft: 10, color: '#999', fontSize: 16}}/>
                    <div
                        className="catnav-search-text"
                        style={module.searchTextColor ? {color: module.searchTextColor} : undefined}
                    >
                        {module.searchText || '搜索商品'}
                    </div>
                </div>
            </div>
            <div className="catnav-menu">
                <ul className="catnav-flex">
                    {tabs.map((tab, index) => (
                        <li
                            className="catnav-menu-item"
                            key={tab.mobileCatNavId ?? index}
                            style={{
                                width: `${itemWidth}%`,
                                ...(module.textColor ? {color: module.textColor} : {}),
                            }}
                        >
                            <div className={index === 0 ? 'active' : undefined}>
                                {tab.catNameAlias || tab.categoryName || '分类'}
                            </div>
                        </li>
                    ))}
                </ul>
            </div>
        </div>
    );
}

/* ------------------------------ 文章（原版仅占位） ------------------------------ */
function ArticleView({module}: {module: Record<string, any>}) {
    const m = module || {};
    const moduleStyle = m.moduleStyle || {};
    const contentStyle = m.contentStyle || {};
    return (
        <div
            className="module-ad-con"
            style={{
                paddingLeft: toNum(moduleStyle.boxPadding, 0),
                paddingRight: toNum(moduleStyle.boxPadding, 0),
                paddingTop: toNum(moduleStyle.boxPaddingTop, 0),
                paddingBottom: toNum(moduleStyle.boxPaddingBottom, 0),
                ...(moduleStyle.backgroundPic?.picUrl
                    ? {backgroundImage: `url("${imgSrc(moduleStyle.backgroundPic.picUrl)}")`}
                    : moduleStyle.backgroundColor
                      ? {backgroundColor: moduleStyle.backgroundColor}
                      : {}),
                backgroundSize: moduleStyle.backgroundPicFillType || 'cover',
            }}
        >
            <div
                className="module-ad-content"
                style={{
                    ...(contentStyle.backgroundPic?.picUrl
                        ? {backgroundImage: `url("${imgSrc(contentStyle.backgroundPic.picUrl)}")`}
                        : contentStyle.backgroundColor
                          ? {backgroundColor: contentStyle.backgroundColor}
                          : {}),
                    backgroundSize: contentStyle.backgroundPicFillType || 'cover',
                    borderRadius: toNum(contentStyle.boxRadius, 0),
                    padding: toNum(contentStyle.padding, 0),
                    ...(Number(contentStyle.boxShadow) === 1
                        ? {boxShadow: 'rgba(0, 0, 0, 0.06) 0px 2px 4px'}
                        : {}),
                }}
            >
                文章列表
            </div>
        </div>
    );
}

/* ------------------------------ 页面头部（pageModule） ------------------------------ */
export function PageHeaderView({pageModule}: {pageModule: Record<string, any>}) {
    const bg = pageModule.titleBackgroundColor;
    return (
        <div
            className="module-ad-con module-topbar-warp"
            style={bg ? {backgroundColor: bg} : undefined}
        >
            <div className="module-topbar-con">
                <div className="module-topbar-title-con">
                    <div
                        className="title-item"
                        style={pageModule.titleColor ? {color: pageModule.titleColor} : undefined}
                    >
                        {pageModule.title || '页面标题'}
                    </div>
                </div>
            </div>
        </div>
    );
}

/* ------------------------------ 分发 ------------------------------ */
export function ModuleView({item}: {item: DecorateModuleItem}) {
    const module = item.module || {};
    switch (item.type) {
        case 'imageAd':
            return <ImageAdView module={module}/>;
        case 'imageSquareAd':
            return <ImageSquareAdView module={module}/>;
        case 'imageHotarea':
            return <ImageHotareaView module={module}/>;
        case 'imageNav':
            return <ImageNavView module={module}/>;
        case 'product':
            return <ProductView module={module}/>;
        case 'notice':
            return <NoticeView module={module}/>;
        case 'titleAd':
            return <TitleAdView module={module}/>;
        case 'searchBar':
            return <SearchBarView module={module}/>;
        case 'whiteLine':
            return <WhiteLineView module={module}/>;
        case 'whiteBlank':
            return <WhiteBlankView module={module}/>;
        case 'seckill':
            return <SeckillView module={module}/>;
        case 'coupon':
            return <CouponView module={module}/>;
        case 'catNav':
            return <CatNavView module={module}/>;
        case 'article':
            return <ArticleView module={module}/>;
        default:
            return (
                <div className="module-ad-con module-image_ad">
                    <div className="module-ad-content">
                        <EmptyBlock text={`暂不支持的模块：${item.type}`}/>
                    </div>
                </div>
            );
    }
}
