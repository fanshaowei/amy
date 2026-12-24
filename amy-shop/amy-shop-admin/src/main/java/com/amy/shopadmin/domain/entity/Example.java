package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableField;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 示例对象 tigshop.example（演示参考表）
 *
 * <p>作为双模式数据访问的标准样板：
 * <ul>
 *     <li>简单 CRUD（getById/save/updateById/removeByIds）→ MyBatis-Plus BaseMapper</li>
 *     <li>复杂列表查询（模糊搜索 + 条件过滤 + 排序 + 分页）→ MyBatis XML</li>
 * </ul>
 * 字段严格对应 Tigshop 原表，保持 DB 兼容。
 *
 * @author amy
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("example")
public class Example extends ShopBaseEntity {

    private static final long serialVersionUID = 1L;

    /** 自增id号 */
    @TableId(type = IdType.AUTO)
    private Long exampleId;

    /** 名称 */
    private String exampleName;

    /** 图片 */
    private String examplePic;

    /** 描述 */
    private String exampleDesc;

    /** 排序 */
    @TableField("sort_order")
    private Integer sortOrder;

    /** 是否显示 */
    @TableField("is_show")
    private Integer isShow;

    /** 状态 */
    private Integer status;
}
