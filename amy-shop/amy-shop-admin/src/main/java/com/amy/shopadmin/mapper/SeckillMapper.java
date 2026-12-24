package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.Seckill;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** Seckill 数据层：单表 CRUD 由 MyBatis-Plus BaseMapper 提供 */
@Mapper
public interface SeckillMapper extends BaseMapper<Seckill> {
}
