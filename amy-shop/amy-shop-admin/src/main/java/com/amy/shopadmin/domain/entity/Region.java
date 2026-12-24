package com.amy.shopadmin.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** Region（amy_shop.region 全国省市区四级地区表） */
@Data
@TableName("region")
public class Region {

    /** 地区ID */
    @TableId(value = "region_id", type = IdType.INPUT)
    private Integer regionId;

    /** 层级：1国家 2省 3市 4区县 */
    private Integer level;

    /** 地区名称 */
    private String regionName;

    /** 父级地区ID */
    private Integer parentId;

    /** 是否热门 */
    private Integer isHot;

    /** 首字母/拼音 */
    private String firstWord;
}
