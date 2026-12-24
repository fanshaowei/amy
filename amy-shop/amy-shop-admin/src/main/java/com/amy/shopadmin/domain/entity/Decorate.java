package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 装修页面 tigshop.decorate（data/draft_data 为 JSON 文本） */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("decorate")
public class Decorate extends ShopBaseEntity {
    @TableId(type = IdType.AUTO)
    private Integer decorateId;
    private String decorateTitle;
    /** 已发布页面模块 JSON */
    private String data;
    /** 草稿页面模块 JSON */
    private String draftData;
    /** 1 H5 首页，2 PC 页面 */
    private Integer decorateType;
    /** 是否首页 1/0 */
    private Integer isHome;
    private Integer shopId;
    /** 1 发布，0 未发布 */
    private Integer status;
    private Integer updateTime;
    private Integer localeId;
    private Integer parentId;
}
