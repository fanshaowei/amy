package com.amy.shopadmin.domain.base;

import com.baomidou.mybatisplus.annotation.TableField;
import lombok.Data;

import java.io.Serializable;
import java.util.Map;

/**
 * 商城实体公共基类
 *
 * <p>与若依 {@code BaseEntity} 的区别：Tigshop 的表普遍<b>没有</b> create_by/create_time/
 * del_flag 等审计列，因此这里<b>不</b>继承若依 BaseEntity，避免 MyBatis-Plus 映射到不存在的列。
 * 仅保留 MyBatis XML 条件查询与 {@code @DataScope} 数据权限切面所需的 {@code params} 透传字段。
 *
 * <p>若后续某张表确实带审计列（如平台自建表），可单独继承若依 BaseEntity。
 *
 * @author amy
 */
@Data
public abstract class ShopBaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 数据权限/时间范围等动态参数，由 {@code @DataScope} 切面或前端查询条件注入，不落库 */
    @TableField(exist = false)
    private Map<String, Object> params;
}
