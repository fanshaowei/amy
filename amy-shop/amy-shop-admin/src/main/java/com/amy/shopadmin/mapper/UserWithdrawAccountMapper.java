package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.UserWithdrawAccount;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 会员提现账号数据层 */
@Mapper
public interface UserWithdrawAccountMapper extends BaseMapper<UserWithdrawAccount> {
}
