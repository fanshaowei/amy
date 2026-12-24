package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.Decorate;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 装修页面数据层：单表 CRUD 由 MyBatis-Plus BaseMapper 提供 */
@Mapper
public interface DecorateMapper extends BaseMapper<Decorate> {
}
