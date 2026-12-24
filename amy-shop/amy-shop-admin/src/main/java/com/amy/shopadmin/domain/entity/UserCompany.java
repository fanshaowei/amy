package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 会员企业认证 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_company")
public class UserCompany extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer id;
    private Integer userId;
    /** 类型 */
    private Integer type;
    /** 联系人 */
    private String contactName;
    /** 联系电话 */
    private String contactMobile;
    /** 企业名称 */
    private String companyName;
    /** 认证资料[JSON] */
    private String companyData;
    /** 状态1待审2通过3拒绝 */
    private Integer status;
    /** 审核备注 */
    private String auditRemark;
    /** 审核时间 */
    private Integer auditTime;
    /** 申请时间 */
    private Integer addTime;
}
