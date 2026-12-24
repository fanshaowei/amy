package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.Order;
import com.amy.shopadmin.domain.entity.OrderItem;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** 订单数据层：简单CRUD由MP提供，多条件列表/聚合详情走XML */
@Mapper
public interface OrderMapper extends BaseMapper<Order> {

    /** 后台订单分页列表（多条件过滤） */
    IPage<Order> selectAdminOrderList(Page<Order> page, @Param("keyword") String keyword,
                                      @Param("userId") Integer userId,
                                      @Param("orderStatus") Integer orderStatus,
                                      @Param("payStatus") Integer payStatus,
                                      @Param("shippingStatus") Integer shippingStatus,
                                      @Param("mobile") String mobile,
                                      @Param("address") String address,
                                      @Param("email") String email,
                                      @Param("payCode") String payCode,
                                      @Param("logisticsId") Integer logisticsId,
                                      @Param("mark") Integer mark,
                                      @Param("shopId") Integer shopId,
                                      @Param("vendorId") Integer vendorId,
                                      @Param("addStartTime") Integer addStartTime,
                                      @Param("addEndTime") Integer addEndTime,
                                      @Param("isDel") Integer isDel,
                                      @Param("sortField") String sortField,
                                      @Param("sortOrder") String sortOrder);

    /** 前台会员订单分页列表 */
    IPage<Order> selectUserOrderList(Page<Order> page, @Param("userId") Integer userId,
                                     @Param("orderStatus") Integer orderStatus,
                                     @Param("payStatus") Integer payStatus,
                                     @Param("shippingStatus") Integer shippingStatus,
                                     @Param("commentStatus") Integer commentStatus,
                                     @Param("keyword") String keyword,
                                     @Param("sortField") String sortField,
                                     @Param("sortOrder") String sortOrder);

    /** 会员各状态订单数量（待付款/待发货/待收货/待评价） */
    Map<String, Integer> countUserOrderStatus(@Param("userId") Integer userId);

    /** 订单项列表 */
    List<OrderItem> selectOrderItems(@Param("orderId") Integer orderId);

    /** 批量查订单项 */
    List<OrderItem> selectOrderItemsByOrderIds(@Param("orderIds") List<Integer> orderIds);

    /** 订单金额汇总（用于统计，返回 map） */
    Map<String, Object> sumOrderAmount(@Param("userId") Integer userId,
                                       @Param("startTime") Integer startTime,
                                       @Param("endTime") Integer endTime);
}
