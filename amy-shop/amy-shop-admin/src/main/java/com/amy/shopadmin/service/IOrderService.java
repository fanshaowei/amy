package com.amy.shopadmin.service;

import com.amy.shopadmin.domain.dto.AftersaleApplyDTO;
import com.amy.shopadmin.domain.dto.CheckoutDTO;
import com.amy.shopadmin.domain.dto.OrderExportQueryDTO;
import com.amy.shopadmin.domain.entity.*;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.IService;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.io.IOException;

/**
 * 订单核心服务：下单、支付状态流转、履约（发货/收货/取消/改价/拆单）、售后。
 * 前台uniapp与后台管理共用同一套订单状态机。
 *
 * @author amy
 */
public interface IOrderService extends IService<Order> {

    // ============ 查询 ============
    IPage<Order> adminList(Page<Order> page, String keyword, Integer userId, Integer orderStatus,
                           Integer payStatus, Integer shippingStatus, String mobile, String address,
                           String email, String payCode, Integer logisticsId, Integer mark,
                           Integer shopId, Integer vendorId, Integer addStartTime, Integer addEndTime,
                           Integer isDel, String sortField, String sortOrder);

    /** 批量设置订单标记（ids 逗号分隔，mark 0 表示清除） */
    boolean setMark(String ids, Integer mark);

    IPage<Order> userList(Page<Order> page, Integer userId, Integer orderStatus, Integer payStatus,
                          Integer shippingStatus, String keyword, String sortField, String sortOrder);

    /** 会员端订单列表（支持 commentStatus：0=待评价[已完成且未评价]，其它值按 comment_status 过滤） */
    IPage<Order> userList(Page<Order> page, Integer userId, Integer orderStatus, Integer payStatus,
                          Integer shippingStatus, Integer commentStatus, String keyword,
                          String sortField, String sortOrder);

    /** 订单详情（主表 + 订单项 + 金额明细 + 日志） */
    Map<String, Object> detail(Integer orderId, Integer userId);

    /** 会员中心各状态订单数量 */
    Map<String, Integer> userOrderNum(Integer userId);

    /** 订单日志 */
    List<OrderLog> logs(Integer orderId);

    // ============ 下单 ============
    /** 结算页数据（购物车选中项 + 金额汇总 + 地址 + 支付方式） */
    Map<String, Object> checkout(Integer userId, CheckoutDTO dto);

    /** 重新计算选中购物车金额（改配送/优惠券/积分时调用） */
    Map<String, Object> recalcAmount(Integer userId, CheckoutDTO dto);

    /** 可用支付方式（无需登录） */
    List<Map<String, Object>> checkoutGuestPaymentTypes();

    /** 店铺配送方式（无需登录） */
    List<Map<String, Object>> checkoutGuestShippingTypes();

    /** 会员上次发票信息 */
    Map<String, Object> lastInvoice(Integer userId);

    /** 提交订单：写订单+订单项+金额明细，扣库存/销量，清购物车，返回订单id与应付金额 */
    Map<String, Object> submit(Integer userId, CheckoutDTO dto);

    // ============ 支付 ============
    /** 创建支付单：生成paylog并返回支付参数 */
    Map<String, Object> createPay(Integer userId, Integer orderId, String payCode);

    /** 支付回调：更新paylog+订单为已支付（幂等） */
    boolean payNotify(String paySn, String transactionId, String payCode, String notifyData);

    /** 支付页信息 / 支付状态 */
    Map<String, Object> payInfo(Integer userId, Integer orderId);
    Integer payStatus(Integer orderId);
    List<Paylog> payLogs(Integer orderId);

    /** 线下/货到付款置为已支付（后台 setPaid） */
    boolean setPaid(Integer orderId);

    // ============ 履约 ============
    /** 发货：写 logistics/tracking_no，改待发货→已发货 */
    boolean deliver(Integer orderId, Integer shippingMethod, Integer logisticsId, String trackingNo, String adminNote);

    /** 确认收货：已发货→已完成 */
    boolean confirmReceipt(Integer orderId, Integer userId);

    /** 取消订单（校验状态 + 回退库存） */
    boolean cancelOrder(Integer orderId, Integer userId);

    /** 再次购买：把订单商品重新加入购物车（返回 count 成功数量、warnings 未能加入的商品提示） */
    Map<String, Object> buyAgain(Integer orderId, Integer userId);

    /** 软删除 */
    boolean delOrder(Integer orderId, Integer userId);

    /** 改金额：重算 total/unpaid */
    boolean modifyMoney(Integer orderId, BigDecimal shippingFee, BigDecimal invoiceFee,
                        BigDecimal serviceFee, BigDecimal discountAmount);

    /** 改收货人 */
    boolean modifyConsignee(Integer orderId, String consignee, String mobile, String address);

    /** 改配送信息 */
    boolean modifyShipping(Integer orderId, Integer logisticsId, String trackingNo);

    /** 设置已确认 */
    boolean setConfirm(Integer orderId);

    /** 设置商家备注 */
    boolean setAdminNote(Integer orderId, String adminNote);

    /** 按店铺拆单：一单拆多子单 */
    boolean splitStoreOrder(Integer orderId);

    /** 写订单日志 */
    void addLog(Integer orderId, String orderSn, String description, Integer adminId, Integer userId, Integer shopId);

    // ============ 订单导出 ============
    /** 订单导出可选栏目（key 为 camelCase，value 为中文标题，对齐 OrderService::getExportItemList） */
    Map<String, String> getExportItemList();

    /** 当前管理员已保存的导出栏目（按保存顺序，仅保留有效栏目） */
    Map<String, String> getExportItemInfo(String username);

    /** 保存当前管理员的导出栏目（入参 camelCase/snake_case 均可） */
    boolean saveExportItem(String username, List<String> exportItems);

    /** 按筛选条件导出订单 Excel（xlsx 字节） */
    byte[] orderExport(OrderExportQueryDTO query) throws IOException;

    // ============ 售后 ============
    /** 会员申请售后 */
    boolean applyAftersale(Integer userId, AftersaleApplyDTO dto);

    Map<String, Object> aftersaleDetail(Integer aftersaleId, Integer userId);
    IPage<Aftersales> aftersaleList(Page<Aftersales> page, Integer userId, Integer status, Integer shopId);

    /** 后台售后列表：订单号/申请类型筛选 + 排序，并 enrich 订单号、申请人、商品项 */
    IPage<Aftersales> aftersaleList(Page<Aftersales> page, Integer userId, Integer status, Integer shopId,
                                    Integer aftersaleType, String keyword, String sortField, String sortOrder);

    /** 后台同意/拒绝售后 */
    boolean auditAftersale(Integer aftersaleId, Integer status, String reply, BigDecimal refundAmount, String returnAddress);

    /**  confirm收货（退货场景）/ 完结 / 反馈记录 */
    boolean receiveAftersale(Integer aftersaleId);
    boolean completeAftersale(Integer aftersaleId, Integer adminId);
    boolean aftersaleRecord(Integer aftersaleId, String logInfo, String adminName, BigDecimal refundMoney, Integer refundType, String refundDesc);
    boolean cancelAftersale(Integer aftersaleId, Integer userId);
}
