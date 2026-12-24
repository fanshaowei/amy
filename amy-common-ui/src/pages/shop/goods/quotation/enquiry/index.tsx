import {ShopPage} from '../../../ShopPage';
import {DeleteOutlined, EditOutlined, MessageOutlined, PlusOutlined} from '@ant-design/icons';
import {
    ModalForm,
    ProFormSelect,
    ProFormText,
    ProFormTextArea,
    ProTable
} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import {App, Descriptions, Modal, Tag, Typography} from 'antd';
import {useRef, useState} from 'react';
import {PermissionButton} from '@/components/PermissionButton';
import {formatUnixTime} from '@/services/shop/common';
import {
    batchDeletePriceInquiries,
    deletePriceInquiry,
    getPriceInquiry,
    listPriceInquiries,
    replyPriceInquiry
} from '@/services/shop/inventory';
import type {PriceInquiryRecord} from '@/services/shop/inventory';

export default function PriceInquiryPage() {
    const {message, modal} = App.useApp();
    const actionRef = useRef<ActionType>();
    const [selected, setSelected] = useState<React.Key[]>([]);
    const [viewing, setViewing] = useState<PriceInquiryRecord | null>();
    const [replying, setReplying] = useState<PriceInquiryRecord | null>();

    const openView = async (record: PriceInquiryRecord) => {
        setViewing((await getPriceInquiry(record.id!)) || record);
    };

    const columns: ProColumns<PriceInquiryRecord>[] = [
        {title: '询价 ID', dataIndex: 'id', search: false, width: 80},
        {title: '商品 ID', dataIndex: 'productId', valueType: 'digit', width: 90},
        {title: '联系手机', dataIndex: 'mobile', width: 130},
        {title: '询价内容', dataIndex: 'content', search: false, ellipsis: true, render: (_, r) => r.content || '-'},
        {
            title: '状态',
            dataIndex: 'status',
            valueType: 'select',
            valueEnum: {'0': {text: '未回复'}, '1': {text: '已回复'}},
            width: 90,
            render: (_, record) => (
                <Tag color={record.status === 1 ? 'success' : 'warning'}>
                    {record.status === 1 ? '已回复' : '未回复'}
                </Tag>
            ),
        },
        {title: '回复内容', dataIndex: 'remark', search: false, ellipsis: true, render: (_, r) => r.remark || '-'},
        {title: '店铺 ID', dataIndex: 'shopId', valueType: 'digit', width: 90},
        {
            title: '提交时间',
            dataIndex: 'createTime',
            search: false,
            width: 170,
            render: (_, record) => formatUnixTime(record.createTime),
        },
        {
            title: '操作',
            valueType: 'option',
            width: 200,
            fixed: 'right',
            render: (_, record) => [
                <PermissionButton key="view" type="link" size="small" permission="shop:priceInquiry:query"
                                  onClick={() => void openView(record)}>详情</PermissionButton>,
                <PermissionButton key="reply" type="link" size="small" icon={<MessageOutlined/>}
                                  permission="shop:priceInquiry:edit"
                                  onClick={() => setReplying(record)}>回复</PermissionButton>,
                <PermissionButton key="del" type="link" danger size="small" icon={<DeleteOutlined/>}
                                  permission="shop:priceInquiry:remove"
                                  onClick={() => modal.confirm({
                                      title: `确认删除询价记录 #${record.id}？`,
                                      onOk: async () => {
                                          await deletePriceInquiry(record.id!);
                                          message.success('删除成功');
                                          actionRef.current?.reload();
                                      },
                                  })}>删除</PermissionButton>,
            ],
        },
    ];

    return (
        <ShopPage title="商品询价" description="查看买家提交的询价需求并及时回复报价" icon={<MessageOutlined/>}>
            <ProTable<PriceInquiryRecord>
                rowKey="id"
                actionRef={actionRef}
                columns={columns}
                pagination={false}
                search={{labelWidth: 'auto'}}
                rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                request={async (params) => {
                    const res = await listPriceInquiries({
                        mobile: String(params.mobile ?? '').trim() || undefined,
                        status: params.status ?? undefined,
                        productId: params.productId ?? undefined,
                        shopId: params.shopId ?? undefined,
                    });
                    return {data: res.rows, total: res.total, success: true};
                }}
                toolBarRender={() => [
                    <PermissionButton key="batch" danger icon={<DeleteOutlined/>}
                                      permission="shop:priceInquiry:remove" disabled={!selected.length}
                                      onClick={() => modal.confirm({
                                          title: `确认删除选中的 ${selected.length} 条询价记录？`,
                                          onOk: async () => {
                                              await batchDeletePriceInquiries(selected);
                                              message.success('删除成功');
                                              setSelected([]);
                                              actionRef.current?.reload();
                                          },
                                      })}>批量删除</PermissionButton>,
                    <Typography.Text key="tip" type="secondary">询价由前台会员提交，回复后状态变为已回复</Typography.Text>,
                ]}
            />

            <Modal title={`询价详情 #${viewing?.id ?? ''}`} open={Boolean(viewing)} footer={null} width={640}
                   destroyOnHidden onCancel={() => setViewing(null)}>
                {viewing ? (
                    <Descriptions column={1} size="small" bordered items={[
                        {label: '商品 ID', children: viewing.productId ?? '-'},
                        {label: '联系手机', children: viewing.mobile || '-'},
                        {label: '询价内容', children: viewing.content || '-'},
                        {label: '回复内容', children: viewing.remark || '-'},
                        {label: '状态', children: viewing.status === 1 ? '已回复' : '未回复'},
                        {label: '提交时间', children: formatUnixTime(viewing.createTime)},
                        {label: '店铺 ID', children: viewing.shopId ?? '-'},
                    ]}/>
                ) : null}
            </Modal>

            <ModalForm<{ remark: string }>
                title={`回复询价 #${replying?.id ?? ''}`}
                open={Boolean(replying)}
                modalProps={{destroyOnHidden: true, onCancel: () => setReplying(null)}}
                onFinish={async (values) => {
                    await replyPriceInquiry(replying!.id!, values.remark);
                    message.success('回复成功');
                    setReplying(null);
                    actionRef.current?.reload();
                    return true;
                }}
            >
                <ProFormText label="联系手机" initialValue={replying?.mobile || '-'} fieldProps={{disabled: true}}/>
                <ProFormTextArea name="remark" label="回复内容" fieldProps={{rows: 4, showCount: true}}
                                 rules={[{required: true, message: '请输入回复内容'}]}/>
            </ModalForm>
        </ShopPage>
    );
}
