import {
    AppstoreOutlined,
    CheckCircleOutlined,
    ClockCircleOutlined,
    CloseCircleOutlined,
    DeleteOutlined,
    EditOutlined,
    ExportOutlined,
    HistoryOutlined,
    IdcardOutlined,
    LoadingOutlined,
    MobileOutlined,
    PhoneOutlined,
    PlusOutlined,
    QrcodeOutlined,
    QuestionOutlined,
    StopOutlined,
    TeamOutlined,
    UserOutlined,
    WarningOutlined
} from '@ant-design/icons';
import {PageContainer, ProTable} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import {App, Button, Modal, Space, Tag, Tooltip, Typography, theme} from 'antd';
import type {CSSProperties, ReactNode} from 'react';
import {useCallback, useEffect, useRef, useState} from 'react';
import PageHero from '@/components/PageHero';
import {PermissionButton} from '@/components/PermissionButton';
import {downloadFile} from '@/utils/download';
import {pruneQueryParams} from '@/utils/exportParams';
import {cancelOrder, deleteOrders, getIdTypeName, getOrderSourceName, getOrderStatusName, getReservationUserCount, isWaitVerifyOrder, listOrders} from '@/services/sunpalaceartspace/order';
import type {CompUser, ReservationOrderRecord} from '@/services/sunpalaceartspace/order';
import {ManualOrderModal} from './ManualOrderModal';
import {OrderQrcodeModal} from './OrderQrcodeModal';
import {StatFilterBar} from '../StatFilterBar';
import type {StatFilterItem} from '../StatFilterBar';
import styles from '../spas.less';

/** 人员信息弹窗中的行 */
interface PersonRow {
    key: string;
    name?: string;
    phone?: string;
    idType?: string;
    idNum?: string;
    /** 是否预约人本人 */
    self: boolean;
    index?: number;
}

interface StatusStyle {
    text: string;
    color: string;
    background: string;
    icon: ReactNode;
}

/**
 * 状态码 -> 展示样式（表格状态列使用）。
 * 与后端 ReservationOrderStatus 六个枚举值一一对应；此前只覆盖 0~3，
 * 导致「预约中(4)」「预约失败(-1)」落到 StatusPill 的「未知状态」兜底。
 */
const STATUS_STYLE: Record<number, StatusStyle> = {
    [-1]: {text: '预约失败', color: '#d4380d', background: '#fff2e8', icon: <WarningOutlined/>},
    0: {text: '待核销', color: '#f59e0b', background: '#fef4e2', icon: <ClockCircleOutlined/>},
    1: {text: '已核销', color: '#10b981', background: '#e7f8f1', icon: <CheckCircleOutlined/>},
    2: {text: '已过期', color: '#6b7385', background: '#f2f4f8', icon: <HistoryOutlined/>},
    3: {text: '已取消', color: '#f0525f', background: '#fdecee', icon: <CloseCircleOutlined/>},
    4: {text: '预约中', color: '#4f6ef7', background: '#eef1fe', icon: <LoadingOutlined/>}
};

/**
 * 顶部统计 / 筛选卡项：只统计四种常规状态。
 * 「预约中(4)」是流程中间态、「预约失败(-1)」是异常态，订单列表中仍正常展示，
 * 但不作为顶部统计卡单独筛选（避免卡片频繁变动、干扰常规状态核对）。
 */
const STATUS_ITEMS: Array<{ key: string; label: string; color: string; background: string; icon: ReactNode }> = [
    {key: '', label: '全部订单', color: '#4f6ef7', background: '#eef1fe', icon: <AppstoreOutlined/>},
    ...([0, 1, 2, 3] as const).map(status => {
        const style = STATUS_STYLE[status]!;
        return {
            key: `${status}`,
            label: style.text,
            icon: style.icon,
            color: style.color,
            background: style.background
        };
    })
];

/** 随行人证件类型码 -> 文案 */
const COMP_ID_TYPE_MAP: Record<number, string> = {
    0: '身份证',
    1: '护照',
    2: '港澳台证件',
    3: '军官证'
};

/** 解析随行人 JSON 字符串（解析失败时忽略该条） */
const parseCompUsers = (compUsers?: string[]): CompUser[] =>
    (compUsers || []).map(item => {
        try {
            return JSON.parse(item) as CompUser;
        } catch {
            return null;
        }
    }).filter((u): u is CompUser => !!u);

const pad = (value: number) => String(value).padStart(2, '0');

/** 日期时间拆成主副两行内容 */
const splitDateTime = (value?: string) => {
    if (!value) return {date: '-', time: ''};
    const [date, time] = value.split(' ');
    return {date: date || '-', time: time || ''};
};

/**
 * 单元格内的状态胶囊。文案优先取后端装配的 reservationStatusName，
 * 未知码也有样式兜底（灰色 + 问号），不会让整行退回 antd 默认 Tag。
 */
function StatusPill({code, name}: { code?: number; name?: string }) {
    const style = code != null ? STATUS_STYLE[code] : undefined;
    return (
        <span className={styles.pill}
              style={{alignSelf: 'flex-start', color: style?.color ?? '#6b7385', background: style?.background ?? '#f2f4f8'}}>
            {style?.icon ?? <QuestionOutlined/>}
            {getOrderStatusName(code, name)}
        </span>
    );
}

/**
 * 订单来源胶囊。配色取自主题 token，跟随「系统样式」切换主色；
 * 未知码 / 历史数据（order_source 为空）显示灰色「未知来源」，不留白也不报错。
 */
function SourcePill({code, name}: { code?: number; name?: string }) {
    const {token} = theme.useToken();
    const label = getOrderSourceName(code, name);
    const style = code === 1
        ? {color: token.colorPrimary, background: token.colorPrimaryBg, icon: <MobileOutlined/>}
        : code === 2
            ? {color: token.colorWarning, background: token.colorWarningBg, icon: <EditOutlined/>}
            : {color: token.colorTextSecondary, background: token.colorFillQuaternary, icon: <QuestionOutlined/>};
    return (
        <span className={styles.pill} style={{color: style.color, background: style.background}}>
            {style.icon}
            {label}
        </span>
    );
}

export default function OrderPage() {
    const {message, modal} = App.useApp();
    const tableRef = useRef<ActionType>();
    /**
     * 最近一次列表查询的参数（已由 ProTable 完成日期格式化，并已剔除分页字段）。
     * 导出时直接复用它，保证「查到什么就导出什么」——原先这里传的是 `{}`，
     * 导致无论怎么筛选，导出的都是全量订单。
     */
    const lastQueryRef = useRef<Record<string, unknown>>({});
    /** 当前查询结果总数：导出前判空，避免无数据时下载一个只有表头的空文件 */
    const totalRef = useRef(0);
    /** 已提示过的列表错误文案：分页 / 重试时不重复弹窗 */
    const lastErrorRef = useRef('');
    /** 当前页码与每页条数：用于计算跨页连续的「序号」列 */
    const currentRef = useRef(1);
    const pageSizeRef = useRef(10);
    const [activeStatus, setActiveStatus] = useState('');
    const [counts, setCounts] = useState<Record<string, number>>({});
    /** 预约总人数（预约人 + 随行），与顶部状态卡同为全量统计，不受列表筛选影响 */
    const [totalUserCount, setTotalUserCount] = useState<number>();
    const [personOpen, setPersonOpen] = useState(false);
    const [persons, setPersons] = useState<PersonRow[]>([]);
    const [orderNum, setOrderNum] = useState('');
    const [updatedAt, setUpdatedAt] = useState('');
    const [manualOpen, setManualOpen] = useState(false);
    /** 当前查看二维码的订单（null = 弹窗关闭） */
    const [qrOrder, setQrOrder] = useState<ReservationOrderRecord | null>(null);

    /** 列表失败提示：后端异常时给出可读原因，且同一错误只弹一次 */
    const reportListError = (msg?: string) => {
        const text = msg || '订单列表加载失败，请检查艺术空间服务是否启动';
        if (lastErrorRef.current !== text) {
            lastErrorRef.current = text;
            message.error(text);
        }
    };

    /** 各状态订单数量统计（pageSize=1 只取 total） */
    const loadCounts = useCallback(() => {
        void Promise.all(STATUS_ITEMS.map(item => listOrders({
            pageNum: 1,
            pageSize: 1,
            reservationStatus: item.key === '' ? undefined : item.key
        }).then(res => {
            setCounts(prev => ({...prev, [item.key]: res?.data?.total ?? 0}));
        }).catch(() => {
            setCounts(prev => ({...prev, [item.key]: 0}));
        }))).then(() => {
            setUpdatedAt(`${pad(new Date().getHours())}:${pad(new Date().getMinutes())}`);
        });
        // 预约人数单独取（按 guests_num 求和），失败时留 '-' 不误导
        void getReservationUserCount()
            .then(res => setTotalUserCount(res?.data ?? 0))
            .catch(() => setTotalUserCount(undefined));
    }, []);

    useEffect(() => {
        loadCounts();
    }, [loadCounts]);

    const openPersons = (row: ReservationOrderRecord) => {
        const rows: PersonRow[] = [{
            key: 'self',
            name: row.name,
            phone: row.phone,
            idType: getIdTypeName(row.idType),
            idNum: row.idNum,
            self: true
        }, ...parseCompUsers(row.compUsers).map((u, i) => ({
            key: `comp_${i}`,
            name: u.name,
            phone: u.phone,
            idType: u.idType != null ? (COMP_ID_TYPE_MAP[u.idType] ?? `${u.idType}`) : undefined,
            idNum: u.idNum,
            self: false,
            index: i + 1
        }))];
        setPersons(rows);
        setOrderNum(row.reservationNum || '');
        setPersonOpen(true);
    };

    const confirmDelete = (orderIds: React.Key[], tip: string) => {
        modal.confirm({
            title: tip,
            content: '删除后订单不可恢复。',
            onOk: async () => {
                await deleteOrders(orderIds);
                message.success('删除成功');
                tableRef.current?.reload();
                loadCounts();
            }
        });
    };

    /** 取消预约：仅「待核销」展示入口，后端仍会再校验一次状态，避免并发下重复取消 */
    const confirmCancel = (row: ReservationOrderRecord) => {
        if (!row.reservationOrderId) return;
        modal.confirm({
            title: `确认取消预约「${row.reservationNum || row.reservationOrderId}」？`,
            content: '取消后订单状态变为「已取消」，且不会回补该时段的预约名额。',
            okText: '确认取消',
            okButtonProps: {danger: true},
            onOk: async () => {
                await cancelOrder(row.reservationOrderId!);
                message.success('取消成功');
                tableRef.current?.reload();
                loadCounts();
            }
        });
    };

    const columns: ProColumns<ReservationOrderRecord>[] = [{
        title: '序号',
        dataIndex: 'index',
        width: 64,
        fixed: 'left',
        align: 'center',
        search: false,
        render: (_dom, _row, index) => (currentRef.current - 1) * pageSizeRef.current + index + 1
    }, {
        title: '订单号',
        dataIndex: 'reservationNum',
        width: 250,
        render: (_, row) => row.reservationNum
            ? <div style={{display: 'flex', alignItems: 'center', gap: 2, minWidth: 0}}>
                <Typography.Text className={styles.mono}
                                 ellipsis={{tooltip: row.reservationNum}}
                                 copyable={{text: row.reservationNum, tooltips: ['复制订单号', '已复制']}}
                                 style={{flex: 1, minWidth: 0}}>
                    {row.reservationNum}
                </Typography.Text>
                {/* 按状态判断入口：只有「待核销」订单可换发核销码，列表不返回码本身 */}
                {isWaitVerifyOrder(row) ? <Tooltip title="查看核销二维码">
                    <Button type="text" size="small" icon={<QrcodeOutlined/>}
                            aria-label="查看核销二维码" onClick={() => setQrOrder(row)}/>
                </Tooltip> : null}
            </div>
            : '-'
    }, {
        title: '预约项目',
        dataIndex: 'projectName',
        width: 130,
        ellipsis: true,
        render: (_, row) => <span className={styles.cellMain}>{row.projectName || '-'}</span>
    }, {
        title: '预约人',
        dataIndex: 'name',
        width: 100,
        render: (_, row) => <div className={styles.cellStack}>
            <span className={styles.cellMain}>{row.name || '-'}</span>
            <span className={styles.cellSub}><TeamOutlined/>{row.guestsNum ?? 1} 人</span>
        </div>
    }, {
        title: '联系电话',
        dataIndex: 'phone',
        width: 140,
        render: (_, row) => row.phone
            ? <Space size={4}>
                <PhoneOutlined className={styles.cellSub}/>
                <Typography.Text copyable={{text: row.phone, tooltips: ['复制电话', '已复制']}}>{row.phone}</Typography.Text>
            </Space>
            : '-'
    }, {
        title: '证件信息',
        search: false,
        width: 160,
        render: (_, row) => <div className={styles.cellStack}>
            <span>{getIdTypeName(row.idType) || '证件类型未知'}</span>
            <span className={styles.cellSub}>{row.idNum || '未填写证件号'}</span>
        </div>
    }, {
        title: '预约时间',
        dataIndex: 'reservationTime',
        valueType: 'date',
        width: 140,
        fieldProps: {style: {width: '100%'}},
        render: (_, row) => {
            const {date, time} = splitDateTime(row.reservationTime);
            return <div className={styles.cellStack}>
                <span>{date}</span>
                {time ? <span className={styles.cellSub}><ClockCircleOutlined/>{time}</span> : null}
            </div>;
        }
    }, {
        title: '状态',
        dataIndex: 'reservationStatus',
        search: false,
        width: 220,
        render: (_, row) => {
            // 核销/取消详情用后端返回的时间或操作人判空，而非状态码：
            // 避免状态异常但已有核销/取消记录的历史订单丢失详情。
            const hasVerify = !!(row.verifyTime || row.verifyBy);
            const hasCancel = !!row.cancelTime;
            // 日期时间较长，列宽已适配；禁止换行，避免「2026-11-28」与「15:34:46」被拆成两行
            const detailStyle: CSSProperties = {whiteSpace: 'nowrap'};
            return <div className={styles.cellStack}>
                <StatusPill code={row.reservationStatus} name={row.reservationStatusName}/>
                {hasVerify ? <>
                    <span className={styles.cellSub} style={detailStyle}>核销时间：{row.verifyTime || '-'}</span>
                    <span className={styles.cellSub} style={detailStyle}>核销人：{row.verifyBy || '-'}</span>
                </> : null}
                {hasCancel ? <span className={styles.cellSub} style={detailStyle}>取消时间：{row.cancelTime}</span> : null}
            </div>;
        }
    }, {
        title: '订单来源',
        dataIndex: 'orderSource',
        // 后端列表 where 目前没有 orderSource 条件，先关闭搜索，避免出现「能选但不生效」的筛选项
        search: false,
        width: 120,
        render: (_, row) => <SourcePill code={row.orderSource} name={row.orderSourceName}/>
    }, {
        title: '下单时间',
        dataIndex: 'createTime',
        search: false,
        width: 140,
        render: (_, row) => {
            const {date, time} = splitDateTime(row.createTime);
            return <div className={styles.cellStack}>
                <span>{date}</span>
                {time ? <span className={styles.cellSub}>{time}</span> : null}
            </div>;
        }
    }, {
        title: '操作',
        valueType: 'option',
        fixed: 'right',
        width: 210,
        render: (_, row) => [
            <PermissionButton key="persons" type="link" size="small" icon={<TeamOutlined/>}
                              permission="sunpalaceartspace:reservationOrder:query"
                              onClick={() => openPersons(row)}>人员</PermissionButton>,
            // 只有「待核销」订单可取消；无 :cancel 权限时 PermissionButton 直接隐藏
            ...(row.reservationStatus === 0 ? [
                <PermissionButton key="cancel" type="link" size="small" icon={<StopOutlined/>}
                                  permission="sunpalaceartspace:reservationOrder:cancel"
                                  onClick={() => confirmCancel(row)}>取消</PermissionButton>
            ] : []),
            <PermissionButton key="delete" type="link" size="small" danger icon={<DeleteOutlined/>}
                              permission="sunpalaceartspace:reservationOrder:remove"
                              onClick={() => confirmDelete([row.reservationOrderId!],
                                  `确认删除订单「${row.reservationNum}」？`)}>删除</PermissionButton>
        ]
    }];

    const statItems: StatFilterItem[] = [
        // 成功预约人数是人数维度（预约人 + 随行），不是订单状态，故为不可点击的纯统计卡
        {
            key: '__users__',
            label: '成功预约人数',
            value: totalUserCount,
            sub: '人',
            icon: <TeamOutlined/>,
            color: '#0ea5e9',
            background: '#e6f6fe',
            clickable: false
        },
        ...STATUS_ITEMS.map(item => ({
            key: item.key,
            label: item.label,
            value: counts[item.key],
            icon: item.icon,
            color: item.color,
            background: item.background
        }))
    ];

    return <PageContainer pageHeaderRender={false}
                          token={{paddingInlinePageContainerContent: 0, paddingBlockPageContainerContent: 0}}>
        <div className={styles.page}>
            <PageHero
                crumb={<>艺术空间&nbsp;›&nbsp;<b>预约订单</b></>}
                title="预约订单"
                description="查看会员提交的预约记录、出行人信息与核销状态"
                updatedAt={updatedAt}
                onRefresh={() => {
                    tableRef.current?.reload();
                    loadCounts();
                }}
            />
            <div className={styles.content}>
                <StatFilterBar
                    items={statItems}
                    activeKey={activeStatus}
                    onChange={setActiveStatus}
                />
                <ProTable<ReservationOrderRecord>
                    rowKey="reservationOrderId"
                    actionRef={tableRef}
                    columns={columns}
                    scroll={{x: 1730}}
                    cardProps={{bodyStyle: {padding: '14px 16px'}}}
                    // 状态筛选作为额外参数传入：变化后自动回到第一页并重新请求
                    params={{reservationStatus: activeStatus || undefined}}
                    search={{labelWidth: 'auto', defaultCollapsed: false}}
                    options={{reload: true, density: false, setting: false}}
                    request={async ({current, pageSize, reservationTime, ...params}) => {
                        // 记录当前分页，供「序号」列计算跨页连续编号
                        currentRef.current = current ?? 1;
                        pageSizeRef.current = pageSize ?? 10;
                        const queryParams = {
                            ...params,
                            // valueType:'date' 经 dateFormatter 后已是 'YYYY-MM-DD'，slice 只为兜底
                            reservationTime: reservationTime ? String(reservationTime).slice(0, 10) : undefined
                        };
                        // 记录本次查询条件（不含分页），导出时原样复用，保证「查到什么就导出什么」
                        lastQueryRef.current = queryParams;
                        try {
                            const result = await listOrders({...queryParams, pageNum: current, pageSize});
                            // 后端异常（网关「服务未找到」等）只返回 {code, msg}，没有 data。
                            // 类型上 SpasTableResponse.data 是必填，运行期却可能缺失，
                            // 直接读 result.data.total 会抛 TypeError 让整个页面崩掉。
                            const payload = result?.data;
                            if (!payload || (result.code !== 200 && result.code !== 0)) {
                                totalRef.current = 0;
                                reportListError(result?.msg);
                                return {data: [], total: 0, success: false};
                            }
                            lastErrorRef.current = '';
                            totalRef.current = payload.total ?? 0;
                            return {
                                data: payload.rows ?? [],
                                total: payload.total ?? 0,
                                success: true
                            };
                        } catch {
                            totalRef.current = 0;
                            reportListError();
                            return {data: [], total: 0, success: false};
                        }
                    }}
                    toolBarRender={() => [
                        <PermissionButton key="add" type="primary" icon={<PlusOutlined/>}
                                          permission="sunpalaceartspace:reservationOrder:add"
                                          onClick={() => setManualOpen(true)}>手动添加</PermissionButton>,
                        <PermissionButton key="export" icon={<ExportOutlined/>}
                                          permission="sunpalaceartspace:reservationOrder:export"
                                          onClick={() => {
                                              // 查询结果为 0 条时直接提示，不发起导出请求（否则会下载一个只有表头的空文件）
                                              if (!totalRef.current) {
                                                  message.warning('当前查询条件下没有数据，无需导出');
                                                  return;
                                              }
                                              // 复用最近一次列表请求的参数（含项目 / 预约日期 / 状态 / 姓名 / 电话等筛选，
                                              // 以及顶部统计卡带出的 reservationStatus），与查询口径完全一致。
                                              // 后端 export 接口签名是 @RequestBody ReservationOrderReq，支持带条件导出。
                                              const params = pruneQueryParams(lastQueryRef.current);
                                              // 导出走 @RequestBody + Jackson，reservationTime 是 Date 且按
                                              // "yyyy-MM-dd HH:mm:ss" 严格解析；列表 GET 能接受的纯日期串
                                              // 直接传会被拒绝（HttpMessageConversionException），补上时分秒。
                                              // 查询条件是 >= 当天 00:00 且 < 次日 00:00，语义与纯日期一致。
                                              if (typeof params.reservationTime === 'string'
                                                  && /^\d{4}-\d{2}-\d{2}$/.test(params.reservationTime)) {
                                                  params.reservationTime = `${params.reservationTime} 00:00:00`;
                                              }
                                              void downloadFile(
                                                  '/spas/reservation/order/export',
                                                  params,
                                                  `预约订单_${Date.now()}.xlsx`
                                              ).then(() => message.success('导出成功'));
                                          }}>导出数据</PermissionButton>
                    ]}
                />
            </div>
        </div>
        <Modal
            title={<Space size={8}>
                <span style={{
                    display: 'inline-flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    width: 22,
                    height: 22,
                    color: '#4f6ef7',
                    background: '#eef1fe',
                    borderRadius: 6,
                    fontSize: 13
                }}><IdcardOutlined/></span>
                <span style={{fontWeight: 600}}>预约人员信息</span>
                <Typography.Text type="secondary" style={{fontSize: 12, fontWeight: 400}}>
                    单号 {orderNum} · 共 {persons.length} 人
                </Typography.Text>
            </Space>}
            open={personOpen}
            width={760}
            destroyOnHidden
            onCancel={() => setPersonOpen(false)}
            footer={<Button onClick={() => setPersonOpen(false)}>关闭</Button>}
        >
            <div className={styles.personGrid}>
                {persons.map(person => <div key={person.key} className={styles.personCard}>
                    <span className={`${styles.personAvatar} ${person.self ? '' : styles.personAvatarComp}`}>
                        {person.self ? <UserOutlined/> : (person.index ?? 1)}
                    </span>
                    <div className={styles.personInfo}>
                        <div className={styles.personName}>
                            {person.name || '未填写姓名'}
                            <Tag bordered={false} color={person.self ? 'processing' : 'cyan'}
                                 style={{margin: 0, borderRadius: 20, fontSize: 11, fontWeight: 600}}>
                                {person.self ? '预约人' : `随行 ${person.index}`}
                            </Tag>
                        </div>
                        <div className={styles.personRow}>
                            <span className={styles.personRowLabel}>电话</span>
                            {person.phone || '未填写'}
                        </div>
                        <div className={styles.personRow}>
                            <span className={styles.personRowLabel}>证件</span>
                            {person.idType ? `${person.idType} · ` : ''}{person.idNum || '未填写'}
                        </div>
                    </div>
                </div>)}
                {!persons.length ? <div className={styles.cellSub}>无人员信息</div> : null}
            </div>
        </Modal>
        <ManualOrderModal
            open={manualOpen}
            onClose={() => setManualOpen(false)}
            onSuccess={() => {
                setManualOpen(false);
                tableRef.current?.reload();
                loadCounts();
            }}
        />
        <OrderQrcodeModal open={!!qrOrder} order={qrOrder} onClose={() => setQrOrder(null)}/>
    </PageContainer>;
}
