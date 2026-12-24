package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** 订单发票 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("order_invoice")
public class OrderInvoice extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer id;
    private Integer userId;
    private Integer orderId;
    private Integer invoiceType;
    private Integer status;
    private String applyReply;
    private Integer titleType;
    private String companyCode;
    private String companyName;
    private String companyAddress;
    private String companyPhone;
    private String companyBank;
    private String companyAccount;
    private String invoiceContent;
    private String invoiceNo;
    private BigDecimal amount;
    private String mobile;
    private String email;
    private Integer addTime;
    private String invoiceAttachment;
    private Integer invoicingTime;
}
