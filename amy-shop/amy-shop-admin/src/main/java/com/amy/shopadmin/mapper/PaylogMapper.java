package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.Paylog;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 支付日志数据层 */
@Mapper
public interface PaylogMapper extends BaseMapper<Paylog> {
}
