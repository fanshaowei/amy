package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.UserBalanceLog;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 余额日志数据层 */
@Mapper
public interface UserBalanceLogMapper extends BaseMapper<UserBalanceLog> {
}
