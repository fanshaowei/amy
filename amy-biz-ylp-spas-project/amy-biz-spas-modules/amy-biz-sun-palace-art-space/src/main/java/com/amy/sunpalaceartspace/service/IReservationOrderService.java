package com.amy.sunpalaceartspace.service;

import com.amy.sunpalaceartspace.domain.criteria.ReservationOrderStatisticCriteria;
import com.amy.sunpalaceartspace.domain.criteria.ReservationOrderStockScope;
import com.amy.sunpalaceartspace.domain.entity.ReservationOrder;
import com.amy.sunpalaceartspace.domain.entity.ReservationUser;
import com.amy.sunpalaceartspace.domain.req.ReservationOrderManualReq;
import com.amy.sunpalaceartspace.domain.req.ReservationOrderReq;
import com.amy.sunpalaceartspace.domain.resp.OrderVerifyCodeResp;
import com.amy.sunpalaceartspace.domain.vo.ReservationOrderStatisticByProjectVO;
import com.amy.sunpalaceartspace.domain.vo.ReservationOrderStatisticByTimeVO;
import com.amy.sunpalaceartspace.domain.vo.ReservationOrderStatisticVO;
import com.amy.sunpalaceartspace.domain.vo.ReservationOrderVO;
import com.amy.sunpalaceartspace.enums.IdType;
import com.amy.sunpalaceartspace.enums.ReservationOrderStatus;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.IService;

import java.util.Date;
import java.util.List;

/**
 * 预约订单 服务层
 *
 * @author fantasyfan
 * @date 2026-09-13
 */
public interface IReservationOrderService extends IService<ReservationOrder> {

    /**
     * 查询预约订单列表（分页）
     *
     * @param page            分页参数
     * @param req 查询条件
     * @return 分页结果
     */
    IPage<ReservationOrderVO> selectReservationOrderList(Page<ReservationOrderVO> page, ReservationOrderReq req);

    /**
     * 预约总人数（预约人本人 + 随行），口径与顶部状态统计卡一致
     *
     * @return 人数
     */
    Long selectReservationUserCount();

    /**
     * 查询预约订单导出列表
     *
     * @param req 查询条件
     * @return 视图列表
     */
    List<ReservationOrderVO> selectReservationOrderExportList(ReservationOrderReq req);

    /**
     * 根据ID查询预约订单详情
     *
     * @param reservationOrderId 预约订单ID
     * @return 视图对象
     */
    ReservationOrderVO selectReservationOrderById(Long reservationOrderId);

    /**
     * 根据订单号查询预约详情
     * @param orderNum
     * @return
     */
    ReservationOrder selectReservationOrderByNum(String orderNum);

    /**
     * 根据订单号查询预约详情（VO，含关联项目名称）
     *
     * @param orderNum 预约单号
     * @return 预约订单视图对象；未命中返回 null
     */
    ReservationOrderVO selectReservationOrderVoByNum(String orderNum);

    /**
     *
     * @param userId
     * @param idNum
     * @param statuses
     * @param since
     * @return
     */
    long countUserOrders(Long userId, String idNum, List<Integer> statuses, Date since);

    /**
     * 新增预约订单
     *
     * @param req 预约订单入参对象
     * @return 是否成功
     */
    ReservationOrder saveReservationOrder(ReservationOrderReq req);

    /**
     * 修改预约订单
     *
     * @param req 预约订单入参对象
     * @return 是否成功
     */
    boolean updateReservationOrder(ReservationOrderReq req);

    /**
     * 批量删除预约订单（软删除）
     *
     * @param reservationOrderIds 预约订单ID集合
     * @return 是否成功
     */
    boolean removeReservationOrderByIds(Long[] reservationOrderIds);

    /**
     * 按时间段统计预约订单数（按 reservationTime 的日期分组）
     *
     * @param req 查询条件：projectId（可选）、reservationTimeStart、reservationTimeEnd
     * @return 各时间段（天）的预约订单数，按时间升序
     */
    List<ReservationOrderStatisticVO> selectReservationOrderStatisticByDate(ReservationOrderStatisticCriteria req);

    /**
     * 按日期+时间段统计预约订单数（按 reservationTime 的日期与时段分组）
     *
     * @param criteria 查询条件：projectId（可选）、reservationTimeStart、reservationTimeEnd
     * @return 各日期+时间段的预约订单数（含日期、时间、数量），按日期、时间升序
     */
    List<ReservationOrderStatisticByTimeVO> selectReservationOrderStatisticByTime(ReservationOrderStatisticCriteria criteria);

    /**
     * 按项目分组统计预约订单总数（按日期时间范围）
     *
     * @param criteria 查询条件：projectId（可选）、reservationTimeStart、reservationTimeEnd
     * @return 各项目的预约订单总数，按项目ID升序
     */
    List<ReservationOrderStatisticByProjectVO> selectReservationOrderStatisticByProject(ReservationOrderStatisticCriteria criteria);

    /**
     * 按「生效库存放号日期」查询预约订单（小程序预约动态看板）。
     *
     * <p>scopes 由 {@code MinaAppService} 从 status=1 的库存行的 reservation_time 推导，
     * 每项是一个「项目 + 自然日的左闭右开区间」；只返回同项目、同日期的订单。
     * 传空集合直接返回空列表（避免 Mapper 的 &lt;foreach&gt; 拼出非法 SQL）。</p>
     *
     * @param scopes 放号日期范围，非空
     * @return 订单列表，按预约时间、项目ID升序
     */
    List<ReservationOrderVO> selectReservationOrdersByStockScopes(List<ReservationOrderStockScope> scopes);

    /**
     * 后台手动添加预约订单的入参校验。
     *
     * <p>校验姓名/电话/证件类型/证件号/预约时间，并把证件类型解析成枚举返回，
     * 由调用方把中文名写回请求对象，保证与小程序端入库口径一致。</p>
     *
     * @return 规范化后的证件类型（非 null）
     */
    IdType verifyManualGenerateOrderReq(ReservationOrderManualReq req);

    boolean updateReservationOrderStatus(Long orderId, ReservationOrderStatus status, String statusMsg);

    /**
     * 把「预约中」的订单收敛为「预约失败」——条件更新，只有当前状态仍是「预约中」才会被改。
     *
     * <p>用于重试通道（MQ 重投 + 定时补单）全部耗尽后的终态收敛。必须用条件更新：
     * 若订单已被另一个执行者改成「待核销」，这里不能把它覆盖成失败。</p>
     *
     * @param reservationOrderId 订单ID
     * @param statusMsg          失败原因（写回 status_msg）
     * @return true=本次确实改成了失败；false=订单已不是「预约中」，未改动
     */
    boolean markFailedIfOrdering(Long reservationOrderId, String statusMsg);

    boolean verifyReservationOrder(Long reservationOrderId, ReservationUser user);

    /**
     * 后台取消预约订单（仅「待核销」状态可取消）。
     *
     * <p>与小程序端取消口径保持一致：只变更订单状态并记录取消时间，
     * 不回补时段库存（取消释放的名额不参与当天重新放号）。</p>
     *
     * @param reservationOrderId 预约订单ID
     * @return 是否取消成功
     */
    boolean cancelReservationOrder(Long reservationOrderId);

    /**
     * 手动生成订单
     * @param req
     * @return
     */
    ReservationOrder manualGenerateOrder(ReservationOrderManualReq req);

    /**
     * 把「预约时段已结束」的「待核销」订单批量置为「已过期」，由定时任务每 30 分钟触发。
     *
     * <p>判定口径（按项目时段时长逐项目计算）：订单只存时段起点，
     * 「起点 + 时段时长（reservation_interval_second）≤ 当前时刻」即视为该时段已结束、无法再核销。
     * 例：11:00 触发、时长 30 分钟 → 10:30 这一档（10:30–11:00）及其之前的所有待核销订单都过期，
     * 而 11:00 这一档（11:00–11:30）保留。</p>
     *
     * <p>幂等：只更新 reservation_status='0' 的行，重复执行 / 与核销并发都不会覆盖已核销订单。</p>
     */
    void batchUpdateUnVerifyOrderToExpire();

    /**
     * 生成一枚新核销码并写入 Redis（覆盖旧值、重置有效期），不做复用。
     *
     * <p>只在 {@link #refreshReservationVerifyCode(String)} 内部使用。⚠️ 不要在列表 / 详情等
     * 只读查询里调用：查询会换发新码，把小程序端用户正在展示的二维码顶掉。</p>
     */
    String generateReservationVerifyCode(String reservationNum);

    /**
     * 管理后台「获取核销码」用：强制换发一枚新核销码并重置 Redis 有效期，
     * 供二维码弹窗每次打开 / 倒计时归零时调用。
     * <p>核销码与「本次这枚码」的有效时长同一次返回，前端倒计时直接对齐后端 TTL，
     * 列表接口不返回任何核销码字段。</p>
     * <p>小程序预约订单与后台手动添加订单统一处理：都换发一次性码、都参与倒计时
     * （手动订单核销端不校验 Redis 码，仅影响展示，核销行为不变）。</p>
     * <p>注意与 {@link #generateReservationVerifyCode(String)} 区分：调用方应使用本方法。</p>
     */
    OrderVerifyCodeResp refreshReservationVerifyCode(String reservationNum);
}
