package com.amy.shopadmin.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * 结算/下单请求参数（对齐 Tigshop Check.submit / index / update / updateCoupon 的 request()->only 字段）
 *
 * @author amy
 */
@Data
public class CheckoutDTO {
    /** 收货地址id */
    private Integer addressId;
    /**
     * 各店铺配送方式 [{shopId: {typeId, shopId, typeName}}]（新版 uniapp）
     * 兼容旧格式 {shopId: shippingTypeId}
     */
    private Map<String, Object> shippingType;
    /** 支付类型：1在线支付 2货到付款 3线下支付 */
    private Integer payTypeId = 1;
    /** 使用积分数量 */
    private Integer usePoint = 0;
    /** 使用余额 */
    private BigDecimal useBalance = BigDecimal.ZERO;
    /** 使用的优惠券id（coupon_id 列表） */
    private List<Integer> useCouponIds;
    /** 已选择的用户优惠券id（user_coupon.id 列表） */
    private List<Integer> selectUserCouponIds;
    /** 是否使用默认最优优惠券（updateCoupon 顶部 use_default_coupon_ids/d == 1） */
    private Integer useDefaultCouponIds;
    /** 附加属性变更 {cartId, extraAttrIds: "id1,id2"} */
    private Map<String, Object> productExtra;
    /** 买家备注 */
    private String buyerNote = "";
    /** 发票信息 */
    private Map<String, Object> invoiceData;
    /** 订单流程类型：1普通 2拼团 3积分兑换 */
    private Integer flowType = 1;
    /** 支付方式编码：wechat/alipay/offline 等 */
    private String payCode;
    /** 下单来源设备（由 Controller 从 X-Client-Type 请求头写入，对齐 PHP Util::getClientType） */
    @JsonIgnore
    private String orderSource;
}
