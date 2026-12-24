package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 商品询价 tigshop.price_inquiry */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("price_inquiry")
public class PriceInquiry extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer id;
    private String mobile;
    private String content;
    private Integer productId;
    /** 回复备注 */
    private String remark;
    /** 0未回复 1已回复 */
    private Integer status;
    private Integer shopId;
    private Integer createTime;
}
