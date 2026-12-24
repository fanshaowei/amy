package com.amy.shopadmin.service;

import java.util.Map;

/**
 * 会员端订单支付服务：对齐 Tigshop PHP api/order/Pay.php + PaymentService + PayLogService + WechatPayService。
 */
public interface IOrderPayService {

    /** 支付页信息：{order, paymentList, offlinePaymentList} */
    Map<String, Object> payInfo(Integer userId, Integer orderId, String clientType);

    /** 支付状态：1 已支付/0 未支付（id 或 paylogId 二选一） */
    Integer checkStatus(Integer orderId, Integer paylogId);

    /** 已支付流水（单条，无则 null） */
    Map<String, Object> payLog(Integer orderId);

    /** 发起支付：写 paylog + 调渠道下单，返回 {orderId, orderSn, orderAmount, payInfo} */
    Map<String, Object> createPay(Integer userId, Integer orderId, String type, String code,
                                  String clientType, String clientIp, String baseUrl);

    /** 微信支付回调处理，返回微信要求的 JSON 字符串 */
    String wechatNotify(String body);
}
