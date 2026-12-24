package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.UserCompany;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 会员企业认证数据层 */
@Mapper
public interface UserCompanyMapper extends BaseMapper<UserCompany> {
}
