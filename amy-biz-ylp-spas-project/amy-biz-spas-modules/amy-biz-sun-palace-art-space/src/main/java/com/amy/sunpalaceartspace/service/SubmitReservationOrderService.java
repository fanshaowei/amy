package com.amy.sunpalaceartspace.service;

import com.amy.common.core.exception.ServiceException;
import com.amy.common.core.utils.DateUtils;
import com.amy.common.mq.bo.AmyMqProducerBO;
import com.amy.common.mq.service.AmyMqProducer;
import com.amy.sunpalaceartspace.common.SpasLock;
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
import com.amy.sunpalaceartspace.exception.RetryableReservationException;
import com.amy.sunpalaceartspace.utils.PhoneVerifyUtil;
import com.amy.sunpalaceartspace.utils.ReservationUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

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
    private final SpasLock spasLock;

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
        Date reservationTime = req.getReservationTime();

        // 验证项目是否存在（提前到最前面：下面的「时段是否已结束」要用项目配置的时段时长）
        Projects project = projectsService.selectProjectById(req.getProjectId());
        if(project == null) {
            throw new ServiceException("预约项目不存在，无法进行预约");
        }

        // 校验当前时间是不是在预约时段内：
        // 09:30-10:00 这一段，09:55 提交时用户仍在时段内，应当放行；10:00 起才拒绝。
        // 与库存过期定时任务 expirePassedStock 同一口径（它在 10:00 那一轮才删掉 09:30 段的 Redis 库存键），
        // 时段结束时间 = 起点 + projects.reservation_interval_second，时长换算放在 Java 侧
        LocalDateTime slotStart = LocalDateTime.ofInstant(reservationTime.toInstant(), ZoneId.systemDefault());
        LocalDateTime now = LocalDateTime.now();
        int intervalSecond = resolveSlotIntervalSecond(project);
        LocalDateTime slotEnd = slotStart.plusSeconds(intervalSecond);
        if (!now.isBefore(slotEnd)) {
            log.warn("reservationPreCheck reject: 时段已结束, userId:{}, projectId:{}, slot:{}~{}, now:{}, intervalSecond:{}",
                    user.getReservationUserId(), req.getProjectId(), slotStart, slotEnd, now, intervalSecond);
            throw new ServiceException("该时段预约时间已过，请选择之后的时间段");
        }

        // 检查库存
        String reservationTimeStr = DateUtils.parseDateToStr(DateUtils.YYYYMMDDHHMM, reservationTime);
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

        // 项目是否在该日期该时段开放预约（配置了「不可预约」的时段直接拒绝）
        if (!projectReservationConfigService.isTimeSlotOpen(project.getProjectId(), reservationTime)) {
            throw new ServiceException("该日期该时段已设置为不可预约，请选择其它时间");
        }

        // 过了当天截止预约时间（project.cut_off_time，如 11:30），当天所有时段都不再接受预约；
        // 与定时任务 expirePassedStock 的 cutOff 分支同口径（原来这里用的是 reservation_end_time=12:00，
        // 与注释/文案里的「11 点半」不一致，导致 11:30~12:00 还能提交当天 11:30 的号）
        String cutOffTimeStr = project.getCutOffTime();
        if (Strings.isNotBlank(cutOffTimeStr)) {
            Date cutOffTime = DateUtils.parseDate(String.format("%s %s", DateUtils.getDate(), cutOffTimeStr));
            Date nowDate = new Date();
            if (cutOffTime != null && nowDate.after(cutOffTime) && DateUtils.isSameDay(reservationTime, nowDate)) {
                throw new ServiceException(String.format("已经过了当天可预约时间(%s)", cutOffTimeStr));
            }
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
     * 时段时长（秒）：取项目配置的 reservation_interval_second；
     * 未配置 / 配错（null 或 ≤0）时按 30 分钟兜底，与放号（ReservationUtil#extractReservationTimes）、
     * 库存过期（expirePassedStock）、订单过期三处口径保持一致。
     */
    private int resolveSlotIntervalSecond(Projects project) {
        Integer interval = project.getReservationIntervalSecond();
        if (interval == null || interval <= 0) {
            log.warn("project reservationIntervalSecond invalid, fallback to {}s, projectId:{}, value:{}",
                    RESERVATION_DEFAULT_INTERVAL_SECOND, project.getProjectId(), interval);
            return RESERVATION_DEFAULT_INTERVAL_SECOND;
        }
        return interval;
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

        // 关键：消息必须等订单事务提交之后再发。
        // 事务内发送时消费者可能比提交先到，拿着 orderId 查不到订单（getById 返回 null），
        // 表现就是「库存扣了又退、订单卡在预约中」，日志里只有一句『预约失败，请稍后重试』。
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            log.info("sendReservationOrderMq: {} 已注册为事务提交后发送, reservationOrderId:{}, reservationMessageId:{}",
                    reservationNum, bo.getReservationOrderId(), bo.getReservationMessageId());
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    doSendReservationOrderMq(bo);
                }
            });
        } else {
            // 无事务上下文（补单、内部直调等）时立即发送
            log.info("sendReservationOrderMq: {} 当前无事务上下文，立即发送", reservationNum);
            doSendReservationOrderMq(bo);
        }
    }

    /**
     * 真正发送消息并回写本地消息记录状态。
     *
     * <p>发送失败（异步回调报错、或同步抛异常）都把消息标记为 FAIL：
     * 订单此时已提交为「预约中」，由补单任务 {@code makeUpUserOrderFromMqRecord}
     * 扫 FAIL 消息重放，不会因为一次发送抖动就永久卡单。</p>
     */
    private void doSendReservationOrderMq(ReservationOrderMqSendBO bo) {
        Long reservationMessageId = bo.getReservationMessageId();
        try {
            // 发送消息并更新发送状态
            amyMqProducer.asyncSend(MQ_DESTINATE, bo,
                    (sendResult) -> {
                        log.info("sendReservationOrderMq: {} sendResult: {}", bo, sendResult);
                        SendStatus sendStatus = sendResult.getSendStatus();
                        if(SEND_OK.equals(sendStatus)) {
                            log.info("userId:{} sendReservationOrderMq: {} send success.", bo.getReservationUserId(), bo.getReservationNum());
                            reservationMessageService.markSent(reservationMessageId);
                        } else {
                            log.error("userId:{} sendReservationOrderMq: {} send fail, status: {}, 已标记消息失败等待补单, reservationOrderId:{}",
                                    bo.getReservationUserId(), bo.getReservationNum(), sendStatus, bo.getReservationOrderId());
                            reservationMessageService.markFail(reservationMessageId);
                        }
                    },
                    (throwable) -> {
                        log.error("sendReservationOrderMq: {} 异步发送失败，订单已提交为预约中，标记消息失败等待补单, reservationOrderId:{}, reservationMessageId:{}",
                                bo.getReservationNum(), bo.getReservationOrderId(), reservationMessageId, throwable);
                        reservationMessageService.markFail(reservationMessageId);
                    });
        } catch (Exception e) {
            log.error("sendReservationOrderMq: {} 发送异常（同步抛出），订单已提交为预约中，标记消息失败等待补单, reservationOrderId:{}, reservationMessageId:{}",
                    bo.getReservationNum(), bo.getReservationOrderId(), reservationMessageId, e);
            reservationMessageService.markFail(reservationMessageId);
        }
    }

    /**
     * 由mq消费者执行订单预约逻辑
     *
     * @param bo
     */
    public void reservateOrder(ReservationOrderMqSendBO bo) {
        Long reservationOrderId = bo.getReservationOrderId();
        String reservationNum = bo.getReservationNum();
        String lockName = String.format(RESERVATION_ORDER_LOCK_PREFIX, reservationOrderId);

        // 一把锁 + 一道状态门禁，解决「同一单被重复处理」：
        //  1) MQ 重投与定时补单任务可能同时命中同一单；
        //  2) 拿到锁后再读状态，避免「判断-执行」之间被上一个执行者抢先完成；
        //  3) 只有「预约中」的订单才继续，已成功/已失败直接跳过 ——
        //     否则重复执行会被 Lua 判定为「重复预约」，把一条已成功的订单改成预约失败。
        boolean executed = spasLock.tryRun(() -> {
            ReservationOrder current = reservationOrderService.getById(reservationOrderId);
            if (current == null) {
                log.error("reservateOrder 订单不存在，需要重试, reservationOrderId:{}, reservationNum:{}", reservationOrderId, reservationNum);
                throw new RetryableReservationException("预约订单不存在，稍后重试");
            }
            Integer currentStatus = current.getReservationStatus();
            if (!ReservationOrderStatus.ORDERING.getStatus().equals(currentStatus)) {
                log.warn("reservateOrder 跳过: 订单状态已是 {}（非预约中），视为已处理, reservationOrderId:{}, reservationNum:{}",
                        currentStatus, reservationOrderId, reservationNum);
                return;
            }
            doReservateOrder(bo);
        }, lockName, "reservateOrder:" + reservationNum);

        if (!executed) {
            // 另一个执行者（MQ 重投 / 定时补单）正持有该单的锁：本次不重复扣库存，交给稍后重投
            throw new RetryableReservationException("订单正在处理中，稍后重试");
        }
    }

    /**
     * 真正执行「抢库存 + 落单」。
     * <p>调用方必须已经持有该订单的处理锁，并确认订单状态是「预约中」。</p>
     */
    private void doReservateOrder(ReservationOrderMqSendBO bo) {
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
            update = reservationOrderService.updateReservationOrderStatus(reservationOrderId,
                    ReservationOrderStatus.WAIT_VERIFY, ReservationOrderStatus.WAIT_VERIFY.getName());
        } catch (Exception e) {
            // 对外只抛「预约失败，请稍后重试」，所以这里必须带 e 打全栈：
            // 否则日志里只剩一句业务提示，无法区分「订单查不到」「SQL 异常」「锁等待」等真实原因。
            log.error("reservateOrder 落单异常（Redis 库存已由 Lua 扣减 {} 个，即将回滚）, reservationNum:{}, reservationOrderId:{}, "
                            + "projectId:{}, userId:{}, stockKey:{}, userKey:{}",
                    reservationUserCount, reservationNum, reservationOrderId, projectId, userId, stockKey, userKey, e);
            rollbackReservation(stockKey, userKey, reservationUserCount);
            // 用可重投异常：此时库存与 userKey 都已还原，整单重做是安全的
            throw new RetryableReservationException("预约失败，请稍后重试", e);
        }
        if (!update) {
            // 走到这里说明 updateById 影响行数为 0（订单不存在、已被软删、或状态被并发改掉），与上面的异常分支区分开
            log.error("reservateOrder 落单失败: updateReservationOrderStatus 影响行数为 0（订单未查到或被并发修改）, "
                            + "reservationNum:{}, reservationOrderId:{}, projectId:{}, userId:{}, stockKey:{}, userKey:{}",
                    reservationNum, reservationOrderId, projectId, userId, stockKey, userKey);
            rollbackReservation(stockKey, userKey, reservationUserCount);
            throw new RetryableReservationException("预约失败，请稍后重试（订单状态更新影响行数为 0）");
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
     * 扫描mq消息记录，补全用户失败订单。
     *
     * <p>同一条消息最多补单 {@link com.amy.sunpalaceartspace.constant.SpasConstant#RESERVATION_MESSAGE_MAX_RETRY} 次：每轮真正重放前先用
     * {@code tryAcquireRetry} 原子占用一次机会（并发下只有一个执行者拿得到）。用满仍失败则不再自动重放，
     * 消息保持 FAIL 且 retry_count 达到上限即视为终态，需要人工介入手工处理。</p>
     */
    public void makeUpUserOrderFromMqRecord(){
        // 1) 按消息重放（有失败消息且次数未用满才执行）
        retryFailedMessages();
        // 2) 兜底清扫：重试通道全部走完仍停在「预约中」的订单
        //（含本次改动之前就已卡住的存量单、消息丢失等极端情况）。两者互不影响，
        // 清扫必须独立于「有没有失败消息」执行，所以放在方法末尾而不是 retryFailedMessages 里。
        failStaleOrderingOrders();
    }

    /**
     * 按失败消息逐条补单，每条最多 {@link com.amy.sunpalaceartspace.constant.SpasConstant#RESERVATION_MESSAGE_MAX_RETRY} 次。
     */
    private void retryFailedMessages() {
        Date today = DateUtils.toDate(LocalDate.now());
        Date tomorrow = DateUtils.toDate(LocalDate.now().plusDays(1));

        List<ReservationMessage> messages = reservationMessageService.selectRetryableFail(
                today, tomorrow, RESERVATION_MESSAGE_MAX_RETRY);
        if (messages.isEmpty()) {
            return;
        }
        log.info("makeUpUserOrderFromMq start, 待补单消息数:{}, 单条补单上限:{}", messages.size(), RESERVATION_MESSAGE_MAX_RETRY);

        for (ReservationMessage reservationMessage : messages) {
            Long messageId = reservationMessage.getReservationMessageId();
            int alreadyRetried = reservationMessage.getRetryCount() == null ? 0 : reservationMessage.getRetryCount();

            ReservationOrderMqSendBO reservationOrderMqSendBO;
            try {
                reservationOrderMqSendBO = objectMapper.readValue(reservationMessage.getMsgContent(), ReservationOrderMqSendBO.class);
            } catch (JsonProcessingException e) {
                // 内容损坏的消息重放多少次都不会成功，收敛掉，避免每轮任务都在这里中断
                log.error("makeUpUserOrderFromMq abort: 消息内容无法解析，已收敛, messageId:{}", messageId, e);
                reservationMessageService.markSuccess(messageId);
                continue;
            }

            ReservationOrder reservationOrder = reservationOrderService.getById(reservationOrderMqSendBO.getReservationOrderId());
            if (reservationOrder == null) {
                log.error("makeUpUserOrderFromMq skip: 订单不存在, messageId:{}, reservationOrderId:{}",
                        messageId, reservationOrderMqSendBO.getReservationOrderId());
                continue;
            }
            Integer reservationStatus = reservationOrder.getReservationStatus();
            if (!ReservationOrderStatus.ORDERING.getStatus().equals(reservationStatus)) {
                // 订单已不是「预约中」（已成功/已取消/已失败），这条失败消息没有重放价值，收敛掉避免每轮空转
                log.info("makeUpUserOrderFromMq skip: 订单 {} 状态 {} 非预约中，收敛该失败消息",
                        reservationOrder.getReservationOrderId(), reservationStatus);
                reservationMessageService.markSuccess(messageId);
                continue;
            }

            // 先占券再执行：拿不到说明本轮被其它执行者抢占，或次数已经用满
            if (!reservationMessageService.tryAcquireRetry(messageId, RESERVATION_MESSAGE_MAX_RETRY)) {
                log.warn("makeUpUserOrderFromMq skip: 消息 {} 未取到重试机会（并发被抢占或已达上限 {} 次），转人工处理",
                        messageId, RESERVATION_MESSAGE_MAX_RETRY);
                continue;
            }

            int attempt = alreadyRetried + 1;
            try {
                log.info("makeUpUserOrderFromMq, 第 {}/{} 次补单, messageId:{}, reservationOrderMqSendBO:{}",
                        attempt, RESERVATION_MESSAGE_MAX_RETRY, messageId, reservationOrderMqSendBO);
                reservateOrder(reservationOrderMqSendBO);
                // 重放成功：把失败消息收敛成成功，避免下一轮任务重复扫到同一条
                reservationMessageService.markSuccess(messageId);
            } catch (Exception e) {
                if (attempt >= RESERVATION_MESSAGE_MAX_RETRY) {
                    log.error("makeUpUserOrderFromMq 补单次数已用满 {}/{}，不再自动重放，需人工处理, messageId:{}, reservationOrderMqSendBO:{}",
                            attempt, RESERVATION_MESSAGE_MAX_RETRY, messageId, reservationOrderMqSendBO, e);
                    // 两条重试通道都已走完，订单不能再停在「预约中」：
                    // 收敛成「预约失败」，否则用户端一直显示处理中、后台也无法按状态筛出问题单。
                    markOrderFailedIfStillProcessing(reservationOrderMqSendBO.getReservationOrderId(),
                            reservationOrderMqSendBO.getReservationNum(), "预约失败");
                } else {
                    log.error("makeUpUserOrderFromMq 第 {}/{} 次补单失败，下一轮继续, messageId:{}, reservationOrderMqSendBO:{}",
                            attempt, RESERVATION_MESSAGE_MAX_RETRY, messageId, reservationOrderMqSendBO, e);
                }
            }
        }
    }

    /**
     * 把「预约中」的订单收敛为「预约失败」。
     *
     * <p>必须先拿到该单的处理锁：最后一次补单失败时，理论上不会有其它执行者，但 MQ 的末次投递
     * 仍可能与之重叠（消息已置 FAIL 但还没消费完）。拿不到锁就跳过，交给 {@link #failStaleOrderingOrders()}
     * 下一轮兜底，避免把「正在被处理且可能成功」的订单误标为失败。</p>
     */
    private void markOrderFailedIfStillProcessing(Long reservationOrderId, String reservationNum, String statusMsg) {
        String lockName = String.format(RESERVATION_ORDER_LOCK_PREFIX, reservationOrderId);
        AtomicBoolean changed = new AtomicBoolean(false);
        boolean executed = spasLock.tryRun(() -> changed.set(
                        reservationOrderService.markFailedIfOrdering(reservationOrderId, statusMsg)),
                lockName, "markFailedIfOrdering:" + reservationNum);
        if (!executed) {
            log.warn("markOrderFailedIfStillProcessing 跳过: 订单正在被其它执行者处理, reservationOrderId:{}, reservationNum:{}",
                    reservationOrderId, reservationNum);
            return;
        }
        if (changed.get()) {
            log.error("markOrderFailedIfStillProcessing 已将订单收敛为预约失败, reservationOrderId:{}, reservationNum:{}, statusMsg:{}",
                    reservationOrderId, reservationNum, statusMsg);
        } else {
            // 已被改成功/取消，说明这条消息无需再收敛（正常情况下它在上一轮就该被 markSuccess 收掉）
            log.warn("markOrderFailedIfStillProcessing 未改动: 订单已不是「预约中」, reservationOrderId:{}, reservationNum:{}",
                    reservationOrderId, reservationNum);
        }
    }

    /**
     * 清扫卡在「预约中」的订单。
     *
     * <p>判据是「创建超过 {@link com.amy.sunpalaceartspace.constant.SpasConstant#RESERVATION_ORDER_STALE_MINUTES}
     * 分钟仍是预约中」：MQ 重投（约 2 分钟）+ 补单 2 轮（每 3 分钟一轮）全程约 8 分钟，
     * 30 分钟仍无终态只可能是异常（通道耗尽、消息丢失、实例宕机时未消费）。
     * 收敛自身也走锁 + 条件更新，不会误伤正在处理的订单。</p>
     */
    private void failStaleOrderingOrders() {
        Date deadline = new Date(System.currentTimeMillis() - RESERVATION_ORDER_STALE_MINUTES * 60_000L);
        // reservation_status 是 varchar(4)，这里必须传 String：传 Integer 会让 MySQL 把列转成数字
        // 再比较（varchar_col = 4），idx_order_del_status_verify 失效退化成全表扫。
        String ordering = String.valueOf(ReservationOrderStatus.ORDERING.getStatus());
        List<ReservationOrder> staleOrders = reservationOrderService.list(
                new LambdaQueryWrapper<ReservationOrder>()
                        .eq(ReservationOrder::getReservationStatus, ordering)
                        .lt(ReservationOrder::getCreateTime, deadline));
        if (staleOrders.isEmpty()) {
            return;
        }
        log.warn("failStaleOrderingOrders 发现 {} 笔超过 {} 分钟仍为「预约中」的订单，开始收敛",
                staleOrders.size(), RESERVATION_ORDER_STALE_MINUTES);
        for (ReservationOrder order : staleOrders) {
            markOrderFailedIfStillProcessing(order.getReservationOrderId(), order.getReservationNum(),"预约失败");
        }
    }
}
