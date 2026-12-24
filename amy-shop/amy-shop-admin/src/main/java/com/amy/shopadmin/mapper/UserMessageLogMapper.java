package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.UserMessageLog;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 站内信模板数据层 */
@Mapper
public interface UserMessageLogMapper extends BaseMapper<UserMessageLog> {
}
