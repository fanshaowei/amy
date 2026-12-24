package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.AftersalesLog;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 售后日志数据层：单表CRUD由MyBatis-Plus BaseMapper提供 */
@Mapper
public interface AftersalesLogMapper extends BaseMapper<AftersalesLog> {
}
