import {AuditOutlined, CheckOutlined, CloseOutlined, EyeOutlined} from '@ant-design/icons';
import {ShopPage} from '../../ShopPage';
import {ProTable} from '@ant-design/pro-components';
import type {ProColumns} from '@ant-design/pro-components';
import {Button, Descriptions, Drawer, Input, message} from 'antd';
import {useRef, useState} from 'react';
import {formatUnixTime} from '@/services/shop/common';
import {listCompanies, getCompany, auditCompany} from '@/services/shop/user';
import type {UserCompanyRecord} from '@/services/shop/user';

export default function CertificationPage() {
    const actionRef = useRef<any>();
    const [detail, setDetail] = useState<UserCompanyRecord | null>(null);
    const [remark, setRemark] = useState('');

    const openDetail = async (id: number) => {
        setDetail(await getCompany(id));
        setRemark('');
    };

    const audit = async (id: number, status: number) => {
        const ok = await auditCompany(id, status, remark);
        if (ok) {
            message.success(status === 2 ? '已通过' : '已拒绝');
            setDetail(null);
            actionRef.current?.reload();
        } else message.error('操作失败');
    };

    const columns: ProColumns<UserCompanyRecord>[] = [
        {title: 'ID', dataIndex: 'id', search: false, width: 70},
        {title: '会员 ID', dataIndex: 'userId', valueType: 'digit', width: 100},
        {title: '企业名称', dataIndex: 'companyName', ellipsis: true},
        {title: '联系人', dataIndex: 'contactName', search: false, width: 120},
        {title: '联系电话', dataIndex: 'contactMobile', search: false, width: 130},
        {title: '类型', dataIndex: 'type', search: false, width: 100, valueEnum: {1: {text: '个人'}, 2: {text: '企业'}}},
        {title: '状态', dataIndex: 'status', width: 100, valueEnum: {1: {text: '待审核', status: 'Processing'}, 2: {text: '已通过', status: 'Success'}, 3: {text: '已拒绝', status: 'Error'}}},
        {title: '申请时间', dataIndex: 'addTime', search: false, width: 170, render: (_, r) => formatUnixTime(r.addTime)},
        {title: '操作', search: false, width: 100, render: (_, r) => (
            <Button type="link" icon={<EyeOutlined/>} onClick={() => openDetail(r.id)}>审核</Button>
        )},
    ];

    return (
        <ShopPage title="企业认证" description="审核会员提交的企业认证申请，通过后同步会员认证状态" icon={<AuditOutlined/>}>
            <ProTable<UserCompanyRecord>
                rowKey="id"
                actionRef={actionRef}
                columns={columns}
                pagination={{defaultPageSize: 15}}
                search={{labelWidth: 'auto'}}
                request={async (params) => {
                    const res = await listCompanies({
                        keyword: params.keyword,
                        type: params.type,
                        status: params.status,
                        pageNum: params.current,
                        pageSize: params.pageSize,
                    });
                    return {data: res.rows, total: res.total, success: true};
                }}
            />
            <Drawer
                title="企业认证审核"
                open={!!detail}
                onClose={() => setDetail(null)}
                width={620}
                extra={detail && detail.status === 1 ? [
                    <Button key="reject" danger icon={<CloseOutlined/>} onClick={() => audit(detail.id, 3)}>拒绝</Button>,
                    <Button key="pass" type="primary" icon={<CheckOutlined/>} onClick={() => audit(detail.id, 2)}>通过</Button>,
                ] : []}
            >
                {detail && (
                    <>
                        <Descriptions column={1} bordered size="small">
                            <Descriptions.Item label="企业名称">{detail.companyName}</Descriptions.Item>
                            <Descriptions.Item label="会员 ID">{detail.userId}</Descriptions.Item>
                            <Descriptions.Item label="联系人">{detail.contactName || '-'}</Descriptions.Item>
                            <Descriptions.Item label="联系电话">{detail.contactMobile || '-'}</Descriptions.Item>
                            <Descriptions.Item label="类型">{detail.type === 1 ? '个人' : '企业'}</Descriptions.Item>
                            <Descriptions.Item label="状态">
                                {detail.status === 1 ? '待审核' : detail.status === 2 ? '已通过' : '已拒绝'}
                            </Descriptions.Item>
                            <Descriptions.Item label="申请时间">{formatUnixTime(detail.addTime)}</Descriptions.Item>
                            <Descriptions.Item label="审核时间">{formatUnixTime(detail.auditTime)}</Descriptions.Item>
                            <Descriptions.Item label="审核备注">{detail.auditRemark || '-'}</Descriptions.Item>
                        </Descriptions>
                        <div style={{marginTop: 16}}>
                            <div style={{marginBottom: 8}}>认证资料（JSON）：</div>
                            <pre style={{background: '#f5f5f5', padding: 12, borderRadius: 6, maxHeight: 220, overflow: 'auto'}}>
                                {formatCompanyData(detail.companyData)}
                            </pre>
                        </div>
                        {detail.status === 1 && (
                            <div style={{marginTop: 16}}>
                                <div style={{marginBottom: 8}}>审核备注：</div>
                                <Input.TextArea rows={3} value={remark} onChange={(e) => setRemark(e.target.value)} placeholder="可填写拒绝原因"/>
                            </div>
                        )}
                    </>
                )}
            </Drawer>
        </ShopPage>
    );
}

function formatCompanyData(json: string): string {
    if (!json) return '-';
    try { return JSON.stringify(JSON.parse(json), null, 2); } catch { return json; }
}
