package com.amy.shopadmin.service;

import com.amy.shopadmin.domain.dto.CheckoutDTO;

import java.util.List;
import java.util.Map;

/**
 * 提交订单页结算服务：对齐 Tigshop PHP Check / OrderCheckService。
 *
 * @author amy
 */
public interface IOrderCheckService {

    /** 结算页初始化（/api/order/check/index） */
    Map<String, Object> checkout(Integer userId, CheckoutDTO dto);

    /** 更新结算数据（改地址/配送/积分/余额/附加属性后重算） */
    Map<String, Object> update(Integer userId, CheckoutDTO dto);

    /** 更新优惠券选择并重算 */
    Map<String, Object> updateCoupon(Integer userId, CheckoutDTO dto);

    /** 提交订单 */
    Map<String, Object> submit(Integer userId, CheckoutDTO dto);

    /** 可用支付方式 */
    List<Map<String, Object>> availablePaymentTypes();

    /** 是否已授权微信公众号（user_authorize authorize_type=1） */
    boolean hasWechatAuthorize(Integer userId);

    /** 各店铺可用配送方式 */
    Map<String, Object> storeShippingTypes(Integer userId, CheckoutDTO dto);

    /** 上次/默认发票信息（/api/order/check/getInvoice） */
    Object checkInvoice(Integer userId, Integer invoiceType, Integer titleType);

    // ===== 收货地址（供 /api/user/address/* 与结算页共用） =====

    /** 结算页地址列表：仅前 10 条，按 is_selected desc（对齐 UserAddressService::getAddressList） */
    List<Map<String, Object>> checkoutAddressList(Integer userId);

    /** uniapp 地址分页列表：按 is_selected desc 排序 */
    Map<String, Object> addressPage(Integer userId, Integer page, Integer size);

    Map<String, Object> addressDetail(Integer userId, Integer addressId);

    Integer createAddress(Integer userId, Map<String, Object> body);

    Integer updateAddress(Integer userId, Map<String, Object> body);

    void deleteAddress(Integer userId, Integer addressId);

    void setAddressSelected(Integer userId, Integer addressId);
}
