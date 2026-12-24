package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.UserPointsLog;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 会员积分日志数据层 */
@Mapper
public interface UserPointsLogMapper extends BaseMapper<UserPointsLog> {
}
