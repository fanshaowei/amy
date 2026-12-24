import {StarOutlined} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {ProTable} from '@ant-design/pro-components';
import type {ProColumns} from '@ant-design/pro-components';
import {Tag} from 'antd';
import {formatUnixTime} from '@/services/shop/common';
import {listPointsLog} from '@/services/shop/user';
import type {PointsLogRecord} from '@/services/shop/user';

export default function PointLogPage() {
    const columns: ProColumns<PointsLogRecord>[] = [
        {title: '日志 ID', dataIndex: 'logId', search: false, width: 90},
        {title: '会员 ID', dataIndex: 'userId', valueType: 'digit', width: 100},
        {
            title: '变动积分',
            dataIndex: 'points',
            search: false,
            width: 110,
            render: (_, r) => (
                <Tag color={(r.points ?? 0) >= 0 ? 'success' : 'error'}>
                    {(r.points ?? 0) >= 0 ? '+' : ''}{r.points}
                </Tag>
            ),
        },
        {title: '变动说明', dataIndex: 'changeDesc', search: false},
        {title: '变动类型', dataIndex: 'changeType', search: false, width: 100, valueEnum: {0: {text: '减少'}, 1: {text: '增加'}}},
        {title: '变动时间', dataIndex: 'changeTime', search: false, width: 170, render: (_, r) => formatUnixTime(r.changeTime)},
    ];

    return (
        <ShopPage title="积分日志" description="会员积分增减流水记录，由下单/签到/后台调整等业务流程自动写入" icon={<StarOutlined/>}>
            <ProTable<PointsLogRecord>
                rowKey="logId"
                columns={columns}
                pagination={{defaultPageSize: 15}}
                search={{labelWidth: 'auto'}}
                request={async (params) => {
                    const res = await listPointsLog({
                        keyword: params.keyword,
                        pageNum: params.current,
                        pageSize: params.pageSize,
                    });
                    return {data: res.rows, total: res.total, success: true};
                }}
            />
        </ShopPage>
    );
}
