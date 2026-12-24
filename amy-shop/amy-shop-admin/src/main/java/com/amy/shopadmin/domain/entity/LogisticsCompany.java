package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** LogisticsCompany（amy_shop.logistics_company） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("logistics_company")
public class LogisticsCompany extends ShopBaseEntity {

    /** 自增id号 */
    @TableId(type = IdType.AUTO)
    private Integer logisticsId;

    /** 配送方式的快递公司代号 */
    private String logisticsCode;

    /** 配送方式名称 */
    private String logisticsName;

    /** 配送方式描述 */
    private String logisticsDesc;

    /** 排序 */
    private Integer sortOrder;

    /** 是否展示 */
    private Integer isShow;

    /** 店铺ID */
    private Integer shopId;

    /** 客户编码 */
    private String customerName;

    /** 密码 */
    private String customerPwd;

    /** 月结号 */
    private String monthCode;

    /** 网点编码 */
    private String sendSite;

    /** 网点名称 */
    private String sendStaff;

    /** 快递业务类型 */
    private String expType;

    /** 无服务调用物流编号 */
    private String apiLogisticsCode;
}
