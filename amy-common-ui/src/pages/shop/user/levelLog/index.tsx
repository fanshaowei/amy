import {FileTextOutlined} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {ProTable} from '@ant-design/pro-components';
import type {ProColumns} from '@ant-design/pro-components';
import {formatUnixTime} from '@/services/shop/common';
import {listRankLogs} from '@/services/shop/user';
import type {RankLogRecord} from '@/services/shop/user';

export default function LevelLogPage() {
    const columns: ProColumns<RankLogRecord>[] = [
        {title: 'ID', dataIndex: 'id', search: false, width: 80},
        {title: '会员 ID', dataIndex: 'userId', valueType: 'digit', width: 100},
        {title: '原等级 ID', dataIndex: 'rankId', search: false, width: 100},
        {title: '等级名称', dataIndex: 'rankName', search: false, width: 130},
        {title: '变更类型', dataIndex: 'rankType', search: false, width: 100, valueEnum: {1: {text: '等级变更'}, 2: {text: '成长值'}}},
        {title: '备注', dataIndex: 'remark', search: false},
        {title: '变更时间', dataIndex: 'changeTime', search: false, width: 170, render: (_, r) => formatUnixTime(r.changeTime)},
    ];

    return (
        <ShopPage title="等级日志" description="会员等级变更历史记录，由等级升级/降级流程自动写入" icon={<FileTextOutlined/>}>
            <ProTable<RankLogRecord>
                rowKey="id"
                columns={columns}
                pagination={{defaultPageSize: 15}}
                search={{labelWidth: 'auto'}}
                request={async (params) => {
                    const res = await listRankLogs({keyword: params.keyword});
                    return {data: res.rows, total: res.total, success: true};
                }}
            />
        </ShopPage>
    );
}
