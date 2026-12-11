import {useEffect, useId, useMemo, useRef, useState} from 'react';

/** 折线图数据点 */
export interface LineChartPoint {
    /** X 轴标签，如 08/28 */
    label: string;
    /** 数值 */
    value: number;
    /** 悬浮提示标题，默认取 label */
    title?: string;
    /** 该点不参与连线（如手动关闭时段），避免被误读成 0% */
    breakLine?: boolean;
    /** 特殊标记：图上常驻显示圆点，提示中附加说明 */
    mark?: {color: string; label: string};
    /** 悬浮提示中标题下方额外展示的信息（如售罄时间） */
    tipExtra?: string;
}

/** 多序列折线图中的一条线 */
export interface LineChartSeries {
    /** 图例名称，悬浮提示中展示 */
    name: string;
    /** 折线颜色 */
    color: string;
    /** 数据点，各序列按索引一一对应同一天 */
    data: LineChartPoint[];
}

export interface LineChartProps {
    /** 单序列数据（未提供 series 时使用） */
    data: LineChartPoint[];
    /** 单序列颜色 */
    color?: string;
    /** 图表高度 */
    height?: number;
    /** 悬浮提示单位 */
    unit?: string;
    /** 多序列数据；提供后覆盖 data / color 的单序列渲染 */
    series?: LineChartSeries[];
}

type Point = [number, number];

/** 图表内边距（用于坐标轴刻度） */
const PADDING = {top: 16, right: 18, bottom: 30, left: 56};

/** X 轴最多展示的刻度数量 */
const MAX_X_TICKS = 8;

/** 计算「整齐」的 Y 轴最大值与步长 */
function niceScale(maxValue: number, tickCount = 6) {
    const max = Math.max(maxValue, 1);
    const rawStep = max / tickCount;
    const magnitude = Math.pow(10, Math.floor(Math.log10(rawStep)));
    const normalized = rawStep / magnitude;
    let step: number;
    if (normalized <= 1) step = 1;
    else if (normalized <= 2) step = 2;
    else if (normalized <= 5) step = 5;
    else step = 10;
    step *= magnitude;
    return {max: Math.ceil(max / step) * step, step};
}

/**
 * 单调三次插值（对齐 ECharts smooth 曲线）：
 * 相比 Catmull-Rom 不会在极值附近产生「过冲」，曲线更贴合真实数据。
 */
function monotonePath(points: Point[]): string {
    const n = points.length;
    if (n === 0) return '';
    const first = points[0]!;
    if (n === 1) return `M ${first[0]} ${first[1]}`;
    const second = points[1]!;
    if (n === 2) return `M ${first[0]} ${first[1]} L ${second[0]} ${second[1]}`;

    const dx: number[] = [];
    const slope: number[] = [];
    for (let i = 0; i < n - 1; i++) {
        const a = points[i]!;
        const b = points[i + 1]!;
        const stepX = b[0] - a[0] || 1;
        dx.push(stepX);
        slope.push((b[1] - a[1]) / stepX);
    }

    const tangent: number[] = [slope[0]!];
    for (let i = 1; i < n - 1; i++) {
        const prevSlope = slope[i - 1]!;
        const currSlope = slope[i]!;
        if (prevSlope * currSlope <= 0) {
            tangent[i] = 0;
        } else {
            const w1 = 2 * dx[i]! + dx[i - 1]!;
            const w2 = dx[i]! + 2 * dx[i - 1]!;
            tangent[i] = (w1 + w2) / (w1 / prevSlope + w2 / currSlope);
        }
    }
    tangent[n - 1] = slope[n - 2]!;

    let d = `M ${first[0]} ${first[1]}`;
    for (let i = 0; i < n - 1; i++) {
        const a = points[i]!;
        const b = points[i + 1]!;
        const h = dx[i]!;
        const c1x = a[0] + h / 3;
        const c1y = a[1] + (tangent[i]! * h) / 3;
        const c2x = b[0] - h / 3;
        const c2y = b[1] - (tangent[i + 1]! * h) / 3;
        d += ` C ${c1x} ${c1y} ${c2x} ${c2y} ${b[0]} ${b[1]}`;
    }
    return d;
}

const formatNumber = (value: number) => value.toLocaleString('en-US');

/**
 * 轻量 SVG 折线图（无第三方依赖）。
 * 支持单序列 / 多序列、自适应宽度、Y 轴整齐刻度、X 轴稀疏刻度、悬浮虚线 + 数据提示。
 * 多序列共用一套坐标轴，悬浮时同时显示同一天各序列的数值。
 */
export default function LineChart({data, color = '#4096ff', height = 300, unit = '', series}: LineChartProps) {
    const wrapRef = useRef<HTMLDivElement>(null);
    const [width, setWidth] = useState(0);
    const [hoverIndex, setHoverIndex] = useState(-1);
    // React useId 生成的 id 含 ':'，部分浏览器解析 SVG 渐变引用时会异常，这里做一次清洗
    const gradientId = `line-area-${useId().replace(/:/g, '')}`;

    useEffect(() => {
        const el = wrapRef.current;
        if (!el) return;
        const update = () => setWidth(el.clientWidth);
        update();
        const observer = new ResizeObserver(update);
        observer.observe(el);
        return () => observer.disconnect();
    }, []);

    // 兼容旧的单序列用法：没传 series 时把 data/color 包成一条线。
    // 一旦显式传了 series（哪怕是空数组，表示图例把所有线都隐藏了），就以其为准，不再回退。
    const chartSeries = useMemo<LineChartSeries[]>(
        () => series ? series : [{name: '', color, data}],
        [series, data, color]
    );
    const baseData = chartSeries[0]?.data ?? [];

    const innerWidth = Math.max(width - PADDING.left - PADDING.right, 10);
    const innerHeight = Math.max(height - PADDING.top - PADDING.bottom, 10);

    const maxValue = chartSeries.reduce(
        (acc, s) => s.data.reduce((max, item) => Math.max(max, item.value || 0), acc),
        0
    );
    const {max, step} = useMemo(() => niceScale(maxValue), [maxValue]);
    const tickCount = Math.round(max / step);

    const pointsBySeries = useMemo<Point[][]>(() => chartSeries.map(s => s.data.map((item, i) => {
        const ratio = s.data.length <= 1 ? 0.5 : i / (s.data.length - 1);
        const x = PADDING.left + ratio * innerWidth;
        const y = PADDING.top + innerHeight - ((item.value || 0) / max) * innerHeight;
        return [x, y];
    })), [chartSeries, innerWidth, innerHeight, max]);

    // 手动关闭等标记点不参与连线，否则折线会掉到 0 被误读为「满员率 0%」
    const linePaths = pointsBySeries.map((points, seriesIndex) => {
        const flags = chartSeries[seriesIndex]?.data ?? [];
        const segments: Point[][] = [];
        let current: Point[] = [];
        points.forEach((point, i) => {
            if (flags[i]?.breakLine) {
                if (current.length) segments.push(current);
                current = [];
            } else {
                current.push(point);
            }
        });
        if (current.length) segments.push(current);
        return segments.map(monotonePath).join(' ');
    });
    const baseline = PADDING.top + innerHeight;
    // 面积填充只用于单序列，多序列叠加会互相遮挡
    const firstPoints = pointsBySeries[0];
    const lastPoints = pointsBySeries[pointsBySeries.length - 1];
    const firstPoint = firstPoints?.[0];
    const lastPoint = lastPoints?.[lastPoints.length - 1];
    const areaPath = chartSeries.length === 1 && firstPoint && lastPoint && linePaths[0]
        ? `${linePaths[0]} L ${lastPoint[0]} ${baseline} L ${firstPoint[0]} ${baseline} Z`
        : '';

    const xTickStep = Math.max(1, Math.ceil(baseData.length / MAX_X_TICKS));
    const activeIndex = hoverIndex >= 0 && hoverIndex < baseData.length ? hoverIndex : -1;
    const hover = activeIndex >= 0 ? {
        title: baseData[activeIndex]?.title || baseData[activeIndex]?.label || '',
        values: chartSeries.map((s, i) => ({
            name: s.name,
            color: s.color,
            value: s.data[activeIndex]?.value ?? 0,
            point: pointsBySeries[i]?.[activeIndex]
        })).filter(item => item.point !== undefined)
    } : undefined;

    const handleMove = (event: React.MouseEvent<SVGSVGElement>) => {
        if (!baseData.length) return;
        const rect = event.currentTarget.getBoundingClientRect();
        const ratio = (event.clientX - rect.left - PADDING.left) / innerWidth;
        const index = Math.round(ratio * (baseData.length - 1));
        setHoverIndex(Math.min(Math.max(index, 0), baseData.length - 1));
    };

    return (
        <div ref={wrapRef} style={{position: 'relative', width: '100%', height}}>
            {width > 0 && (
                <svg
                    width={width}
                    height={height}
                    style={{display: 'block'}}
                    onMouseMove={handleMove}
                    onMouseLeave={() => setHoverIndex(-1)}
                >
                    <defs>
                        <linearGradient id={`${gradientId}-area`} x1="0" y1="0" x2="0" y2="1">
                            <stop offset="0%" stopColor={chartSeries[0]?.color} stopOpacity={0.28}/>
                            <stop offset="100%" stopColor={chartSeries[0]?.color} stopOpacity={0}/>
                        </linearGradient>
                    </defs>

                    {/* Y 轴网格线与刻度 */}
                    {Array.from({length: tickCount + 1}, (_, i) => {
                        const value = i * step;
                        const y = baseline - (value / max) * innerHeight;
                        return (
                            <g key={`y-${i}`}>
                                <line x1={PADDING.left} y1={y} x2={PADDING.left + innerWidth} y2={y}
                                      stroke="#eef1f6" strokeWidth={1}/>
                                <text x={PADDING.left - 10} y={y + 4} textAnchor="end" fontSize={12} fill="#8c8c8c">
                                    {formatNumber(value)}
                                </text>
                            </g>
                        );
                    })}

                    {/* X 轴刻度 */}
                    {baseData.map((item, i) => {
                        if (i % xTickStep !== 0) return null;
                        const point = pointsBySeries[0]?.[i];
                        if (!point) return null;
                        return (
                            <text key={`x-${item.label}-${i}`} x={point[0]} y={height - 10}
                                  textAnchor="middle" fontSize={12} fill="#8c8c8c">
                                {item.label}
                            </text>
                        );
                    })}

                    {areaPath && <path d={areaPath} fill={`url(#${gradientId}-area)`}/>}
                    {linePaths.map((d, i) => d ? (
                        <path key={`line-${i}`} d={d} fill="none" stroke={chartSeries[i]?.color}
                              strokeWidth={2.5} strokeLinecap="round" strokeLinejoin="round"/>
                    ) : null)}

                    {/* 手动关闭等特殊标记点：常驻显示，不依赖悬浮 */}
                    {baseData.map((item, i) => {
                        if (!item.mark) return null;
                        const point = pointsBySeries[0]?.[i];
                        if (!point) return null;
                        return (
                            <circle key={`mark-${i}`} cx={point[0]} cy={point[1]} r={5}
                                    fill={item.mark.color} stroke="#fff" strokeWidth={1.5}/>
                        );
                    })}

                    {hover && (
                        <g>
                            {hover.values[0]?.point && (
                                <line x1={hover.values[0].point[0]} y1={PADDING.top}
                                      x2={hover.values[0].point[0]} y2={baseline}
                                      stroke="#d9d9d9" strokeDasharray="4 4"/>
                            )}
                            {hover.values.map((item, i) => item.point && (
                                <circle key={`dot-${i}`} cx={item.point[0]} cy={item.point[1]} r={4}
                                        fill="#fff" stroke={item.color} strokeWidth={2}/>
                            ))}
                        </g>
                    )}
                </svg>
            )}

            {hover && hover.values.length > 0 && (
                <div style={{
                    position: 'absolute',
                    left: hover.values[0]!.point![0],
                    top: hover.values[0]!.point![1],
                    transform: 'translate(-50%, calc(-100% - 12px))',
                    background: 'rgba(28,35,51,0.92)',
                    color: '#fff',
                    padding: '8px 12px',
                    borderRadius: 8,
                    fontSize: 12,
                    lineHeight: 1.7,
                    whiteSpace: 'nowrap',
                    boxShadow: '0 6px 20px rgba(28,35,51,0.25)',
                    pointerEvents: 'none'
                }}>
                    <div style={{color: 'rgba(255,255,255,0.65)'}}>{hover.title}</div>
                    {hover.values.map((item, i) => {
                        const mark = i === 0 ? baseData[activeIndex]?.mark : undefined;
                        return (
                            <div key={`tip-${i}`} style={{display: 'flex', alignItems: 'center', gap: 6, fontSize: 14, fontWeight: 700}}>
                                <span style={{
                                    display: 'inline-block',
                                    width: 6,
                                    height: 6,
                                    borderRadius: '50%',
                                    background: item.color
                                }}/>
                                {item.name ? <span style={{fontWeight: 400, fontSize: 12}}>{item.name}</span> : null}
                                {formatNumber(item.value)}{unit}
                                {mark ? <span style={{fontWeight: 400, fontSize: 12, color: '#ffd591'}}>{mark.label}</span> : null}
                            </div>
                        );
                    })}
                    {baseData[activeIndex]?.tipExtra && (
                        <div style={{
                            marginTop: 2,
                            paddingTop: 4,
                            borderTop: '1px solid rgba(255,255,255,0.16)',
                            color: 'rgba(255,255,255,0.72)',
                            fontSize: 12,
                            fontWeight: 400
                        }}>
                            {baseData[activeIndex]?.tipExtra}
                        </div>
                    )}
                </div>
            )}
        </div>
    );
}
