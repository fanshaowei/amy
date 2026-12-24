import {
    ModalForm,
    ProFormDigit,
    ProFormSelect,
    ProFormText,
    ProFormTextArea
} from '@ant-design/pro-components';
import {App} from 'antd';
import {
    addOrderLog,
    deliverOrder,
    modifyOrderConsignee,
    modifyOrderMoney,
    modifyOrderShipping,
    setOrderAdminNote
} from '@/services/shop/order';
import type {OrderRecord} from '@/services/shop/order';
import type {LogisticsCompanyRecord} from '@/services/shop/shipping';
import type {SelectOption} from '@/services/shop/common';
import {SHIPPING_METHOD_OPTIONS} from './constants';

export type OrderAction =
    | {type: 'deliver'; record: OrderRecord}
    | {type: 'money'; record: OrderRecord}
    | {type: 'consignee'; record: OrderRecord}
    | {type: 'shipping'; record: OrderRecord}
    | {type: 'note'; record: OrderRecord}
    | {type: 'log'; record: OrderRecord};

interface OrderActionModalProps {
    action: OrderAction | null;
    logistics: LogisticsCompanyRecord[];
    onClose: () => void;
    onSuccess: (tip: string) => void;
}

const TITLES: Record<OrderAction['type'], string> = {
    deliver: '订单发货',
    money: '修改订单金额',
    consignee: '修改收货人信息',
    shipping: '修改配送信息',
    note: '商家备注',
    log: '添加订单日志',
};

export function OrderActionModal({action, logistics, onClose, onSuccess}: OrderActionModalProps) {
    const {message} = App.useApp();
    if (!action) return null;

    const {record, type} = action;
    const title = `${TITLES[type]}${record.orderSn ? `「${record.orderSn}」` : ''}`;
    const logisticsOptions: SelectOption<number>[] = logistics
        .filter((item) => item.logisticsId != null)
        .map((item) => ({
            label: `${item.logisticsName}${item.logisticsCode ? `（${item.logisticsCode}）` : ''}`,
            value: item.logisticsId as number,
        }));

    const modalProps = {
        destroyOnHidden: true,
        onCancel: onClose,
        okButtonProps: {loading: false},
    };

    if (type === 'deliver') {
        return (
            <ModalForm<{
                shippingMethod: number;
                logisticsId?: number;
                trackingNo?: string;
                billRemark?: string;
            }>
                title={title}
                open
                initialValues={{
                    shippingMethod: record.shippingMethod ?? 1,
                    logisticsId: record.logisticsId || undefined,
                    trackingNo: record.trackingNo || '',
                    billRemark: record.adminNote || '',
                }}
                modalProps={modalProps}
                onFinish={async (values) => {
                    await deliverOrder({
                        id: record.orderId!,
                        shippingMethod: values.shippingMethod,
                        logisticsId: values.logisticsId,
                        trackingNo: values.trackingNo,
                        billRemark: values.billRemark,
                    });
                    onSuccess('发货成功');
                    return true;
                }}
            >
                <ProFormSelect name="shippingMethod" label="发货方式" options={SHIPPING_METHOD_OPTIONS}
                               rules={[{required: true, message: '请选择发货方式'}]}/>
                <ProFormSelect name="logisticsId" label="物流公司" options={logisticsOptions} showSearch allowClear
                               placeholder="选择物流公司（物流发货时填写）"/>
                <ProFormText name="trackingNo" label="物流单号" placeholder="物流发货时填写"/>
                <ProFormTextArea name="billRemark" label="商家备注" fieldProps={{rows: 2}}
                                 placeholder="填写后将写入订单商家备注"/>
            </ModalForm>
        );
    }

    if (type === 'money') {
        return (
            <ModalForm<{ shippingFee?: number; invoiceFee?: number; serviceFee?: number; discountAmount?: number }>
                title={title}
                open
                initialValues={{
                    shippingFee: Number(record.shippingFee ?? 0),
                    invoiceFee: Number(record.invoiceFee ?? 0),
                    serviceFee: Number(record.serviceFee ?? 0),
                    discountAmount: Number(record.discountAmount ?? 0),
                }}
                modalProps={modalProps}
                onFinish={async (values) => {
                    await modifyOrderMoney({id: record.orderId!, ...values});
                    onSuccess('订单金额已更新');
                    return true;
                }}
            >
                <ProFormDigit name="shippingFee" label="运费" min={0} fieldProps={{precision: 2}}/>
                <ProFormDigit name="invoiceFee" label="发票费" min={0} fieldProps={{precision: 2}}/>
                <ProFormDigit name="serviceFee" label="服务费" min={0} fieldProps={{precision: 2}}/>
                <ProFormDigit name="discountAmount" label="优惠金额" min={0} fieldProps={{precision: 2}}
                              tooltip="在商品总额基础上扣减的优惠金额"/>
            </ModalForm>
        );
    }

    if (type === 'consignee') {
        return (
            <ModalForm<{ consignee: string; mobile: string; address: string }>
                title={title}
                open
                initialValues={{
                    consignee: record.consignee || '',
                    mobile: record.mobile || '',
                    address: record.address || '',
                }}
                modalProps={modalProps}
                onFinish={async (values) => {
                    await modifyOrderConsignee(record.orderId!, values.consignee, values.mobile, values.address);
                    onSuccess('收货人信息已修改');
                    return true;
                }}
            >
                <ProFormText name="consignee" label="收货人" rules={[{required: true, message: '请输入收货人'}]}/>
                <ProFormText name="mobile" label="联系电话" rules={[{required: true, message: '请输入联系电话'}]}/>
                <ProFormTextArea name="address" label="收货地址" fieldProps={{rows: 2}}
                                 rules={[{required: true, message: '请输入收货地址'}]}/>
            </ModalForm>
        );
    }

    if (type === 'shipping') {
        return (
            <ModalForm<{ logisticsId?: number; trackingNo?: string }>
                title={title}
                open
                initialValues={{logisticsId: record.logisticsId || undefined, trackingNo: record.trackingNo || ''}}
                modalProps={modalProps}
                onFinish={async (values) => {
                    await modifyOrderShipping(record.orderId!, values.logisticsId, values.trackingNo);
                    onSuccess('配送信息已修改');
                    return true;
                }}
            >
                <ProFormSelect name="logisticsId" label="物流公司" options={logisticsOptions} showSearch allowClear/>
                <ProFormText name="trackingNo" label="物流单号"/>
            </ModalForm>
        );
    }

    if (type === 'note') {
        return (
            <ModalForm<{ adminNote: string }>
                title={title}
                open
                initialValues={{adminNote: record.adminNote || ''}}
                modalProps={modalProps}
                onFinish={async (values) => {
                    await setOrderAdminNote(record.orderId!, values.adminNote);
                    onSuccess('商家备注已保存');
                    return true;
                }}
            >
                <ProFormTextArea name="adminNote" label="商家备注" fieldProps={{rows: 4, showCount: true}}
                                 placeholder="仅后台可见，用于记录订单特殊说明"/>
            </ModalForm>
        );
    }

    return (
        <ModalForm<{ description: string }>
            title={title}
            open
            initialValues={{description: ''}}
            modalProps={modalProps}
            onFinish={async (values) => {
                if (!values.description.trim()) {
                    message.warning('请输入日志内容');
                    return false;
                }
                await addOrderLog(record.orderId!, values.description.trim());
                onSuccess('日志已添加');
                return true;
            }}
        >
            <ProFormTextArea name="description" label="日志内容" fieldProps={{rows: 3, showCount: true}}
                             rules={[{required: true, message: '请输入日志内容'}]}/>
        </ModalForm>
    );
}
