package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.ShopConfig;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 系统配置项数据层：单表 CRUD 由 MyBatis-Plus BaseMapper 提供 */
@Mapper
public interface ShopConfigMapper extends BaseMapper<ShopConfig> {
}
