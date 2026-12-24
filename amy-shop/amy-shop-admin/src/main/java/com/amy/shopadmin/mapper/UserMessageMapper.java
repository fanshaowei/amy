package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.UserMessage;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 会员站内信数据层 */
@Mapper
public interface UserMessageMapper extends BaseMapper<UserMessage> {
}
