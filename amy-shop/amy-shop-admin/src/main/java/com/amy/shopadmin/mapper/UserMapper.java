package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.User;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 会员数据层 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
}
