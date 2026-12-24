package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** UserInvoice（amy_shop.user_invoice） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_invoice")
public class UserInvoice extends ShopBaseEntity {

    /** 会员发票信息id */
    @TableId(type = IdType.AUTO)
    private Integer invoiceId;

    /** 会员id */
    private Integer userId;

    /** 专用发票审核状态：0：未申请专用发票，1：审核通过，2：已申请，待审核，3：审核未通过 */
    private Integer status;

    /** 审核失败时的回复内容 */
    private String applyReply;

    /** 添加时间 */
    private Integer addTime;

    /** 抬头：1：个人，2企业 */
    private Integer titleType;

    /** 单位名称 */
    private String companyName;

    /** 纳税人识别号 */
    private String companyCode;

    /** 单位地址 */
    private String companyAddress;

    /** 单位电话 */
    private String companyPhone;

    /** 开户银行 */
    private String companyBank;

    /** 开户账号 */
    private String companyAccount;

    /** 手机号 */
    private String mobile;

    /** 邮箱 */
    private String email;

    /** 发票内容，统一为商品明细 */
    private String invoiceContent;
}
