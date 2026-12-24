package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.OrderInvoice;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 订单发票数据层 */
@Mapper
public interface OrderInvoiceMapper extends BaseMapper<OrderInvoice> {
}
