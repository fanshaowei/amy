import {
    CalendarOutlined,
    CheckCircleOutlined,
    ClockCircleOutlined,
    CloseCircleOutlined,
    DatabaseOutlined,
    DownloadOutlined,
    HourglassOutlined,
    ShoppingOutlined,
    TeamOutlined,
    UserAddOutlined
} from '@ant-design/icons';
import {PageContainer} from '@ant-design/pro-components';
import {App, Button, DatePicker, Skeleton, Tooltip} from 'antd';
import dayjs from 'dayjs';
import type {Dayjs} from 'dayjs';
import type {ReactNode} from 'react';
import {useCallback, useEffect, useState} from 'react';
import LineChart from '@/components/LineChart';
import type {LineChartPoint, LineChartSeries} from '@/components/LineChart';
import {StatCard} from '@/components/StatCard';
import type {StatDelta} from '@/components/StatCard';
import {getDashboardStatistics, getReservationTrend, getStockRate, getUserTrend} from '@/services/sunpalaceartspace/dashboard';
import type {
    DashboardStatistics,
    DashboardStockRateItem,
    DashboardTrendItem
} from '@/services/sunpalaceartspace/dashboard';
import styles from './index.less';

/** 可展示的数值型统计字段 */
type StatKey =
    | 'todayReservationCount'
    | 'todayReservationUserCount'
    | 'todayVerifyCount'
    | 'todayCancelCount'
    | 'yesterdayExpireCount'
    | 'tomorrowReservationUserCount'
    | 'totalReservationUserCount'
    | 'todayNewUserCount'
    | 'totalUserCount';

/** 环比数据所依赖的趋势数据源 */
type TrendKey = 'reservation' | 'reservationOrder' | 'cancel' | 'expire' | 'user';

/** 各趋势数据源对应的数值字段（与后端 DashboardTrendItemVO 一致） */
const TREND_FIELD: Record<TrendKey, keyof DashboardTrendItem> = {
    // 「今日预约人数」含随行，环比要用人数趋势，不能用订单量 reserveTotalCnt
    reservation: 'reserveTotalUserCnt',
    // 「今日预订订单」是订单量，环比必须取 reserveTotalCnt
    reservationOrder: 'reserveTotalCnt',
    cancel: 'reserveCancelCnt',
    expire: 'reserveExpireCnt',
    user: 'count'
};

interface StatItemConfig {
    key: StatKey;
    label: string;
    icon: ReactNode;
    /** 图标前景色 */
    color: string;
    /** 图标底色 */
    background: string;
    /** 累计类指标（展示「累计」徽章） */
    cumulative?: boolean;
    /** 环比数据来源趋势 */
    trend?: TrendKey;
    /** 环比取趋势倒数第几项，默认 1（昨日）；按预约日统计的「昨日」指标要取 2（前日） */
    trendOffset?: number;
}

/** 订单板块统计卡片（与「近30天订单趋势」同属一块） */
const ORDER_STAT_ITEMS: StatItemConfig[] = [
    {
        key: 'todayReservationCount',
        label: '今日预订订单',
        icon: <ShoppingOutlined/>,
        color: '#6366f1',
        background: '#eef0ff',
        trend: 'reservationOrder'
    },
    {
        key: 'todayReservationUserCount',
        label: '今日预约人数',
        icon: <CalendarOutlined/>,
        color: '#4f6ef7',
        background: '#eef1fe',
        trend: 'reservation'
    },
    {
        key: 'todayVerifyCount',
        label: '今日核销订单',
        icon: <CheckCircleOutlined/>,
        color: '#10b981',
        background: '#e7f8f1'
    },
    {
        key: 'todayCancelCount',
        label: '今日取消订单',
        icon: <CloseCircleOutlined/>,
        color: '#ef4444',
        background: '#fdecec',
        trend: 'cancel'
    },
    {
        key: 'yesterdayExpireCount',
        label: '昨日过期订单',
        icon: <HourglassOutlined/>,
        color: '#f97316',
        background: '#fff2e8',
        trend: 'expire',
        trendOffset: 2
    },
    {
        key: 'tomorrowReservationUserCount',
        label: '明日预约人数',
        icon: <ClockCircleOutlined/>,
        color: '#f59e0b',
        background: '#fef4e2'
    },
    {
        key: 'totalReservationUserCount',
        label: '历史预约总人数',
        icon: <DatabaseOutlined/>,
        color: '#8b5cf6',
        background: '#f1ecfd',
        cumulative: true
    }
];

/** 会员板块统计卡片（与「近30天用户增长趋势」同属一块） */
const MEMBER_STAT_ITEMS: StatItemConfig[] = [
    {
        key: 'todayNewUserCount',
        label: '今日新增会员',
        icon: <UserAddOutlined/>,
        color: '#06b6d4',
        background: '#e5f8fb',
        trend: 'user'
    },
    {
        key: 'totalUserCount',
        label: '会员总数',
        icon: <TeamOutlined/>,
        color: '#ec4899',
        background: '#fdecf4',
        cumulative: true
    }
];

const CUMULATIVE_DELTA: StatDelta = {direction: 'flat', text: '累计'};

/* 订单趋势四条线：蓝 / 绿 / 红 / 紫，色相差异明显，避免叠在一起时分不清 */
const RESERVATION_COLOR = '#4f6ef7';
const VERIFY_COLOR = '#10b981';
const CANCEL_COLOR = '#ef4444';
const EXPIRE_COLOR = '#a855f7';
const USER_COLOR = '#06b6d4';

const pad = (value: number) => String(value).padStart(2, '0');

const formatDate = (date: Date) => `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;

const formatTime = (date: Date) => `${pad(date.getHours())}:${pad(date.getMinutes())}`;

/** 后端趋势数据 -> 图表数据（日期裁剪为 MM/DD） */
const toPoints = (list: DashboardTrendItem[] | undefined, field: keyof DashboardTrendItem): LineChartPoint[] =>
    (list || []).map(item => {
        const value = item[field];
        return {
            label: item.date ? item.date.slice(5).replace('-', '/') : '',
            title: item.date,
            value: typeof value === 'number' ? value : 0
        };
    });

/** 取趋势数组倒数第 offset 项的指定字段（offset = 0 表示今天） */
const trendValue = (
    list: DashboardTrendItem[] | undefined,
    field: keyof DashboardTrendItem,
    offset: number
): number | undefined => {
    if (!list || list.length <= offset) return undefined;
    const value = list[list.length - 1 - offset]?.[field];
    return typeof value === 'number' ? value : undefined;
};

/** 取指标对应的趋势数组：会员走会员趋势，其余订单指标共用预约趋势（取不同字段） */
const trendOf = (trend: TrendKey | undefined, statistics: DashboardStatistics): DashboardTrendItem[] | undefined => {
    if (!trend) return undefined;
    if (trend === 'user') return statistics.last30DaysUserTrend;
    return statistics.last30DaysReservationTrend;
};

/** 由上期值计算环比徽章（缺少上期数据或上期为 0 时无法计算） */
const buildDelta = (current?: number, previous?: number): StatDelta | undefined => {
    if (current == null || previous == null || previous <= 0) return undefined;
    const rate = ((current - previous) / previous) * 100;
    return {
        direction: rate > 0 ? 'up' : rate < 0 ? 'down' : 'flat',
        text: `${rate > 0 ? '+' : ''}${rate.toFixed(1)}%`,
        compare: '较昨日'
    };
};

/** CSV 附加列：只出现在下载文件里，不参与图表绘制 */
interface CsvExtraColumn {
    name: string;
    points: LineChartPoint[];
    /** 文本值（如库存状态），提供时优先于 points.value */
    texts?: string[];
    /** 插在序列列之前（默认之后），用于让导出列顺序与后端 VO 字段顺序一致 */
    beforeSeries?: boolean;
}

/** 导出趋势数据为 CSV（列序：日期 → beforeSeries 附加列 → 序列列 → 其余附加列） */
const toCsv = (series: LineChartSeries[], extras: CsvExtraColumn[] = []) => {
    const dates = series[0]?.data.map(p => p.title || p.label) ?? [];
    const leading = extras.filter(c => c.beforeSeries);
    const trailing = extras.filter(c => !c.beforeSeries);
    const cell = (c: CsvExtraColumn, i: number) => c.texts?.[i] ?? c.points[i]?.value ?? 0;
    return [
        ['日期', ...leading.map(c => c.name), ...series.map(s => s.name), ...trailing.map(c => c.name)].join(','),
        ...dates.map((date, i) => [
            date,
            ...leading.map(c => cell(c, i)),
            // breakLine 的点（如手动关闭）没有满员率，留空而非写 0
            ...series.map(s => s.data[i]?.breakLine ? '' : (s.data[i]?.value ?? 0)),
            ...trailing.map(c => cell(c, i))
        ].join(','))
    ].join('\n');
};

/** 板块标题栏：彩色图标 + 中英文标题 + 横线 + 右侧说明徽章 */
function SectionHeading(props: {
    icon: ReactNode;
    title: string;
    subtitle: string;
    badge: string;
    tone?: 'order' | 'member';
}) {
    const {icon, title, subtitle, badge, tone = 'order'} = props;
    return (
        <div className={`${styles.sectionHead} ${tone === 'member' ? styles.sectionHeadMember : ''}`}>
            <span className={styles.sectionIcon}>{icon}</span>
            <div>
                <div className={styles.sectionName}>{title}</div>
                <div className={styles.sectionSubtitle}>{subtitle}</div>
            </div>
            <div className={styles.sectionLine}/>
            <span className={styles.sectionBadge}>{badge}</span>
        </div>
    );
}

/** 统计卡片块：统一渲染一组指标卡及其环比 */
function StatCards({items, statistics, loading}: {
    items: StatItemConfig[];
    statistics: DashboardStatistics;
    loading: boolean;
}) {
    return (
        <div className={styles.statCards}>
            {items.map(item => {
                const value = statistics[item.key] ?? 0;
                const field = item.trend ? TREND_FIELD[item.trend] : undefined;
                const delta = item.cumulative
                    ? CUMULATIVE_DELTA
                    : buildDelta(value, field
                        ? trendValue(trendOf(item.trend, statistics), field, item.trendOffset ?? 1)
                        : undefined);
                return (
                    <div key={item.key} className={styles.statCardItem}>
                        <StatCard
                            label={item.label}
                            value={value}
                            icon={item.icon}
                            color={item.color}
                            background={item.background}
                            delta={delta}
                            loading={loading}
                        />
                    </div>
                );
            })}
        </div>
    );
}

/** 趋势图表卡片（标题 + 下载 + 折线图 + 图表下方图例；图例可点击切换对应曲线显示） */
function ChartCard(props: {
    title: string;
    description: string;
    loading: boolean;
    unit?: string;
    /** 单序列用法：图例名 */
    legend?: string;
    /** 单序列用法：折线颜色 */
    color?: string;
    /** 单序列用法：数据点 */
    points?: LineChartPoint[];
    /** 多序列用法：提供后覆盖单序列配置 */
    series?: LineChartSeries[];
    /** 图表高度 */
    height?: number;
    /** CSV 附加列（只下载，不画图） */
    csvExtras?: CsvExtraColumn[];
    /** 右上角额外操作（如时间区间选择器） */
    actions?: ReactNode;
}) {
    const {title, description, loading, unit = '人', height = 280} = props;
    const {message} = App.useApp();
    // 被图例隐藏的指标名；默认全部显示
    const [hiddenNames, setHiddenNames] = useState<string[]>([]);

    const chartSeries: LineChartSeries[] = props.series?.length
        ? props.series
        : [{name: props.legend ?? '', color: props.color ?? '#4096ff', data: props.points ?? []}];
    const basePoints = chartSeries[0]?.data ?? [];
    const visibleSeries = chartSeries.filter(s => !hiddenNames.includes(s.name));

    const toggleSeries = (name: string) => {
        setHiddenNames(prev => prev.includes(name) ? prev.filter(item => item !== name) : [...prev, name]);
    };

    const handleDownload = () => {
        if (!basePoints.length) {
            message.warning('暂无可下载的数据');
            return;
        }
        // 下载始终导出全部指标，不受图例显隐影响
        const blob = new Blob([`\uFEFF${toCsv(chartSeries, props.csvExtras)}`], {type: 'text/csv;charset=utf-8'});
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = `${title}.csv`;
        link.click();
        URL.revokeObjectURL(url);
    };

    return (
        <div className={styles.chartCard}>
            <div className={styles.chartHead}>
                <div>
                    <div className={styles.chartTitle}>{title}</div>
                    <div className={styles.chartDesc}>{description}</div>
                </div>
                    <div className={styles.chartActions}>
                        {props.actions}
                        <Tooltip title="下载数据">
                        <Button
                            type="text"
                            size="small"
                            icon={<DownloadOutlined/>}
                            aria-label="下载数据"
                            disabled={loading}
                            onClick={handleDownload}
                        />
                    </Tooltip>
                </div>
            </div>
            {loading ? (
                <div className={styles.chartLoading}>
                    <Skeleton active paragraph={{rows: 6}}/>
                </div>
            ) : (
                <>
                    <LineChart
                        data={basePoints}
                        color={chartSeries[0]?.color}
                        series={props.series?.length ? visibleSeries : undefined}
                        height={height}
                        unit={unit}
                    />
                    <div className={styles.chartLegendRow}>
                        {chartSeries.map(s => {
                            const hidden = hiddenNames.includes(s.name);
                            return (
                                <button
                                    key={s.name}
                                    type="button"
                                    className={`${styles.chartLegendItem} ${hidden ? styles.chartLegendItemOff : ''}`}
                                    title={hidden ? `点击显示${s.name}` : `点击隐藏${s.name}`}
                                    aria-pressed={!hidden}
                                    onClick={() => toggleSeries(s.name)}
                                >
                                    <span className={styles.legendDot} style={{background: s.color}}/>
                                    {s.name}
                                </button>
                            );
                        })}
                    </div>
                </>
            )}
        </div>
    );
}

/** 满员率图右上角日期选择：按单日查看，不允许选未来日期 */
function StockDatePicker({value, onChange}: {
    value: Dayjs;
    onChange: (date: Dayjs) => void;
}) {
    return (
        <DatePicker
            size="small"
            format="YYYY-MM-DD"
            allowClear={false}
            value={value}
            disabledDate={current => !!current && current.isAfter(dayjs(), 'day')}
            onChange={date => {
                if (date) onChange(date);
            }}
        />
    );
}

/** 趋势图右上角时间区间：默认今天，最大跨度 1 个月，不允许选未来日期 */
function TrendRangePicker({value, onChange}: {
    value: [Dayjs, Dayjs];
    onChange: (range: [Dayjs, Dayjs]) => void;
}) {
    const {RangePicker} = DatePicker;
    const [pendingStart, setPendingStart] = useState<Dayjs | null>(null);
    const today = dayjs();
    return (
        <RangePicker
            size="small"
            format="YYYY-MM-DD"
            allowClear={false}
            value={value}
            placeholder={['开始日期', '结束日期']}
            disabledDate={(current) => {
                if (!current) return false;
                if (current.isAfter(today, 'day')) return true;
                if (pendingStart) {
                    return current.isBefore(pendingStart, 'day')
                        || current.isAfter(pendingStart.add(1, 'month'), 'day');
                }
                return false;
            }}
            onCalendarChange={(dates) => setPendingStart(dates?.[0] ?? null)}
            onOpenChange={(open) => {
                if (!open) setPendingStart(null);
            }}
            onChange={(dates) => {
                if (dates?.[0] && dates?.[1]) onChange([dates[0], dates[1]]);
            }}
        />
    );
}

export default function WelcomePage() {
    const {message} = App.useApp();
    const [loading, setLoading] = useState(true);
    const [statistics, setStatistics] = useState<DashboardStatistics>({});
    const [updatedAt, setUpdatedAt] = useState('');

    // 订单/用户趋势各自持有时间区间，默认近30天（截止今天）；满员率按单日查看，默认今天
    // 卡片指标不受这些选择器影响
    const defaultRange = (): [Dayjs, Dayjs] => [dayjs().subtract(29, 'day').startOf('day'), dayjs().endOf('day')];
    const [reservationRange, setReservationRange] = useState<[Dayjs, Dayjs]>(defaultRange);
    const [stockDate, setStockDate] = useState<Dayjs>(() => dayjs().startOf('day'));
    const [userRange, setUserRange] = useState<[Dayjs, Dayjs]>(defaultRange);
    const [reservationTrend, setReservationTrend] = useState<DashboardTrendItem[]>([]);
    const [stockTrend, setStockTrend] = useState<DashboardStockRateItem[]>([]);
    const [userTrendData, setUserTrendData] = useState<DashboardTrendItem[]>([]);
    const [trendLoading, setTrendLoading] = useState({reservation: false, stock: false, user: false});

    const load = useCallback(async () => {
        setLoading(true);
        try {
            const result = await getDashboardStatistics();
            setStatistics(result.data || {});
            setUpdatedAt(formatTime(new Date()));
        } catch {
            message.error('统计数据加载失败');
        } finally {
            setLoading(false);
        }
    }, [message]);

    useEffect(() => {
        void load();
    }, [load]);

    const loadReservationTrend = useCallback(async (range: [Dayjs, Dayjs]) => {
        setTrendLoading(prev => ({...prev, reservation: true}));
        try {
            const result = await getReservationTrend(range[0].format('YYYY-MM-DD'), range[1].format('YYYY-MM-DD'));
            setReservationTrend(result.data || []);
        } catch {
            message.error('订单趋势加载失败');
        } finally {
            setTrendLoading(prev => ({...prev, reservation: false}));
        }
    }, [message]);

    const loadStockTrend = useCallback(async (date: Dayjs) => {
        setTrendLoading(prev => ({...prev, stock: true}));
        try {
            const result = await getStockRate(date.format('YYYY-MM-DD'));
            setStockTrend(result.data || []);
        } catch {
            message.error('满员率加载失败');
        } finally {
            setTrendLoading(prev => ({...prev, stock: false}));
        }
    }, [message]);

    const loadUserTrend = useCallback(async (range: [Dayjs, Dayjs]) => {
        setTrendLoading(prev => ({...prev, user: true}));
        try {
            const result = await getUserTrend(range[0].format('YYYY-MM-DD'), range[1].format('YYYY-MM-DD'));
            setUserTrendData(result.data || []);
        } catch {
            message.error('用户增长趋势加载失败');
        } finally {
            setTrendLoading(prev => ({...prev, user: false}));
        }
    }, [message]);

    useEffect(() => {
        void loadReservationTrend(reservationRange);
    }, [reservationRange, loadReservationTrend]);

    useEffect(() => {
        void loadStockTrend(stockDate);
    }, [stockDate, loadStockTrend]);

    useEffect(() => {
        void loadUserTrend(userRange);
    }, [userRange, loadUserTrend]);

    const reservationPoints = toPoints(reservationTrend, 'reserveTotalCnt');
    // 预约人数只随订单趋势下载，不作为曲线展示（图上四条线都是订单量）
    const reservationUserPoints = toPoints(reservationTrend, 'reserveTotalUserCnt');
    const verifyPoints = toPoints(reservationTrend, 'reserveVerifyCnt');
    const cancelPoints = toPoints(reservationTrend, 'reserveCancelCnt');
    const expirePoints = toPoints(reservationTrend, 'reserveExpireCnt');
    const userPoints = toPoints(userTrendData, 'count');
    // 时段满员率：单日数据，横轴只显示时段 时:分，悬浮提示保留完整日期时间
    // status=2（手动设置不可预约）的时段也保留在图上，rate 为 null 时断开折线并打橙色标记，
    // 避免把「没有放号」误读成「满员率 0%」
    const stockRatePoints: LineChartPoint[] = stockTrend.map(item => ({
        label: item.time.slice(11),
        title: item.time,
        value: item.rate ?? 0,
        breakLine: item.rate == null,
        mark: item.status === 2
            ? {
                color: '#f97316',
                label: item.rate == null ? '手动关闭 · 不可预约' : '部分项目手动关闭'
            }
            : undefined,
        tipExtra: item.soldOutTime ? `售罄时间 ${item.soldOutTime}` : undefined
    }));

    return (
        <PageContainer
            pageHeaderRender={false}
            token={{paddingInlinePageContainerContent: 0, paddingBlockPageContainerContent: 0}}
        >
            <div className={styles.page}>
                <div className={styles.hero}>
                    <div className={styles.heroCrumb}>
                        控制台&nbsp;›&nbsp;<b>信息统计</b>
                    </div>
                    <div className={styles.heroSub}>预约与会员运营核心指标一览</div>
                    <div className={styles.dateChip}>
                        <CalendarOutlined/>
                        {formatDate(new Date())} · {updatedAt ? `数据更新于 ${updatedAt}` : '数据加载中'}
                    </div>
                </div>

                <div className={styles.content}>
                    {/* 订单板块：当日订单指标 + 近30天订单趋势 */}
                    <SectionHeading
                        icon={<CalendarOutlined/>}
                        title="预约订单"
                        subtitle="RESERVATION ORDERS"
                        badge="今日指标 · 近30天趋势"
                    />
                    <StatCards items={ORDER_STAT_ITEMS} statistics={statistics} loading={loading}/>
                    <div className={styles.blockChart}>
                        <ChartCard
                            title="订单趋势"
                            description={`按预约日期统计 · ${reservationRange[0].format('YYYY-MM-DD')} ~ ${reservationRange[1].format('YYYY-MM-DD')}`}
                            unit="单"
                            loading={trendLoading.reservation}
                            height={300}
                            series={[
                                {name: '预订总量', color: RESERVATION_COLOR, data: reservationPoints},
                                {name: '核销量', color: VERIFY_COLOR, data: verifyPoints},
                                {name: '取消量', color: CANCEL_COLOR, data: cancelPoints},
                                {name: '过期量', color: EXPIRE_COLOR, data: expirePoints}
                            ]}
                            csvExtras={[{name: '预约人数', points: reservationUserPoints}]}
                            actions={<TrendRangePicker value={reservationRange} onChange={setReservationRange}/>}
                        />
                    </div>
                    <div className={styles.blockChart}>
                        <ChartCard
                            title="时段满员率"
                            description={`已预约数 / 已放号数 · ${stockDate.format('YYYY-MM-DD')} 各预约时段`}
                            unit="%"
                            loading={trendLoading.stock}
                            height={260}
                            legend="满员率"
                            color="#0ea5e9"
                            points={stockRatePoints}
                            csvExtras={[
                                {
                                    name: '库存状态',
                                    points: stockRatePoints,
                                    beforeSeries: true,
                                    texts: stockTrend.map(item => item.status === 2
                                        ? '手动关闭（不可预约）'
                                        : item.status === 0 ? '已过可预约时间' : '正常可预约')
                                },
                                {
                                    name: '可预约数',
                                    points: stockRatePoints,
                                    texts: stockTrend.map(item => String(item.reservationCount ?? 0))
                                },
                                {
                                    name: '已预约数',
                                    points: stockRatePoints,
                                    texts: stockTrend.map(item => String(item.reservedCount ?? 0))
                                },
                                {
                                    name: '售罄时间',
                                    points: stockRatePoints,
                                    texts: stockTrend.map(item => item.soldOutTime ?? '')
                                }
                            ]}
                            actions={<StockDatePicker value={stockDate} onChange={setStockDate}/>}
                        />
                    </div>

                    {/* 会员板块：当日会员指标 + 近30天用户增长趋势 */}
                    <SectionHeading
                        icon={<TeamOutlined/>}
                        title="会员增长"
                        subtitle="MEMBERSHIP"
                        badge="今日指标 · 近30天趋势"
                        tone="member"
                    />
                    <StatCards items={MEMBER_STAT_ITEMS} statistics={statistics} loading={loading}/>
                    <div className={styles.blockChart}>
                        <ChartCard
                            title="用户增长趋势"
                            description={`每日新增会员 · ${userRange[0].format('YYYY-MM-DD')} ~ ${userRange[1].format('YYYY-MM-DD')}`}
                            legend="用户"
                            color={USER_COLOR}
                            points={userPoints}
                            loading={trendLoading.user}
                            actions={<TrendRangePicker value={userRange} onChange={setUserRange}/>}
                        />
                    </div>
                </div>
            </div>
        </PageContainer>
    );
}
