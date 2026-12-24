package com.amy.shopadmin.domain.dto;

import lombok.Data;

/**
 * 后台订单导出查询参数（对齐原版 Order::orderExport 的筛选条件）
 *
 * @author amy
 */
@Data
public class OrderExportQueryDTO {
    /** 订单号/收货人姓名/手机号 */
    private String keyword;
    private Integer userId;
    private Integer shopId;
    private Integer vendorId;
    /** 订单状态：-1全部，-2已删除，0待支付 1待发货 2已发货 3已取消 4无效 5已完成 */
    private Integer orderStatus = -1;
    /** 支付状态：-1全部 */
    private Integer payStatus = -1;
    /** 发货状态：-1全部 */
    private Integer shippingStatus = -1;
    private String address;
    private String email;
    private String mobile;
    private Integer logisticsId;
    /** 下单开始时间：支持时间戳（秒）或 YYYY-MM-DD */
    private String addStartTime;
    /** 下单结束时间：支持时间戳（秒）或 YYYY-MM-DD */
    private String addEndTime;
    private Integer page = 1;
    private Integer size = 99999;
    private String sortField = "order_id";
    private String sortOrder = "desc";
    /** 导出栏目，逗号分隔（camelCase 或 snake_case 均可） */
    private String exportItem;
}
