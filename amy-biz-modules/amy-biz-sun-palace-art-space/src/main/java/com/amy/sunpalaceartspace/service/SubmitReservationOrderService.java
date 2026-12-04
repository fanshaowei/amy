package com.amy.sunpalaceartspace.service;

import com.amy.common.core.exception.ServiceException;
import com.amy.common.core.utils.DateUtils;
import com.amy.common.mq.bo.AmyMqProducerBO;
import com.amy.common.mq.service.AmyMqProducer;
import com.amy.sunpalaceartspace.domain.bo.ReservationOrderMqSendBO;
import com.amy.sunpalaceartspace.domain.entity.Projects;
import com.amy.sunpalaceartspace.domain.entity.ReservationMessage;
import com.amy.sunpalaceartspace.domain.entity.ReservationOrder;
import com.amy.sunpalaceartspace.domain.entity.ReservationUser;
import com.amy.sunpalaceartspace.domain.req.FollowerReq;
import com.amy.sunpalaceartspace.domain.req.ReservationOrderReq;
import com.amy.sunpalaceartspace.domain.req.mina.SubmitReservationReq;
import com.amy.sunpalaceartspace.enums.ReservationMessageStatus;
import com.amy.sunpalaceartspace.enums.ReservationOrderStatus;
import com.amy.sunpalaceartspace.utils.PhoneVerifyUtil;
import com.amy.sunpalaceartspace.utils.ReservationUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import org.apache.rocketmq.client.producer.SendStatus;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static com.amy.sunpalaceartspace.constant.SpasConstant.*;
import static org.apache.rocketmq.client.producer.SendStatus.SEND_OK;

/**
 * @ClassName SubmitReservationOrderService
 * @Description 预约下单服务
 * @Author fantasyfan
 * @Date 2026-10-13 02:13
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SubmitReservationOrderService {
    private final ReservationUtil reservationUtil;
    private final IReservationUserService reservationUserService;
    private final IProjectsService projectsService;
    private final ObjectMapper objectMapper;
    private final IReservationMessageService reservationMessageService;
    private final AmyMqProducer<AmyMqProducerBO> amyMqProducer;
    private final IReservationOrderService reservationOrderService;
    private final IReservationStockService reservationStockService;
    private final DefaultRedisScript<Long> reserveScript;
    private final StringRedisTemplate stringRedisTemplate;
    private final MinaAppLoginService minaAppLoginService;
    private final IProjectReservationConfigService projectReservationConfigService;

    @Transactional
    public ReservationOrder submitReservationOrder(String token, SubmitReservationReq req) {
        ReservationUser user = minaAppLoginService.getUserByToken(token);
        log.info("user:{} submit reservation order request", user.getReservationUserId());

        // 预约前校验
        reservationPreCheck(req, user);

        // 预约单号只生成一次，贯穿 Lua 抢号、消息、Redis 一人一次标记，保证全链路一致
        String reservationNum = reservationUtil.generateReservationNum(req.getReservationTime());
        log.info("generate order number:{} for user:{}", reservationNum, user.getReservationUserId());

        ReservationOrderReq reservationOrderReq = new ReservationOrderReq();
        BeanUtils.copyProperties(req, reservationOrderReq);
        reservationOrderReq.setReservationUserId(user.getReservationUserId());
        reservationOrderReq.setReservationNum(reservationNum);
        reservationOrderReq.setReservationStatus(ReservationOrderStatus.ORDERING.getStatus());
        ReservationOrder savedReservationOrder = reservationOrderService.saveReservationOrder(reservationOrderReq);

        // 削峰，将预订逻辑交由消费者
        sendReservationOrderMq(savedReservationOrder, user, reservationNum);

        return savedReservationOrder;
    }

    private void reservationPreCheck(SubmitReservationReq req, ReservationUser user) {
        // 检查库存
        String reservationTimeStr = DateUtils.parseDateToStr(DateUtils.YYYYMMDDHHMM, req.getReservationTime());
        String stockKey = String.format(RESERVATION_STOCK_KEY_PREFIX, req.getProjectId(), reservationTimeStr);
        String stockValue = stringRedisTemplate.opsForValue().get(stockKey);
        if (stockValue == null || "0".equals(stockValue)) {
            throw new ServiceException("该时段预约已满，请选择其它时间");
        }

        // 校验手机号码
        boolean contact = PhoneVerifyUtil.isContact(req.getPhone());
        if(!contact) {
            throw new ServiceException("联系电话格式不正确");
        }

        // 验证预约会员是否存在
        boolean userExists = reservationUserService.checkUserExistById(user.getReservationUserId());
        if(!userExists) {
            throw new ServiceException("预约会员不存在，请先注册");
        }

        // 验证项目是否存在
        Projects project = projectsService.selectProjectById(req.getProjectId());
        if(project == null) {
            throw new ServiceException("预约项目不存在，无法进行预约");
        }

        // 项目是否在该日期该时段开放预约（配置了「不可预约」的时段直接拒绝）
        Date reservationTime = req.getReservationTime();
        if (!projectReservationConfigService.isTimeSlotOpen(project.getProjectId(), reservationTime)) {
            throw new ServiceException("该日期该时段已设置为不可预约，请选择其它时间");
        }

        // 超过当天时间的中午11点半，不能预约当天的号
        Date cutOffTime = DateUtils.parseDate(String.format("%s %s", DateUtils.getDate(), project.getReservationEndTime()));
        Date nowDate = new Date();
        if(nowDate.after(cutOffTime) && DateUtils.isSameDay(reservationTime, nowDate)) {
            String msg = String.format("已经过了当天可预约时间(%s)", project.getReservationEndTime());
            throw new ServiceException(msg);
        }

        // 校验随行人数
        Integer travelerCount = project.getTravelerCount();
        if(null != req.getCompUsers()) {
            int size = req.getCompUsers().size();
            if(size > travelerCount) {
                throw new ServiceException("随行人数超过限制，无法进行预约");
            }

            // 随行人也要扣库存
            String stockStr = stringRedisTemplate.opsForValue().get(stockKey);
            int remainStock = Integer.parseInt(Strings.isBlank(stockStr) ? "0" : stockStr);
            if((size + 1) > remainStock) {
                throw new ServiceException("预约人数超过剩余名额，无法进行预约");
            }
        }

        // 预约频次校验（微信号维度）：默认1月最多2次、取消满2次当月禁约、3天内不可重复预约
        validateReservationFrequency(project, user.getReservationUserId(), req.getIdNum());
    }

    /**
     * 预约频次校验（微信号=会员ID 维度；同时纳入证件号，防同一人换微信号绕过）：
     * 1) 3 天内已预约过（过期/取消/完成/待核销 任一状态均计数）→ 不可重复预约（3 天内仅能约 1 次）；
     * 2) 1 个月内预约次数（上述 4 种状态均计数）达 2 次 → 当月次数用尽；
     * 3) 1 个月内取消达 2 次 → 当月禁止再预约。
     */
    public void validateReservationFrequency(Projects project, Long userId, String idNum) {
        Date now = new Date();
        // 当月（自然月）起始：由 now 推导本月 1 号 00:00:00（只读取一次当前时间，避免重复取时钟/时区不一致）
        Date monthStart = DateUtils.toDate(now.toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .withDayOfMonth(1)
        );
        // 计数状态：待核销(0)/已核销(1)/已过期(2)/已取消(3) —— 均算一次预约
        List<Integer> countingStatuses = Arrays.asList(
                ReservationOrderStatus.WAIT_VERIFY.getStatus(),
                ReservationOrderStatus.COMPLETED.getStatus(),
                ReservationOrderStatus.EXPIRED.getStatus(),
                ReservationOrderStatus.CANCELED.getStatus());

        // 3 天内已预约过 → 不可重复预约
        Integer reservationFrequencyDays = project.getReservationFrequencyDays();
        if (reservationOrderService.countUserOrders(userId, idNum, countingStatuses, DateUtils.addDays(now, -reservationFrequencyDays)) >= 1) {
            String msg = String.format("您%s天内已预约过，暂不可重复预约", reservationFrequencyDays);
            log.info("userId:{} reservation frequency check fail: {}", userId, msg);
            throw new ServiceException(msg);
        }

        // 当月取消满 2 次 → 当月禁止再预约
        Integer maxMonthlyCancellationCount = project.getMaxMonthlyCancellationCount();
        if (reservationOrderService.countUserOrders(userId, idNum,
                Collections.singletonList(ReservationOrderStatus.CANCELED.getStatus()),
                monthStart) >= maxMonthlyCancellationCount) {
            String msg = String.format("您本月已取消%s次，暂不可预约", maxMonthlyCancellationCount);
            log.info("userId:{} monthly cancellation count check fail: {}", userId, msg);
            throw new ServiceException(msg);
        }

        // 当月预约次数达 2 次 → 当月次数用尽
        Integer maxMonthlyReservationCount = project.getMaxMonthlyReservationCount();
        if (reservationOrderService.countUserOrders(userId, idNum, countingStatuses, monthStart) >= maxMonthlyReservationCount) {
            String msg = String.format("您本月预约次数已用完（每月最多%s次）", maxMonthlyReservationCount);
            log.info("userId:{} monthly reservation count check fail: {}", userId, msg);
            throw new ServiceException(msg);
        }
    }

    @Transactional
    public void sendReservationOrderMq(ReservationOrder savedReservationOrder, ReservationUser user, String reservationNum) {
        // 构建要发送mq的消息体
        ReservationOrderMqSendBO bo = ReservationOrderMqSendBO.builder().build();
        BeanUtils.copyProperties(savedReservationOrder, bo);
        bo.setReservationNum(reservationNum);
        bo.setReservationUserId(user.getReservationUserId());
        try {
            if(!Strings.isBlank(savedReservationOrder.getCompUsers())) {
                bo.setCompUsers(objectMapper.readValue(savedReservationOrder.getCompUsers(), List.class));
            }
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }

        // 保存mq发送记录
        ReservationMessage reservationMessage = new ReservationMessage();
        try {
            reservationMessage.setMsgContent(objectMapper.writeValueAsString(bo));
        } catch (JsonProcessingException e) {
            log.error("error occur when set mq message content");
            throw new RuntimeException(e);
        }
        reservationMessage.setRetryCount(0);
        reservationMessage.setStatus(ReservationMessageStatus.WAITING.getCode());
        boolean success = reservationMessageService.saveReservationMessage(reservationMessage);
        if (!success) {
            log.error("userId:{} sendReservationOrderMq: {} saveReservationMessage fail.", user.getReservationUserId(), reservationMessage);
            throw new ServiceException("预约失败，请稍后重试");
        }
        bo.setReservationMessageId(reservationMessage.getReservationMessageId());

        // 发送消息并更新发送状态
        amyMqProducer.asyncSend(MQ_DESTINATE, bo,
                (sendResult) -> {
                    log.info("sendReservationOrderMq: {} sendResult: {}", bo, sendResult);
                    SendStatus sendStatus = sendResult.getSendStatus();
                    if(SEND_OK.equals(sendStatus)) {
                        log.info("userId:{} sendReservationOrderMq: {} send success.", user.getReservationUserId(), reservationNum);
                        reservationMessageService.markSent(reservationMessage.getReservationMessageId());
                    } else {
                        log.error("userId:{} sendReservationOrderMq: {} send fail, status: {}", user.getReservationUserId(), reservationNum, sendStatus);
                        reservationMessageService.markFail(reservationMessage.getReservationMessageId());
                    }
                });
    }

    /**
     * 由mq消费者执行订单预约逻辑
     *
     * @param bo
     */
    public void reservateOrder(ReservationOrderMqSendBO bo) {
        Long reservationOrderId = bo.getReservationOrderId();
        String reservationNum = bo.getReservationNum();
        Long projectId = bo.getProjectId();
        Long userId = bo.getReservationUserId();
        Long reservationMessageId = bo.getReservationMessageId();
        List<FollowerReq> compUsers = bo.getCompUsers();
        int reservationUserCount = compUsers != null ? compUsers.size() + 1 : 1; // 包括主预约人

        log.info("start reservateOrder: {} ... ", reservationNum);
        String reservationTimeStr = DateUtils.parseDateToStr(DateUtils.YYYYMMDDHHMM, bo.getReservationTime());
        String stockKey = String.format(RESERVATION_STOCK_KEY_PREFIX, projectId, reservationTimeStr);
        String userKey = String.format(RESERVATION_USER_DONE_KEY, userId);

        // 原子校验 + 扣减库存（Lua），失败会直接抛异常
        checkStockAndReservation(projectId, userId, stockKey, userKey, reservationTimeStr,
                reservationNum, reservationOrderId, reservationUserCount);

        // 落单（与 Redis 扣减解耦：若落单失败则回滚 Redis，避免永久占名额/永久锁用户）
        boolean update;
        try {
            ReservationOrderReq req = new ReservationOrderReq();
            BeanUtils.copyProperties(bo, req);
            update = reservationOrderService.updateReservationOrderStatus(reservationOrderId,
                    ReservationOrderStatus.WAIT_VERIFY, ReservationOrderStatus.WAIT_VERIFY.getName());
        } catch (Exception e) {
            rollbackReservation(stockKey, userKey, reservationUserCount);
            throw new ServiceException("预约失败，请稍后重试");
        }
        if (!update) {
            rollbackReservation(stockKey, userKey, reservationUserCount);
            throw new ServiceException("预约失败，请稍后重试");
        }
        String afterReserveStock = stringRedisTemplate.opsForValue().get(stockKey);
        log.info("reservateOrder success, projectId:{}, reservationTime:{}, userId:{}, reservationNum:{}, after reserve stock:{}",
                bo.getProjectId(), reservationTimeStr, userId, reservationNum, afterReserveStock);

        // 成功后：累加已预约数（用于库存统计）。
        // 说明：不再永久标记 userKey（旧"一人一次"语义已废弃）；userKey 仅作 Lua 内短期防并发重复，600s 后自动失效。
        reservationStockService.incrementReservedCount(projectId, bo.getReservationTime(), reservationUserCount);
        log.info("update reservation stock data table, projectId:{}, reservationTime:{}", projectId, bo.getReservationTime());
        reservationMessageService.markSuccess(reservationMessageId);
    }

    private void checkStockAndReservation(Long projectId, Long userId, String stockKey, String userKey,
                                          String reservationTimeStr, String reservationNum, Long reservationOrderId,
                                          Integer reservationUserCount) {
        Object rawResult;
        try {
            log.info("start to run redis script for reservateOrder, userKey:{}, stockKey:{},reservationOrderId:{},reservationNum:{},reservationUserCount:{}",
                    userKey, stockKey, reservationOrderId, reservationNum, reservationUserCount);
            rawResult = stringRedisTemplate.execute(reserveScript,
                    List.of(stockKey, userKey),
                    reservationNum, String.valueOf(reservationUserCount), "600");
        } catch (Exception e) {
            log.error("执行redis预约脚本失败, stockKey:{}, reservationNum:{}", stockKey, reservationNum, e);
            reservationOrderService.updateReservationOrderStatus(reservationOrderId, ReservationOrderStatus.FAILED, "预约失败");
            throw new ServiceException("系统维护中,请联系管理员.");
        }
        Long result = (rawResult instanceof Number) ? ((Number) rawResult).longValue() : null;
        if (result == null) {
            log.error("reservationId: {} Redis script run fail.", reservationNum);
            reservationOrderService.updateReservationOrderStatus(reservationOrderId, ReservationOrderStatus.FAILED, "预约失败");
            throw new ServiceException("系统预约失败");
        }

        // 时段尚未放号 / 不可预约
        if (result == -1) {
            log.error("projectId: {} reservationTime: {} 时段尚未放号或不可预约.", projectId, reservationTimeStr);
            reservationOrderService.updateReservationOrderStatus(reservationOrderId, ReservationOrderStatus.FAILED, "该时段尚未放号，暂不可预约");
            throw new ServiceException("该时段尚未放号，暂不可预约");
        }

        // 名额已满
        if (result == 0) {
            log.error("projectId: {} reservationTime: {} 预约名额已满.", projectId, reservationTimeStr);
            reservationOrderService.updateReservationOrderStatus(reservationOrderId, ReservationOrderStatus.FAILED, "预约名额已满");
            throw new ServiceException("预约名额已满");
        }

        // 重复预约
        if (result == 2) {
            log.error("projectId: {} reservationTime: {} 用户: {} 已预约.", projectId, reservationTimeStr, userId);
            reservationOrderService.updateReservationOrderStatus(reservationOrderId, ReservationOrderStatus.FAILED, "您已预约，不可重复预约");
            throw new ServiceException("您已预约，不可重复预约");
        }
        log.info("end to run redis script for reservateOrder,stockKey:{} remainStock:{}", stockKey, stringRedisTemplate.opsForValue().get(stockKey));
    }

    private void rollbackReservation(String stockKey, String userKey, int reservationUserCount) {
        try {
            log.info("Rolling back reservation, stockKey: {}, userKey: {}", stockKey, userKey);
            stringRedisTemplate.opsForValue().increment(stockKey, reservationUserCount);
            stringRedisTemplate.delete(userKey);
        } catch (Exception e) {
            log.error("rollbackReservation failed, stockKey:{}, userKey:{}", stockKey, userKey, e);
        }
    }

    /**
     * 扫描mq消息记录，补全用户失败订单
     */
    public void makeUpUserOrderFromMq(){
        Date today = DateUtils.toDate(LocalDate.now());
        Date tomorrow = DateUtils.toDate(LocalDate.now().plusDays(1));

        reservationMessageService.selectByStatus(today, tomorrow, ReservationMessageStatus.FAIL)
                .stream()
                .forEach(reservationMessage -> {
                    String msgContent = reservationMessage.getMsgContent();
                    ReservationOrderMqSendBO reservationOrderMqSendBO = null;
                    try {
                        reservationOrderMqSendBO = objectMapper.readValue(msgContent, ReservationOrderMqSendBO.class);
                    } catch (JsonProcessingException e) {
                        throw new RuntimeException(e);
                    }
                    ReservationOrder reservationOrder = reservationOrderService.getById(reservationOrderMqSendBO.getReservationOrderId());
                    Integer reservationStatus = reservationOrder.getReservationStatus();
                    if(ReservationOrderStatus.ORDERING.getStatus().equals(reservationStatus)) {
                        try{
                            log.info("makeUpUserOrderFromMq, reservationOrderMqSendBO:{}", reservationOrderMqSendBO);
                            reservateOrder(reservationOrderMqSendBO);
                        }catch (Exception e){
                            log.error("makeUpUserOrderFromMq failed, reservationOrderMqSendBO:{}", reservationOrderMqSendBO, e);
                        }
                    }
                });
    }
}
