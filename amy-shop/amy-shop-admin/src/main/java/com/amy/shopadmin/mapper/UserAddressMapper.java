package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.UserAddress;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 收货地址数据层：单表CRUD由MyBatis-Plus BaseMapper提供 */
@Mapper
public interface UserAddressMapper extends BaseMapper<UserAddress> {
}
