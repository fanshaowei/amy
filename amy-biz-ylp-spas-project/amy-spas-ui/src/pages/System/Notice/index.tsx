import {DeleteOutlined, EditOutlined, PlusOutlined} from '@ant-design/icons';
import {
    ModalForm,
    PageContainer,
    ProFormItem,
    ProFormRadio,
    ProFormSelect,
    ProFormSwitch,
    ProFormText,
    ProTable
} from '@ant-design/pro-components';
import type {ActionType, ProColumns} from '@ant-design/pro-components';
import {App, Drawer, Image, Modal, Tag, Typography} from 'antd';
import {useRef, useState} from 'react';
import {ImageUpload} from '@/components/ImageUpload';
import {PermissionButton} from '@/components/PermissionButton';
import {ProFormRichText} from '@/components/RichTextEditor';
import {useDict} from '@/hooks/useDict';
import {
    addNotice,
    deleteNotices,
    getNotice,
    listNoticeReadUsers,
    listNotices,
    updateNotice
} from '@/services/system/notice';
import type {NoticeReadUser, NoticeRecord} from '@/services/system/notice';

/** 表单里用勾选框，提交/回显时与后端的 1/0 互转 */
type NoticeFormValues = Omit<NoticeRecord, 'showTitle'> & { showTitle: boolean };

export default function NoticePage() {
    const {message, modal} = App.useApp();
    const ref = useRef<ActionType>();
    const readRef = useRef<ActionType>();
    const [selected, setSelected] = useState<React.Key[]>([]);
    const [editing, setEditing] = useState<NoticeRecord>();
    const [open, setOpen] = useState(false);
    const [preview, setPreview] = useState<NoticeRecord>();
    const [readNotice, setReadNotice] = useState<NoticeRecord>();
    const [readOpen, setReadOpen] = useState(false);
    const typeDict = useDict('sys_notice_type');
    const statusDict = useDict('sys_notice_status');
    const openForm = async (r?: NoticeRecord) => {
        setEditing(r?.noticeId ? (await getNotice(r.noticeId)).data : {
            noticeTitle: '',
            noticeType: '1',
            status: '0',
            noticeContent: '',
            coverImage: '',
            showTitle: '1'
        });
        setOpen(true);
    };
    const columns: ProColumns<NoticeRecord>[] = [{
        title: '序号',
        dataIndex: 'noticeId',
        search: false
    }, {
        title: '公告标题',
        dataIndex: 'noticeTitle',
        render: (_, r) => <a onClick={async () => setPreview((await getNotice(r.noticeId!)).data)}>{r.noticeTitle}</a>
    }, {
        title: '封面图',
        dataIndex: 'coverImage',
        search: false,
        render: (_, r) => r.coverImage
            ? <Image src={r.coverImage} width={56} height={40} style={{objectFit: 'cover', borderRadius: 4}}/>
            : '-'
    }, {title: '操作人员', dataIndex: 'createBy'}, {
        title: '公告类型',
        dataIndex: 'noticeType',
        valueType: 'select',
        valueEnum: Object.fromEntries(typeDict.options.map((i) => [i.value, {text: i.label}])),
        render: (_, r) => typeDict.options.find((i) => i.value === r.noticeType)?.label || r.noticeType
    }, {
        title: '状态',
        dataIndex: 'status',
        search: false,
        render: (_, r) => <Tag
            color={r.status === '0' ? 'success' : 'default'}>{statusDict.options.find((i) => i.value === r.status)?.label || r.status}</Tag>
    }, {
        title: '首页标题',
        dataIndex: 'showTitle',
        search: false,
        render: (_, r) => <Tag color={r.showTitle !== '0' ? 'success' : 'default'}>
            {r.showTitle !== '0' ? '显示' : '不显示'}
        </Tag>
    }, {title: '创建者', dataIndex: 'createBy', search: false}, {
        title: '创建时间',
        dataIndex: 'createTime',
        search: false
    }, {
        title: '操作',
        valueType: 'option',
        render: (_, r) => [<PermissionButton key="read" type="link" permission="system:notice:list" onClick={() => {
            setReadNotice(r);
            setReadOpen(true);
        }}>已读用户</PermissionButton>, <PermissionButton key="e" type="link" permission="system:notice:edit"
                                                          onClick={() => void openForm(r)}>修改</PermissionButton>,
            <PermissionButton key="d" type="link" danger permission="system:notice:remove"
                              onClick={() => modal.confirm({
                                  title: `确认删除公告「${r.noticeTitle}」？`,
                                  onOk: async () => {
                                      await deleteNotices([r.noticeId!]);
                                      message.success('删除成功');
                                      ref.current?.reload();
                                  }
                              })}>删除</PermissionButton>]
    }];
    return <PageContainer header={{title: false}}><ProTable<NoticeRecord> rowKey="noticeId" actionRef={ref} columns={columns}
                                                  rowSelection={{selectedRowKeys: selected, onChange: setSelected}}
                                                  request={async ({current, pageSize, ...p}) => {
                                                      const r = await listNotices({...p, pageNum: current, pageSize});
                                                      return {data: r.rows, total: r.total, success: r.code === 200};
                                                  }} toolBarRender={() => [<PermissionButton key="a" type="primary"
                                                                                             icon={<PlusOutlined/>}
                                                                                             permission="system:notice:add"
                                                                                             onClick={() => void openForm()}>新增</PermissionButton>,
        <PermissionButton key="e" icon={<EditOutlined/>} permission="system:notice:edit"
                          disabled={selected.length !== 1} onClick={() => void openForm({
            noticeId: Number(selected[0]),
            noticeTitle: ''
        })}>修改</PermissionButton>,
        <PermissionButton key="d" danger icon={<DeleteOutlined/>} permission="system:notice:remove"
                          disabled={!selected.length} onClick={() => modal.confirm({
            title: `确认删除公告编号「${selected.join(',')}」？`,
            onOk: async () => {
                await deleteNotices(selected);
                setSelected([]);
                message.success('删除成功');
                ref.current?.reload();
            }
        })}>删除</PermissionButton>]}/>
        <ModalForm<NoticeFormValues> title={editing?.noticeId ? '修改公告' : '添加公告'} open={open}
                                     initialValues={editing ? {...editing, showTitle: editing.showTitle !== '0'} : undefined}
                                     modalProps={{destroyOnHidden: true, width: 800, onCancel: () => setOpen(false)}} grid
                                     onFinish={async (v) => {
                                         const d: NoticeRecord = {...editing, ...v, showTitle: v.showTitle ? '1' : '0'};
                                         editing?.noticeId ? await updateNotice(d) : await addNotice(d);
                                         message.success(editing?.noticeId ? '修改成功' : '新增成功');
                                         setOpen(false);
                                         ref.current?.reload();
                                         return true;
                                     }}><ProFormText name="noticeTitle" label="公告标题" colProps={{span: 12}}
                                                 rules={[{required: true}]}/><ProFormSelect name="noticeType"
                                                                                            label="公告类型"
                                                                                            colProps={{span: 12}}
                                                                                            options={typeDict.options}
                                                                                            rules={[{required: true}]}/><ProFormRadio.Group
            name="status" label="状态" colProps={{span: 24}} options={statusDict.options}/><ProFormSwitch
            name="showTitle" label="是否显示标题" colProps={{span: 24}} valuePropName="checked"
            tooltip="开启后，小程序首页公告轮播会显示该公告标题"/><ProFormItem
            name="coverImage" label="封面图" colProps={{span: 24}}><ImageUpload size={96} fit="cover"
                                                                               emptyText="暂无封面" clearable
                                                                               maxSizeMB={5}
                                                                               hint="建议 16:9 横图，不超过 5MB；留空则不设置封面"/></ProFormItem><ProFormRichText name="noticeContent" label="内容" colProps={{span: 24}}
                             placeholder="请输入公告内容"/></ModalForm>
        <Modal title={preview?.noticeTitle} open={Boolean(preview)} width={860} footer={null}
               onCancel={() => setPreview(undefined)}><Typography.Text
            type="secondary">{preview?.createBy} · {preview?.createTime}</Typography.Text>
            {preview?.coverImage ? <Image src={preview.coverImage} alt="公告封面" width={240} height={135}
                                          style={{objectFit: 'cover', borderRadius: 6, marginTop: 12}}/> : null}
            <iframe title="公告内容" sandbox="" srcDoc={preview?.noticeContent || ''}
                    style={{width: '100%', minHeight: 420, marginTop: 16, border: '1px solid #f0f0f0'}}/>
        </Modal>
        <Drawer title={`「${readNotice?.noticeTitle || ''}」已读用户`} width={820} open={readOpen}
                onClose={() => setReadOpen(false)} destroyOnHidden><ProTable<NoticeReadUser> rowKey="userId"
                                                                                            actionRef={readRef}
                                                                                            columns={[{
                                                                                                title: '登录名称',
                                                                                                dataIndex: 'userName'
                                                                                            }, {
                                                                                                title: '用户名称',
                                                                                                dataIndex: 'nickName'
                                                                                            }, {
                                                                                                title: '所属部门',
                                                                                                dataIndex: 'deptName',
                                                                                                search: false
                                                                                            }, {
                                                                                                title: '手机号码',
                                                                                                dataIndex: 'phonenumber',
                                                                                                search: false
                                                                                            }, {
                                                                                                title: '阅读时间',
                                                                                                dataIndex: 'readTime',
                                                                                                search: false
                                                                                            }]} request={async ({
                                                                                                                    current,
                                                                                                                    pageSize,
                                                                                                                    ...p
                                                                                                                }) => {
            const r = await listNoticeReadUsers({...p, noticeId: readNotice?.noticeId, pageNum: current, pageSize});
            return {data: r.rows, total: r.total, success: r.code === 200};
        }}/></Drawer></PageContainer>;
}
