package com.amy.shopadmin.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 售后申请请求（对齐 Tigshop Aftersales.create）
 *
 * @author amy
 */
@Data
public class AftersaleApplyDTO {
    /** 订单id */
    private Integer orderId;
    /** 申请类型：1退货退款 2换货 3维修 4其它 5仅退款 */
    private Integer aftersaleType = 1;
    /** 售后原因 */
    private String aftersaleReason = "";
    /** 描述 */
    private String description = "";
    /** 退款金额 */
    private BigDecimal refundAmount = BigDecimal.ZERO;
    /** 凭证图片 */
    private List<String> pics;
    /** 申请的商品项 [{order_item_id, number}] */
    private List<Map<String, Object>> items;
}
