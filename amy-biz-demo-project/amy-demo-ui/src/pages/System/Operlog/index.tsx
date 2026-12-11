import {DeleteOutlined, DownloadOutlined, RightOutlined} from '@ant-design/icons';
import {PageContainer, ProTable} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import {App, Descriptions, Drawer, Table, Tag, Typography} from 'antd';
import type {ColumnsType} from 'antd/es/table';
import {useRef, useState} from 'react';
import {PermissionButton} from '@/components/PermissionButton';
import {useDict} from '@/hooks/useDict';
import {cleanOperlogs, deleteOperlogs, listOperlogs} from '@/services/system/operlog';
import type {OperlogRecord} from '@/services/system/operlog';
import {downloadFileWithQuery} from '@/utils/download';
import {pruneQueryParams} from '@/utils/exportParams';

const formatJson = (value?: string) => {
    if (!value) return '（无数据）';
    try {
        return JSON.stringify(JSON.parse(value), null, 2);
    } catch {
        return value;
    }
};

/** 字段级变更项（后端 OperateDiff.DiffItem，见 amy-common-log） */
interface DiffItem {
    field?: string;
    label?: string;
    oldValue?: string;
    newValue?: string;
    /** 值展示类型：text/time/number/bool/rich，bool 渲染为标签 */
    type?: string;
}

interface DiffData {
    target?: string;
    items: DiffItem[];
}

/**
 * 解析新版差异日志：operParam 为 {"__diff__": {target, items:[...]}} 结构。
 * 旧日志不含 __diff__ 键或解析失败时返回 null，走原有「请求参数」纯 JSON 展示，完全向后兼容。
 */
const parseDiff = (operParam?: string): DiffData | null => {
    if (!operParam) return null;
    try {
        const obj = JSON.parse(operParam);
        const diff = obj?.__diff__ as DiffData | undefined;
        if (diff && Array.isArray(diff.items) && diff.items.length) return diff;
    } catch {
        // 非 JSON 或结构不符，按旧日志处理
    }
    return null;
};

const displayValue = (value?: string | null) => {
    if (value === null || value === undefined || value === '') return '（空）';
    return value;
};

/** 开关/状态类标签颜色：负向词（不可/关闭/隐藏/停用/失败）标红，正向标绿 */
const boolTagColor = (value?: string | null) => {
    if (!value) return 'default';
    return /不可|关闭|隐藏|停用|失败/.test(String(value)) ? 'error' : 'success';
};

/** 修改前的值：红底删除线胶囊 */
const oldStyle: React.CSSProperties = {
    display: 'inline-block',
    maxWidth: '100%',
    padding: '2px 10px',
    borderRadius: 4,
    background: '#fef2f2',
    color: '#c45656',
    textDecoration: 'line-through',
    textDecorationColor: 'rgba(196, 86, 86, 0.45)',
    wordBreak: 'break-all',
    whiteSpace: 'pre-wrap',
    lineHeight: 1.6
};
/** 修改后的值：绿底加粗胶囊 */
const newStyle: React.CSSProperties = {
    display: 'inline-block',
    maxWidth: '100%',
    padding: '2px 10px',
    borderRadius: 4,
    background: '#f0f9eb',
    color: '#529b2e',
    fontWeight: 600,
    wordBreak: 'break-all',
    whiteSpace: 'pre-wrap',
    lineHeight: 1.6
};

const renderDiffValue = (item: DiffItem, value?: string, isNew?: boolean) => {
    if (item.type === 'bool') {
        return <Tag color={boolTagColor(value)} style={{marginInlineEnd: 0}}>{displayValue(value)}</Tag>;
    }
    return <span style={isNew ? newStyle : oldStyle} title={value ?? undefined}>{displayValue(value)}</span>;
};

/** 变更对比表列：修改项 | 修改前 | 箭头 | 修改后 */
const diffColumns: ColumnsType<DiffItem> = [{
    title: '修改项',
    dataIndex: 'label',
    width: 170,
    render: (_, item) => <span style={{color: '#303133'}}>{item.label || item.field}</span>
}, {
    title: '修改前',
    dataIndex: 'oldValue',
    render: (_, item) => renderDiffValue(item, item.oldValue)
}, {
    title: '',
    width: 40,
    align: 'center',
    render: () => <RightOutlined style={{color: '#909399', fontSize: 12}}/>
}, {
    title: '修改后',
    dataIndex: 'newValue',
    render: (_, item) => renderDiffValue(item, item.newValue, true)
}];
export default function OperlogPage() {
    const {message, modal} = App.useApp();
    const ref = useRef<ActionType>();
    /** 最近一次列表查询参数（已剔除分页），导出时原样复用，保证「查到什么就导出什么」 */
    const lastQueryRef = useRef<Record<string, unknown>>({});
    const [selected, setSelected] = useState<React.Key[]>([]);
    const [detail, setDetail] = useState<OperlogRecord>();
    /** 详情数据为差异日志（operParam 含 __diff__）时展示变更对比，否则展示原始请求参数 */
    const diff = parseDiff(detail?.operParam);
    const typeDict = useDict('sys_oper_type');
    const statusDict = useDict('sys_common_status');
    const columns: ProColumns<OperlogRecord>[] = [{
        title: '日志编号',
        dataIndex: 'operId',
        search: false
    }, {title: '系统模块', dataIndex: 'title'}, {
        title: '操作类型',
        dataIndex: 'businessType',
        valueType: 'select',
        valueEnum: Object.fromEntries(typeDict.options.map((i) => [i.value, {text: i.label}])),
        render: (_, r) => typeDict.options.find((i) => Number(i.value) === r.businessType)?.label || r.businessType
    }, {title: '请求方式', dataIndex: 'requestMethod', search: false}, {
        title: '操作人员',
        dataIndex: 'operName',
        sorter: true
    }, {title: '操作地址', dataIndex: 'operIp'}, {
        title: '操作状态',
        dataIndex: 'status',
        valueType: 'select',
        valueEnum: Object.fromEntries(statusDict.options.map((i) => [i.value, {text: i.label}])),
        render: (_, r) => <Tag color={r.status === 0 ? 'success' : 'error'}>{r.status === 0 ? '正常' : '异常'}</Tag>
    }, {
        title: '操作日期',
        dataIndex: 'operTime',
        valueType: 'dateRange',
        sorter: true,
        search: {
            transform: (value) => ({
                params: {
                    beginTime: value?.[0],
                    endTime: value?.[1] ? `${value[1]} 23:59:59` : undefined
                }
            })
        },
        render: (_, r) => r.operTime || '-'
    }, {
        title: '消耗时间',
        dataIndex: 'costTime',
        search: false,
        sorter: true,
        render: (_, r) => `${r.costTime || 0}毫秒`
    }, {
        title: '操作',
        valueType: 'option',
        render: (_, r) => [<PermissionButton key="q" type="link" permission="system:operlog:query"
                                             onClick={() => setDetail(r)}>详细</PermissionButton>]
    }];
    return <PageContainer header={{title: false}}><ProTable<OperlogRecord> rowKey="operId" actionRef={ref} columns={columns}
                                                   rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                                                   request={async ({current, pageSize, ...p}, sort) => {
                                                       lastQueryRef.current = p;
                                                       const sortEntry = Object.entries(sort || {})[0];
                                                       const orderByColumn = sortEntry?.[0];
                                                       const direction = sortEntry?.[1];
                                                       const r = await listOperlogs({
                                                           ...p,
                                                           pageNum: current,
                                                           pageSize,
                                                           orderByColumn,
                                                           isAsc: direction
                                                       });
                                                       return {data: r.rows, total: r.total, success: r.code === 200};
                                                   }} toolBarRender={() => [<PermissionButton key="d" danger
                                                                                              icon={<DeleteOutlined/>}
                                                                                              permission="system:operlog:remove"
                                                                                              disabled={!selected.length}
                                                                                              onClick={() => modal.confirm({
                                                                                                  title: `确认删除日志编号「${selected.join(',')}」？`,
                                                                                                  onOk: async () => {
                                                                                                      await deleteOperlogs(selected);
                                                                                                      setSelected([]);
                                                                                                      message.success('删除成功');
                                                                                                      ref.current?.reload();
                                                                                                  }
                                                                                              })}>删除</PermissionButton>,
        <PermissionButton key="c" danger permission="system:operlog:remove" onClick={() => modal.confirm({
            title: '确认清空所有操作日志？', onOk: async () => {
                await cleanOperlogs();
                message.success('清空成功');
                ref.current?.reload();
            }
        })}>清空</PermissionButton>,
        <PermissionButton key="x" icon={<DownloadOutlined/>} permission="system:operlog:export"
                          onClick={() => void downloadFileWithQuery('/system/operlog/export', pruneQueryParams(lastQueryRef.current), `operlog_${Date.now()}.xlsx`)}>导出</PermissionButton>]}/>
        <Drawer title="操作日志详细" width={820} open={Boolean(detail)}
                onClose={() => setDetail(undefined)}><Descriptions bordered column={2} items={[{
            key: 'title',
            label: '操作模块',
            children: detail?.title || '-'
        }, {
            key: 'type',
            label: '业务类型',
            children: typeDict.options.find((i) => Number(i.value) === detail?.businessType)?.label || '-'
        }, {key: 'time', label: '操作时间', children: detail?.operTime || '-'}, {
            key: 'status',
            label: '执行状态',
            children: detail?.status === 0 ? '正常' : '异常'
        }, {key: 'name', label: '操作人员', children: detail?.operName || '-'}, {
            key: 'dept',
            label: '所属部门',
            children: detail?.deptName || '-'
        }, {
            key: 'ip',
            label: '操作地址',
            span: 2,
            children: `${detail?.operIp || '-'} ${detail?.operLocation || ''}`
        }, {
            key: 'url',
            label: '请求地址',
            span: 2,
            children: `${detail?.requestMethod || ''} ${detail?.operUrl || ''}`
        }, {key: 'method', label: '操作方法', span: 2, children: detail?.method || '-'}, {
            key: 'cost',
            label: '消耗时间',
            children: `${detail?.costTime || 0} 毫秒`
        }]}/>
        {diff ? <>
            <Typography.Title level={5} style={{marginTop: 24}}>
                变更对比
                {diff.target && <Tag style={{marginLeft: 8}}>{diff.target}</Tag>}
                <Tag color="warning" style={{marginLeft: 8}}>共 {diff.items.length} 处修改</Tag>
            </Typography.Title>
            <Table<DiffItem>
                size="small"
                rowKey={(_, index) => String(index ?? 0)}
                columns={diffColumns}
                dataSource={diff.items}
                pagination={false}
                style={{marginBottom: 16}}
            />
        </> : <>
            <Typography.Title level={5}>请求参数</Typography.Title><Typography.Paragraph
            copyable={{text: formatJson(detail?.operParam)}}>
            <pre>{formatJson(detail?.operParam)}</pre>
        </Typography.Paragraph></>}
        <Typography.Title level={5}>返回参数</Typography.Title><Typography.Paragraph
            copyable={{text: formatJson(detail?.jsonResult)}}>
            <pre>{formatJson(detail?.jsonResult)}</pre>
        </Typography.Paragraph>{detail?.status !== 0 && <><Typography.Title
            level={5}>异常信息</Typography.Title><Typography.Text type="danger">{detail?.errorMsg}</Typography.Text></>}
        </Drawer></PageContainer>;
}
