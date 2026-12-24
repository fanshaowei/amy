package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.UserRankLog;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 会员等级变更日志数据层 */
@Mapper
public interface UserRankLogMapper extends BaseMapper<UserRankLog> {
}
