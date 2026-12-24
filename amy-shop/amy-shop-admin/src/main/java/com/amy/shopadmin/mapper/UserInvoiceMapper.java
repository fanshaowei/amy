package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.UserInvoice;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 发票数据层：单表CRUD由MyBatis-Plus BaseMapper提供 */
@Mapper
public interface UserInvoiceMapper extends BaseMapper<UserInvoice> {
}
