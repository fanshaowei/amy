import {HistoryOutlined} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {ProTable} from '@ant-design/pro-components';
import type {ProColumns} from '@ant-design/pro-components';
import {useState} from 'react';
import type {Key} from 'react';
import {listInventoryLogs} from '@/services/shop/inventory';
import type {InventoryLogRecord} from '@/services/shop/inventory';

/** 对齐原版 Tigshop-Admin views/product/productInventoryLog/List.vue */
const TYPE_TABS = {
    0: {text: '全部'},
    1: {text: '入库'},
    2: {text: '出库'},
};

export default function InventoryLogPage() {
    // 原版 el-table 的 selection 列（批量按钮与 batch/del 接口在原版均被注释，故不提供批量操作）
    const [selected, setSelected] = useState<Key[]>([]);

    const columns: ProColumns<InventoryLogRecord>[] = [
        {title: '商品名称', dataIndex: 'productName', search: false, width: 360, ellipsis: true},
        {title: '变化前库存', dataIndex: 'oldNumber', search: false, sorter: true},
        {title: '变化后库存', dataIndex: 'number', search: false, sorter: true},
        {title: '变化量', dataIndex: 'changeNumber', search: false, sorter: true},
        {title: '操作', dataIndex: 'desc', search: false, render: (_, r) => r.desc || '-'},
        {title: '操作时间', dataIndex: 'addTime', search: false, width: 200, sorter: true},
        // 原版搜索栏：关键词（按商品名称模糊）+ 全部/入库/出库 Tab
        {
            title: '关键词', dataIndex: 'keyword', hideInTable: true,
            fieldProps: {placeholder: '输入关键词', allowClear: true},
        },
        {
            title: '类型', dataIndex: 'type', hideInTable: true,
            valueType: 'radioButton', valueEnum: TYPE_TABS, initialValue: '0',
        },
    ];

    return (
        <ShopPage title="库存日志" description="追踪商品库存增减流水，由保存与下单等业务流程自动写入" icon={<HistoryOutlined/>}>
            <ProTable<InventoryLogRecord>
                rowKey="logId"
                columns={columns}
                search={{labelWidth: 'auto'}}
                pagination={{defaultPageSize: 15, showSizeChanger: true}}
                rowSelection={{selectedRowKeys: selected, onChange: (keys) => setSelected(keys)}}
                options={{reload: true, density: true, setting: true}}
                request={async (params, sort) => {
                    const sortField = sort ? Object.keys(sort)[0] : undefined;
                    const sortValue = sortField ? sort[sortField] : undefined;
                    const res = await listInventoryLogs({
                        keyword: String(params.keyword ?? '').trim() || undefined,
                        type: Number(params.type) || undefined,
                        page: Number(params.current) || 1,
                        size: Number(params.pageSize) || 15,
                        sort_field: sortField || 'log_id',
                        sort_order: sortValue === 'ascend' ? 'asc' : 'desc',
                    });
                    return {data: res.rows, total: res.total, success: true};
                }}
            />
        </ShopPage>
    );
}
